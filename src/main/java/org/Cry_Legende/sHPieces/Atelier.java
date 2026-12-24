package org.Cry_Legende.sHPieces;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Le mode édition : l'outil, ses deux gestes, la pièce fantôme, la barre d'action et les annulations. Tout vit sur le fil
 * principal ; le moteur l'appelle à chaque tick.
 * <p>
 * Clic droit : une pièce est posée là où se tiendrait un joueur venu sur le bloc visé ({@link Place}), sauf s'il n'y tient
 * pas ou qu'une pièce est déjà trop près. Clic gauche : la pièce dont le centre passe le plus près du regard est retirée,
 * sans aller au-delà du premier bloc plein. Chaque geste est écrit tout de suite et se voit en direct.
 */
final class Atelier {

    /** Un geste qu'on peut défaire : la pose ou le retrait d'une pièce, avec de quoi la remettre. */
    record Geste(boolean pose, int id, String monde, double x, double y, double z) {
        static Geste de(boolean pose, Piece p) {
            return new Geste(pose, p.id, p.nomMonde, p.x, p.y, p.z);
        }
    }

    /** Le résultat d'un regard : la place où poserait le clic droit, ou pourquoi il ne poserait rien. */
    private record Cible(double x, double y, double z, String refus, Piece proche) {
    }

    /** La pile d'annulations de la console. */
    static final UUID CONSOLE = new UUID(0, 0);

    private final SHPieces plugin;
    private final Moteur moteur;
    private final Outil outil;
    /** Changés sur le fil principal, leur nombre lu de partout (voir Gardien). */
    private final List<Vue> editeurs = new CopyOnWriteArrayList<>();
    private final Map<UUID, ArrayDeque<Geste>> piles = new HashMap<>();
    private final Location tampon = new Location(null, 0, 0, 0);

    Atelier(SHPieces plugin, Moteur moteur, Outil outil) {
        this.plugin = plugin;
        this.moteur = moteur;
        this.outil = outil;
    }

    int editeurs() {
        return editeurs.size();
    }

    // ------------------------------------------------------------------ le mode

    /**
     * Active ou coupe le mode édition et le dit au joueur. L'outil est donné ou retiré ; ce qu'il voit est refait, avec le
     * numéro de chaque pièce.
     */
    void basculer(Player p) {
        Vue v = moteur.vue(p);
        Textes t = plugin.textes();
        if (v == null) {
            return;
        }
        if (v.editeur != null) {
            arreter(v);
            t.envoyer(p, "editeur-coupe");
            return;
        }
        if (!outil.donner(p, outil.fabriquer(plugin.reglages().edition().outil(), t))) {
            t.envoyer(p, "editeur-plein");
            return;
        }
        Editeur e = new Editeur(moteur.fabrique().fantome(p.getWorld()));
        moteur.voir(v, e);
        editeurs.add(v);
        t.envoyer(p, "editeur-actif");
    }

    /** Le mode s'arrête seul (changement de monde, mort) : le joueur l'apprend par « message ». */
    void arreter(Player p, String message) {
        Vue v = moteur.vue(p);
        if (v != null && v.editeur != null) {
            arreter(v);
            if (p.isOnline()) {
                plugin.textes().envoyer(p, message);
            }
        }
    }

    private void arreter(Vue v) {
        Editeur e = v.editeur;
        cacher(v, e);
        if (v.joueur.isOnline()) {
            outil.retirer(v.joueur);
        }
        editeurs.remove(v);
        moteur.voir(v, null);
    }

    /** Le joueur est parti : son outil a déjà disparu, il ne reste qu'à l'oublier. */
    void depart(Vue v) {
        if (v.editeur != null) {
            editeurs.remove(v);
            v.editeur = null;
        }
    }

    /** Le modèle de pièce a pu changer : chaque éditeur reçoit une pièce fantôme neuve. */
    void refaire() {
        for (Vue v : editeurs) {
            Editeur e = v.editeur;
            cacher(v, e);
            e.fantome = moteur.fabrique().fantome(v.joueur.getWorld());
            e.cible = Editeur.AUCUNE;
            e.ox = Double.NaN;
        }
    }

