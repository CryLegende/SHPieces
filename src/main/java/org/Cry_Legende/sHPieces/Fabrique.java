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
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/** Fabrique les displays d'une pièce d'après la configuration, avec tous leurs paquets. */
final class Fabrique {

    /** Un modèle de pièce : ses displays, et l'objet que montre chacun. */
    private record Dessin(List<Reglages.Partie> parties, List<ItemStack> objets) {
        static Dessin de(List<Reglages.Partie> parties) {
            return new Dessin(parties, parties.stream().map(Fabrique::objet).toList());
        }
    }

    private final Pont pont;
    private final Reglages reglages;
    private final Pas pas;
    private final Dessin piece, etoile;
    /** Le dessin du thème en cours ; null sans thème. */
    private final Dessin habit;
    /** Les objets des displays de {@link #piece} pour une pièce émeraude ; vide quand aucune ne peut se voir. */
    private final List<ItemStack> emeraudes;

    /** @param theme le thème en cours, null pour des pièces ordinaires */
    Fabrique(Pont pont, Reglages reglages, Reglages.Theme theme) {
        this.pont = pont;
        this.reglages = reglages;
        this.pas = Pas.pour(reglages.rotation().tour(), pont.porte() ? reglages.rotation().flottement() : 0, reglages.rotation().allerRetour(),
                reglages.modele().parties().size());
        this.piece = Dessin.de(reglages.modele().parties());
        this.etoile = Dessin.de(reglages.etoile().parties());
        this.habit = theme == null ? null : Dessin.de(theme.parties());
        Reglages.Emeraude e = reglages.emeraude();
        boolean vues = e.active() || reglages.etoile().active() && reglages.ruee().duree() > 0;
        this.emeraudes = vues && e.objets().size() == piece.parties().size() ? e.objets().stream().map(Fabrique::objet).toList() : List.of();
    }

    Pas pas() {
        return pas;
    }

    /** Les displays de la pièce, à sa position : en or, et en émeraude par un autre objet sur les mêmes. */
    Partie[] construire(Piece p, World monde) {
        return construire(p, monde, piece, emeraudes);
    }

    /** Les displays de la pièce dans l'habit du thème ; null sans thème. */
    Partie[] habiller(Piece p, World monde) {
        return habit == null ? null : construire(p, monde, habit, List.of());
    }

    /** Les displays de l'étoile, à la place d'une pièce. */
    Partie[] etoile(Piece p, World monde) {
        return construire(p, monde, etoile, List.of());
    }

    private Partie[] construire(Piece piece, World monde, Dessin dessin, List<ItemStack> emeraudes) {
        Reglages.Modele m = reglages.modele();
        double cx = piece.x, cy = piece.y + m.hauteur(), cz = piece.z;
        int croissance = reglages.retour().croissance();
        float depart = reglages.retour().tailleDepart();
        Partie[] parties = new Partie[dessin.parties().size()];
        for (int i = 0; i < parties.length; i++) {
            Reglages.Partie p = dessin.parties().get(i);
            Affichage a = Affichage.objet(pont, monde, cx, cy, cz);
            ItemDisplay d = a.objet();
            d.setItemStack(dessin.objets().get(i));
            d.setItemDisplayTransform(p.contexte());
            d.setBrightness(new Display.Brightness(m.luminositeBloc(), m.luminositeCiel()));
            d.setGlowing(false);
            portee(d);
            if (pas.actif()) {
                d.setTeleportDuration(pas.cadence(i).glisse);
            }
            d.setTransformation(pose(p, 1f));
            List<?>[] pleines = pont.separer(pont.valeurs(a.handle));
            Object objet = pleines[1].isEmpty() ? null : pont.donnees(a.id, pleines[1]);
            Object donnees = pleines[0].isEmpty() ? null : pont.donnees(a.id, pleines[0]);
            Object emeraude = i < emeraudes.size() ? emeraude(a, emeraudes.get(i), dessin.objets().get(i)) : null;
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
            parties[i] = new Partie(a, pont, pas, i, cx, cy, cz, donnees, petites, objet, emeraude, grossit);
        }
        if (pas.porte() && parties.length > 1) {
            parties[0].portage = pont.passagers(parties[0].id, Arrays.stream(parties).skip(1).mapToInt(p -> p.id).toArray());
        }
        return parties;
    }

    /**
     * Le paquet d'objet de ce display pour une pièce émeraude. Une pièce émeraude ne diffère que par cet objet : le display
     * le prend le temps d'en tirer le paquet, puis reprend son objet d'or. À faire avant de lire ses changements, pour
     * qu'aucun objet ne parte avec eux.
     */
    private Object emeraude(Affichage a, ItemStack vert, ItemStack or) {
        ItemDisplay d = a.objet();
        d.setItemStack(vert);
        List<?> objet = pont.separer(pont.valeurs(a.handle))[1];
        d.setItemStack(or);
        return objet.isEmpty() ? null : pont.donnees(a.id, objet);
    }

