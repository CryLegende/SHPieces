package org.Cry_Legende.sHPieces;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

/** Fabrique les displays d'une pièce d'après la configuration, avec tous leurs paquets. */
final class Fabrique {

    private final Pont pont;
    private final Reglages reglages;
    private final Pas pas;
    private final List<ItemStack> objets;

    Fabrique(Pont pont, Reglages reglages) {
        this.pont = pont;
        this.reglages = reglages;
        this.pas = Pas.pour(reglages.rotation().tour());
        this.objets = reglages.modele().parties().stream().map(Fabrique::objet).toList();
    }

    Pas pas() {
        return pas;
    }

    /** Les displays de la pièce, à sa position. */
    Partie[] construire(Piece piece, World monde) {
        Reglages.Modele m = reglages.modele();
        double cx = piece.x, cy = piece.y + m.hauteur(), cz = piece.z;
        double amplitude = pas.actif() && pont.montePuisTourne() ? reglages.rotation().flottement() : 0;
        int croissance = reglages.retour().croissance();
        float depart = reglages.retour().tailleDepart();
        Partie[] parties = new Partie[m.parties().size()];
        for (int i = 0; i < parties.length; i++) {
            Reglages.Partie p = m.parties().get(i);
            Affichage a = Affichage.objet(pont, monde, cx, cy, cz);
            ItemDisplay d = a.objet();
            d.setItemStack(objets.get(i));
            d.setItemDisplayTransform(p.contexte());
            d.setBrightness(new Display.Brightness(m.luminositeBloc(), m.luminositeCiel()));
            d.setGlowing(false);
            if (m.distance() + m.marge() > 60) {
                d.setViewRange((float) ((m.distance() + m.marge()) / 60.0));
            }
            if (pas.actif()) {
                d.setTeleportDuration(pas.duree);
            }
            d.setTransformation(pose(p, 1f));
            List<?>[] pleines = pont.separer(pont.valeurs(a.handle));
            Object objet = pleines[1].isEmpty() ? null : pont.donnees(a.id, pleines[1]);
            Object donnees = pleines[0].isEmpty() ? null : pont.donnees(a.id, pleines[0]);
            Object petites = donnees, grossit = null;
            if (croissance > 0) {
                d.setTransformation(pose(p, depart));
                List<?> reste = pont.separer(pont.valeurs(a.handle))[0];
                petites = reste.isEmpty() ? null : pont.donnees(a.id, reste);
                // ce qui précède est déjà dans les paquets : seul le retour à la taille pleine part dans le dernier
                pont.changements(a.handle);
                d.setTransformation(pose(p, 1f));
                a.relancer(croissance);
                List<?> changes = pont.changements(a.handle);
                grossit = changes == null || changes.isEmpty() ? null : pont.donnees(a.id, changes);
            }
            parties[i] = new Partie(a, pont, pas, cx, cy, cz, amplitude, donnees, petites, objet, grossit);
        }
        return parties;
    }

    /** Le numéro d'une pièce, écrit au-dessus d'elle. */
    Etiquette etiquette(Piece piece, World monde, Textes textes) {
        Reglages.Modele m = reglages.modele();
        double cy = piece.y + m.hauteur() + reglages.apercu().hauteur();
        Affichage a = Affichage.texte(pont, monde, piece.x, cy, piece.z);
        TextDisplay t = a.texte();
        t.text(Textes.composant(textes.texte("apercu.etiquette", "numero", Integer.toString(piece.id), "parcours", piece.parcours.nom)));
        t.setBillboard(Display.Billboard.VERTICAL);
        t.setBrightness(new Display.Brightness(15, 15));
        t.setSeeThrough(true);
        t.setShadowed(true);
        t.setDefaultBackground(false);
        t.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
        float taille = reglages.apercu().taille();
        t.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(taille, taille, taille), new Quaternionf()));
        return new Etiquette(a, a.ajout(piece.x, cy, piece.z, 0f), a.donnees());
    }

    /**
     * La pose d'un display. Décalage = translation de la transformation, telle quelle ; angle = rotation gauche, le produit
     * Rx(x) · Ry(y) · Rz(z) en degrés (JOML rotateXYZ : un point subit z, puis y, puis x) ; taille = échelle par axe,
     * appliquée au modèle avant la rotation ; rotation droite inchangée. « facteur » multiplie le décalage et chaque axe de
     * la taille : l'effet de réapparition.
     */
    static Transformation pose(Reglages.Partie p, float facteur) {
        Quaternionf angle = new Quaternionf().rotateXYZ((float) Math.toRadians(p.ax()), (float) Math.toRadians(p.ay()), (float) Math.toRadians(p.az()));
        return new Transformation(new Vector3f(p.dx() * facteur, p.dy() * facteur, p.dz() * facteur), angle,
                new Vector3f(p.tx() * facteur, p.ty() * facteur, p.tz() * facteur), new Quaternionf());
    }

    /** L'objet d'un display : un objet du jeu, éventuellement avec son modèle, ou une tête à texture. */
    static ItemStack objet(Reglages.Partie p) {
        if (!p.tete().isEmpty()) {
            ItemStack tete = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta meta = (SkullMeta) tete.getItemMeta();
            PlayerProfile profil = Bukkit.createProfile(UUID.nameUUIDFromBytes(p.tete().getBytes(StandardCharsets.UTF_8)), "SHPieces");
            profil.setProperty(new ProfileProperty("textures", texture(p.tete())));
            meta.setPlayerProfile(profil);
            tete.setItemMeta(meta);
            return tete;
        }
        ItemStack objet = new ItemStack(p.objet());
        if (!p.modele().isEmpty()) {
            ItemMeta meta = objet.getItemMeta();
            meta.setItemModel(NamespacedKey.fromString(p.modele()));
            objet.setItemMeta(meta);
        }
        return objet;
    }

    /** La valeur d'une texture : celle que donne un site de têtes, ou l'adresse de l'image qu'on met dans la valeur. */
    static String texture(String t) {
        if (t.startsWith("http://") || t.startsWith("https://")) {
            String json = "{\"textures\":{\"SKIN\":{\"url\":\"" + t + "\"}}}";
            return Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));
        }
        return t;
    }
}