    /** À l'arrêt du plugin : plus de pièce fantôme ni d'outil chez personne. */
    void fermer() {
        for (Vue v : new ArrayList<>(editeurs)) {
            try {
                cacher(v, v.editeur);
                if (v.joueur.isOnline()) {
                    outil.retirer(v.joueur);
                }
            } catch (RuntimeException e) {
                // le joueur est peut-être déjà parti
            }
            v.editeur = null;
        }
        editeurs.clear();
    }

    // ------------------------------------------------------------------ chaque tick

    void avancer(long tick) {
        if (editeurs.isEmpty()) {
            return;
        }
        Reglages reg = plugin.reglages();
        int periode = reg.edition().apercu().periode();
        for (int i = 0; i < editeurs.size(); i++) {
            Vue v = editeurs.get(i);
            try {
                Editeur e = v.editeur;
                if (e.fantome.objetsA != 0 && tick >= e.fantome.objetsA) {
                    e.fantome.objetsA = 0;
                    if (e.fantome.montre) {
                        moteur.envoyerLot(v, e.fantome.objets());
                    }
                }
                if ((tick + v.tour) % periode == 0) {
                    regarder(v, e, reg, tick);
                }
            } catch (Throwable ex) {
                moteur.signaler(ex);
            }
        }
    }

    /** Où regarde l'éditeur : la pièce fantôme suit la place visée, la barre d'action rappelle les gestes. */
    private void regarder(Vue v, Editeur e, Reglages reg, long tick) {
        Player p = v.joueur;
        if (!outil.enMain(p) || tick < v.pret) {
            cacher(v, e);
            e.ox = Double.NaN;
            return;
        }
        Location l = p.getLocation(tampon);
        double ex = l.getX(), ey = l.getY() + p.getEyeHeight(), ez = l.getZ();
        Vector d = l.getDirection();
        boolean meme = ex == e.ox && ey == e.oy && ez == e.oz && d.getX() == e.rx && d.getY() == e.ry && d.getZ() == e.rz;
        if (!meme || e.version != moteur.version() || e.douteux) {
            e.ox = ex;
            e.oy = ey;
            e.oz = ez;
            e.rx = d.getX();
            e.ry = d.getY();
            e.rz = d.getZ();
            Cible c = viser(l.getWorld(), ex, ey, ez, d.getX(), d.getY(), d.getZ(), reg);
            long cle = c.refus != null ? Editeur.AUCUNE : cle(c.x, c.y, c.z);
            if (cle != e.cible || e.version != moteur.version() || e.douteux) {
                boolean repartir = e.douteux;
                e.cible = cle;
                e.version = moteur.version();
                e.douteux = false;
                if (cle == Editeur.AUCUNE) {
                    cacher(v, e);
                } else {
                    if (repartir) {
                        e.fantome.montre = false;
                    }
                    montrer(v, e, c, reg, tick);
                }
            }
        }
        if (tick >= e.prochaineBarre) {
            barre(v, e, "editeur.barre", 0, tick, reg.edition().barre().periode());
        }
    }

    private void montrer(Vue v, Editeur e, Cible c, Reglages reg, long tick) {
        List<Object> lot = new ArrayList<>(4);
        if (e.fantome.placer(c.x, c.y + reg.modele().hauteur(), c.z, lot)) {
            e.fantome.objetsA = tick + Moteur.DELAI_OBJET;
        }
        moteur.envoyerLot(v, lot);
    }

    private void cacher(Vue v, Editeur e) {
        if (e != null && e.fantome.montre) {
            e.fantome.montre = false;
            e.fantome.objetsA = 0;
            e.cible = Editeur.AUCUNE;
            if (v.joueur.isOnline()) {
                moteur.envoyer(v, moteur.pont.retrait(e.fantome.ids));
            }
        }
    }