    /**
     * Le jeu ne dessine un display qu'à view_range × 64 blocs : la pièce que l'éditeur voit de loin doit y tenir. Seul le
     * plugin décide ensuite qui la reçoit.
     */
    private void portee(Display d) {
        double loin = Math.max(reglages.modele().distance(), reglages.edition().distance()) + reglages.modele().marge();
        if (loin > 60) {
            d.setViewRange((float) (loin / 60.0));
        }
    }

    /** Le numéro d'une pièce, écrit au-dessus d'elle pour un éditeur, visible au travers des blocs. */
    Etiquette etiquette(Piece piece, World monde, Textes textes) {
        Reglages.Modele m = reglages.modele();
        Reglages.Numero n = reglages.edition().numero();
        double cy = piece.y + m.hauteur() + n.hauteur();
        Affichage a = Affichage.texte(pont, monde, piece.x, cy, piece.z);
        TextDisplay t = a.texte();
        t.text(Textes.composant(textes.texte("editeur.numero", "numero", Integer.toString(piece.id))));
        t.setBillboard(Display.Billboard.VERTICAL);
        t.setBrightness(new Display.Brightness(15, 15));
        t.setSeeThrough(true);
        t.setShadowed(true);
        t.setDefaultBackground(false);
        t.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
        portee(t);
        float taille = n.taille();
        t.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(taille, taille, taille), new Quaternionf()));
        return new Etiquette(a, a.ajout(piece.x, cy, piece.z, 0f), a.donnees());
    }

    /**
     * La pièce fantôme d'un éditeur : les mêmes displays qu'une pièce, immobiles, sans croissance, avec le contour lumineux
     * de editeur.apercu. Ses paquets d'apparition sont faits à chaque place, ses données une fois.
     */
    Fantome fantome(World monde) {
        Reglages.Modele m = reglages.modele();
        Reglages.Apercu ap = reglages.edition().apercu();
        int n = m.parties().size();
        Affichage[] affichages = new Affichage[n];
        Object[] donnees = new Object[n], objetsDonnees = new Object[n];
        for (int i = 0; i < n; i++) {
            Reglages.Partie p = m.parties().get(i);
            Affichage a = Affichage.objet(pont, monde, 0, 0, 0);
            ItemDisplay d = a.objet();
            d.setItemStack(piece.objets().get(i));
            d.setItemDisplayTransform(p.contexte());
            d.setBrightness(new Display.Brightness(m.luminositeBloc(), m.luminositeCiel()));
            d.setGlowing(ap.lueur());
            if (ap.lueur()) {
                d.setGlowColorOverride(ap.couleur());
            }
            portee(d);
            d.setTransformation(pose(p, 1f));
            List<?>[] pleines = pont.separer(pont.valeurs(a.handle));
            objetsDonnees[i] = pleines[1].isEmpty() ? null : pont.donnees(a.id, pleines[1]);
            donnees[i] = pleines[0].isEmpty() ? null : pont.donnees(a.id, pleines[0]);
            affichages[i] = a;
        }
        return new Fantome(pont, affichages, donnees, objetsDonnees);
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

    /** L'objet d'un display de affichage.pieces. */
    static ItemStack objet(Reglages.Partie p) {
        return objet(p.objet(), p.tete(), p.modele());
    }

    /** L'objet d'un display d'une pièce émeraude (emeraude.objets). */
    static ItemStack objet(Reglages.Objet o) {
        return objet(o.objet(), o.tete(), o.modele());
    }

    /** Un objet du jeu, éventuellement avec son modèle, ou une tête à texture quand « tete » n'est pas vide. */
    private static ItemStack objet(Material materiau, String tete, String modele) {
        if (!tete.isEmpty()) {
            ItemStack t = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta meta = (SkullMeta) t.getItemMeta();
            PlayerProfile profil = Bukkit.createProfile(UUID.nameUUIDFromBytes(tete.getBytes(StandardCharsets.UTF_8)), "SHPieces");
            profil.setProperty(new ProfileProperty("textures", texture(tete)));
            meta.setPlayerProfile(profil);
            t.setItemMeta(meta);
            return t;
        }
        if (materiau == null) {
            // objet inconnu du jeu, signalé à la lecture de config.yml : rien à montrer
            return ItemStack.empty();
        }
        ItemStack objet = new ItemStack(materiau);
        if (!modele.isEmpty()) {
            ItemMeta meta = objet.getItemMeta();
            meta.setItemModel(NamespacedKey.fromString(modele));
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