    private void barre(Vue v, Editeur e, String cle, int numero, long tick, int duree) {
        String texte = plugin.textes().texte(cle, "numero", Integer.toString(numero), "pieces", Integer.toString(moteur.registre().nombre()));
        if (!texte.isEmpty()) {
            v.joueur.sendActionBar(Textes.composant(texte));
        }
        e.prochaineBarre = tick + duree;
    }

    private static long cle(double x, double y, double z) {
        long a = Math.round(x * 4096), b = Math.round(y * 4096), c = Math.round(z * 4096);
        return (a * 0x9E3779B97F4A7C15L) ^ (b * 0xC2B2AE3D27D4EB4FL) ^ (c * 0x165667B19E3779F9L);
    }

    // ------------------------------------------------------------------ viser

    /**
     * Où poserait le clic droit, vu de cet œil dans cette direction (de longueur 1) : le bloc visé comme le voit le joueur
     * (l'herbe et les fleurs comptent), puis la place d'un joueur sur ce bloc, puis l'écart aux autres pièces.
     */
    private Cible viser(World w, double ex, double ey, double ez, double dx, double dy, double dz, Reglages reg) {
        Reglages.Edition ed = reg.edition();
        RayTraceResult r;
        try {
            r = w.rayTraceBlocks(new Location(w, ex, ey, ez), new Vector(dx, dy, dz), ed.distance(), FluidCollisionMode.NEVER, false);
        } catch (RuntimeException illisible) {
            return new Cible(0, 0, 0, "pose-rien", null);
        }
        if (r == null || r.getHitBlock() == null || r.getHitBlockFace() == null) {
            return new Cible(0, 0, 0, "pose-rien", null);
        }
        Block b = r.getHitBlock();
        BlockFace f = r.getHitBlockFace();
        Place.Resultat res = Place.calculer(formes(w), b.getX(), b.getY(), b.getZ(), f.getModX(), f.getModY(), f.getModZ(), ed.chute());
        if (res.refus() == Place.Refus.SOL) {
            return new Cible(res.x(), res.y(), res.z(), "pose-sol", null);
        }
        if (res.refus() == Place.Refus.PLACE) {
            return new Cible(res.x(), res.y(), res.z(), "pose-place", null);
        }
        Carte.CarteMonde cm = moteur.carte().mondes.get(w.getUID());
        Piece proche = cm == null || ed.ecart() <= 0 ? null : cm.proche(res.x(), res.y(), res.z(), ed.ecart());
        if (proche != null) {
            return new Cible(res.x(), res.y(), res.z(), "pose-proche", proche);
        }
        return new Cible(res.x(), res.y(), res.z(), null, null);
    }

    /** Les boîtes de collision des blocs de ce monde, lues à la demande. */
    private static Place.Formes formes(World w) {
        return (x, y, z) -> {
            Collection<BoundingBox> boites = w.getBlockAt(x, y, z).getCollisionShape().getBoundingBoxes();
            return boites == null ? List.of() : boites;
        };
    }

    /** La pièce visée par ce regard dans ce monde, sans passer au travers d'un bloc plein ; null si aucune. */
    private Piece viserPiece(World w, double ex, double ey, double ez, double dx, double dy, double dz, Reglages reg) {
        Reglages.Edition ed = reg.edition();
        double max = ed.distance();
        try {
            RayTraceResult r = w.rayTraceBlocks(new Location(w, ex, ey, ez), new Vector(dx, dy, dz), max, FluidCollisionMode.NEVER, true);
            if (r != null) {
                Vector h = r.getHitPosition();
                double bloc = Math.sqrt((h.getX() - ex) * (h.getX() - ex) + (h.getY() - ey) * (h.getY() - ey) + (h.getZ() - ez) * (h.getZ() - ez));
                max = Math.min(max, bloc + ed.visee());
            }
        } catch (RuntimeException illisible) {
            // un monde qu'on ne sait pas lire à cet instant : le regard va jusqu'au bout
        }
        Carte.CarteMonde cm = moteur.carte().mondes.get(w.getUID());
        if (cm == null) {
            return null;
        }
        double hauteur = reg.modele().hauteur();
        Piece meilleure = null;
        double angle = Double.MAX_VALUE;
        for (Piece p : cm.pieces) {
            double a = Visee.angle(ex, ey, ez, dx, dy, dz, p.x, p.y + hauteur, p.z, max, ed.visee());
            if (!Double.isNaN(a) && a < angle) {
                angle = a;
                meilleure = p;
            }
        }
        return meilleure;
    }

    // ------------------------------------------------------------------ les gestes

    /** Un clic avec l'outil, déposé par {@link Gardien} : l'œil et le regard sont ceux du moment du clic. */
    void clic(Player p, boolean droit, UUID monde, double ex, double ey, double ez, double dx, double dy, double dz, long quand) {
        if (!p.isOnline()) {
            return;
        }
        Vue v = moteur.vue(p);
        Editeur e = v == null ? null : v.editeur;
        if (e == null) {
            // un outil hors du mode édition n'a rien à faire là
            outil.retirer(p);
            return;
        }
        Reglages reg = plugin.reglages();
        long delai = reg.edition().delaiClic() * 50_000_000L;
        long dernier = droit ? e.dernierDroit : e.dernierGauche;
        if (droit) {
            e.dernierDroit = quand;
        } else {
            e.dernierGauche = quand;
        }
        if (dernier != 0 && quand - dernier < delai) {
            return;
        }
        World w = p.getWorld();
        if (!w.getUID().equals(monde)) {
            return;
        }
        if (droit) {
            poser(v, e, w, ex, ey, ez, dx, dy, dz, reg);
        } else {
            retirer(v, e, w, ex, ey, ez, dx, dy, dz, reg);
        }
    }

    private void poser(Vue v, Editeur e, World w, double ex, double ey, double ez, double dx, double dy, double dz, Reglages reg) {
        Player p = v.joueur;
        Cible c = viser(w, ex, ey, ez, dx, dy, dz, reg);
        if (c.refus != null) {
            refuser(p, c.refus, c.proche, reg);
            return;
        }
        Piece piece = moteur.poser(w.getName(), c.x, c.y, c.z);
        empiler(p.getUniqueId(), Geste.de(true, piece), reg);
        plugin.sauver(p);
        effet(p, piece, reg.edition().sonPose(), reg.edition().effetPose(), reg);
        barre(v, e, "editeur.barre-pose", piece.id, moteur.tick(), reg.edition().barre().confirmation());
    }

    private void retirer(Vue v, Editeur e, World w, double ex, double ey, double ez, double dx, double dy, double dz, Reglages reg) {
        Player p = v.joueur;
        Piece piece = viserPiece(w, ex, ey, ez, dx, dy, dz, reg);
        if (piece == null) {
            refuser(p, "retrait-rien", null, reg);
            return;
        }
        moteur.retirer(piece);
        empiler(p.getUniqueId(), Geste.de(false, piece), reg);
        plugin.sauver(p);
        effet(p, piece, reg.edition().sonRetrait(), reg.edition().effetRetrait(), reg);
        barre(v, e, "editeur.barre-retrait", piece.id, moteur.tick(), reg.edition().barre().confirmation());
    }

    /** /shpieces remove : une pièce retirée par son numéro, qui se défait comme un retrait à l'outil. */
    void retirerNumero(CommandSender s, int numero) {
        Textes t = plugin.textes();
        Reglages reg = plugin.reglages();
        Piece piece = moteur.registre().piece(numero);
        if (piece == null) {
            t.envoyer(s, "numero-inconnu", "numero", Integer.toString(numero));
            return;
        }
        moteur.retirer(piece);
        empiler(cle(s), Geste.de(false, piece), reg);
        plugin.sauver(s);
        if (s instanceof Player p) {
            effet(p, piece, reg.edition().sonRetrait(), reg.edition().effetRetrait(), reg);
        }
        t.envoyer(s, "retrait-ok", "numero", Integer.toString(numero), "pieces", Integer.toString(moteur.registre().nombre()));
    }

    /** /shpieces undo : défait le dernier geste de celui qui le demande. */
    void annuler(CommandSender s) {
        Textes t = plugin.textes();
        Reglages reg = plugin.reglages();
        ArrayDeque<Geste> pile = piles.get(cle(s));
        Geste g = pile == null ? null : pile.pollFirst();
        if (g == null) {
            t.envoyer(s, "annule-vide");
            return;
        }
        String numero = Integer.toString(g.id());
        String ecart = Textes.montant(reg.edition().ecart());
        Registre registre = moteur.registre();
        if (g.pose()) {
            Piece piece = registre.piece(g.id());
            if (piece == null || piece.x != g.x() || piece.y != g.y() || piece.z != g.z() || !piece.nomMonde.equals(g.monde())) {
                t.envoyer(s, "annule-disparue", "numero", numero);
                return;
            }
            moteur.retirer(piece);
            plugin.sauver(s);
            if (s instanceof Player p) {
                effet(p, piece, reg.edition().sonAnnulation(), reg.edition().effetRetrait(), reg);
            }
            t.envoyer(s, "annule-pose", "numero", numero);
            return;
        }
        if (registre.piece(g.id()) != null) {
            t.envoyer(s, "annule-disparue", "numero", numero);
            return;
        }
        World w = org.bukkit.Bukkit.getWorld(g.monde());
        Carte.CarteMonde cm = w == null ? null : moteur.carte().mondes.get(w.getUID());
        Piece autre = cm == null || reg.edition().ecart() <= 0 ? null : cm.proche(g.x(), g.y(), g.z(), reg.edition().ecart());
        if (autre != null) {
            t.envoyer(s, "annule-occupe", "numero", numero, "autre", Integer.toString(autre.id), "ecart", ecart);
            return;
        }
        Piece piece = moteur.remettre(g.id(), g.monde(), g.x(), g.y(), g.z());
        plugin.sauver(s);
        if (s instanceof Player p) {
            effet(p, piece, reg.edition().sonAnnulation(), reg.edition().effetPose(), reg);
        }
        t.envoyer(s, "annule-retrait", "numero", numero);
    }

    private static UUID cle(CommandSender s) {
        return s instanceof Player p ? p.getUniqueId() : CONSOLE;
    }

    private void empiler(UUID qui, Geste g, Reglages reg) {
        int max = reg.edition().annulations();
        if (max <= 0) {
            return;
        }
        ArrayDeque<Geste> pile = piles.computeIfAbsent(qui, k -> new ArrayDeque<>());
        pile.addFirst(g);
        while (pile.size() > max) {
            pile.pollLast();
        }
    }

    private void refuser(Player p, String cle, Piece proche, Reglages reg) {
        plugin.textes().envoyer(p, cle, "numero", proche == null ? "" : Integer.toString(proche.id),
                "ecart", Textes.montant(reg.edition().ecart()), "distance", Textes.montant(reg.edition().distance()));
        jouer(p, reg.edition().sonRefus());
    }

    /** Le son et les particules qui confirment un geste, chez celui qui l'a fait, au centre de la pièce. */
    private static void effet(Player p, Piece piece, Reglages.Son son, Reglages.Effet effet, Reglages reg) {
        jouer(p, son);
        if (effet.nombre() > 0 && piece.monde != null && p.getWorld().equals(piece.monde)) {
            p.spawnParticle(effet.type(), piece.x, piece.y + reg.modele().hauteur(), piece.z, effet.nombre(),
                    effet.etalement(), effet.etalement(), effet.etalement(), effet.vitesse());
        }
    }

    private static void jouer(Player p, Reglages.Son son) {
        if (!son.nom().isEmpty()) {
            p.playSound(Sound.sound(Key.key(son.nom()), Sound.Source.MASTER, son.volume(), son.hauteur()), Sound.Emitter.self());
        }
    }
}
