package org.Cry_Legende.sHPieces;

import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/**
 * config.yml lu et vérifié une fois. Une valeur absente du fichier du serveur prend celle du fichier du jar ; une
 * valeur fausse arrête la lecture avec le nom de la clé, et l'ancienne configuration reste en place. Un nom d'objet,
 * de particule ou de transformation que le jeu ne connaît pas (faute de frappe, nom changé par une mise à jour de
 * Minecraft) n'arrête rien : il est signalé et seul ce réglage est laissé de côté.
 */
record Reglages(Modele modele, Rotation rotation, int reapparition, Prise prise, Gain gain, Emeraude emeraude, Palier palier,
                Suite suite, Son son, Retour retour, Edition edition, Liste liste) {

    /** Ce que les joueurs voient d'une pièce, et jusqu'où. */
    record Modele(double distance, double marge, int periode, int reprise, double hauteur, boolean bedrock, int luminositeBloc,
                  int luminositeCiel, List<Partie> parties) {
    }

    /**
     * Un display de la pièce : un objet du jeu ou une tête à texture, à sa taille (une par axe), son décalage et son angle
     * propres. Les décalages et angles tournent avec la pièce.
     */
    record Partie(Material objet, String tete, String modele, ItemDisplay.ItemDisplayTransform contexte, float tx, float ty,
                  float tz, float dx, float dy, float dz, float ax, float ay, float az) {
    }

    record Rotation(int tour, double flottement) {
    }

    record Prise(int periode, double rayon, double enDessous, double auDessus, double distanceMax) {
    }

    record Gain(double argent, List<String> commandes) {
    }

    /** L'objet d'un display : un objet du jeu, avec son modèle s'il en a un, ou une tête à texture. */
    record Objet(Material objet, String tete, String modele) {
    }

    /**
     * Les pièces émeraude. « chance » : en pour cent, la chance qu'une pièce apparaisse en émeraude pour un joueur, 0 les
     * coupe ; « multiplicateur » : l'argent de recompense.argent multiplié ; « commandes » : en plus de celles de
     * recompense.commandes ; « objets » : l'objet de chaque display de affichage.pieces, dans le même ordre, le reste de
     * leur pose ne change pas. Un « son » sans nom laisse celui des pièces d'or.
     */
    record Emeraude(double chance, double multiplicateur, List<String> commandes, List<Objet> objets, Son son,
                    Particule particule) {

        /** Des pièces émeraude peuvent-elles sortir ? */
        boolean active() {
            return chance > 0;
        }

        /**
         * L'argent d'une pièce émeraude : « base », celui d'une autre pièce, multiplié, au centime près. Un multiplicateur
         * décimal (1.1) ne laisse ainsi aucun reste de calcul, ni dans le texte ni sur le compte du joueur.
         */
        double argent(double base) {
            return Math.round(base * multiplicateur * 100) / 100.0;
        }
    }

    /** Des commandes chaque fois que le total d'un joueur atteint un multiple de « tousLes » ; 0 coupe le palier. */
    record Palier(int tousLes, List<String> commandes) {

        /** Le total qu'un joueur vient d'atteindre est-il un palier ? */
        static boolean atteint(int total, int tousLes) {
            return tousLes > 0 && total > 0 && total % tousLes == 0;
        }
    }

    record Suite(double delai, int[] demiTons) {
    }

    /** Nom d'un son du jeu (vide : aucun), volume et hauteur de base. */
    record Son(String nom, float volume, float hauteur) {
    }

    record Retour(Particule particule, Texte texte, boolean barre, int croissance, float tailleDepart) {
    }

    record Particule(Particle type, int nombre, double etalement, double vitesse, double devant) {
    }

    /**
     * Le texte qui monte au ramassage. « devant » : distance devant le joueur où il naît, 0 pour la place de la pièce ;
     * « hauteur » se compte alors depuis les pieds du joueur, et depuis le centre de la pièce sinon.
     */
    record Texte(int duree, double montee, double hauteur, double devant, float taille, Color fond, boolean ombre,
                 Display.Billboard orientation) {
    }

    /**
     * Le mode édition. « distance » : jusqu'où l'éditeur voit les pièces et où porte son outil ; « ecart » : écart minimal
     * entre deux pièces ; « chute » : cases au plus sous la case visée où chercher le sol ; « visee » : distance au centre
     * d'une pièce sous laquelle le regard la vise ; « delaiClic » en ticks ; « annulations » : taille de la pile.
     */
    record Edition(double distance, double ecart, int chute, double visee, int delaiClic, int annulations, Outil outil,
                   Numero numero, Apercu apercu, Barre barre, Son sonPose, Son sonRetrait, Son sonAnnulation, Son sonRefus,
                   Effet effetPose, Effet effetRetrait) {
    }

    record Outil(Material objet, String modele, boolean brille) {
    }

    record Numero(double hauteur, float taille) {
    }

    /** La pièce fantôme : un regard toutes les « periode » ticks, un contour lumineux de cette couleur si « lueur ». */
    record Apercu(int periode, boolean lueur, Color couleur) {
    }

    record Barre(int periode, int confirmation) {
    }

    record Effet(Particle type, int nombre, double etalement, double vitesse) {
    }

    record Liste(int plusProches) {
    }

    // ------------------------------------------------------------------ lecture

    /**
     * @param fichier  config.yml du serveur
     * @param defauts  config.yml du jar
     */
    static Reglages lire(YamlConfiguration fichier, YamlConfiguration defauts) {
        return lire(fichier, defauts, avertissement -> {
        });
    }

    /**
     * @param fichier  config.yml du serveur
     * @param defauts  config.yml du jar
     * @param avertir  reçoit chaque nom du jeu inconnu, laissé de côté
     */
    static Reglages lire(YamlConfiguration fichier, YamlConfiguration defauts, Consumer<String> avertir) {
        Lecteur l = new Lecteur(fichier, defauts, avertir);

        List<Partie> parties = new ArrayList<>();
        List<?> elements = l.liste("affichage.pieces");
        for (int i = 0; i < elements.size(); i++) {
            parties.add(partie(l, "affichage.pieces[" + (i + 1) + "]", elements.get(i)));
        }
        if (parties.isEmpty()) {
            throw new IllegalArgumentException("« affichage.pieces » : au moins un élément");
        }
        Modele modele = new Modele(l.reel("affichage.distance", 4, 128), l.reel("affichage.marge", 0, 32),
                l.entier("affichage.periode", 2, 1200), l.entier("affichage.reprise", 0, 200), l.reel("affichage.hauteur", -2, 4), l.bool("affichage.bedrock"),
                l.entier("affichage.luminosite.bloc", 0, 15), l.entier("affichage.luminosite.ciel", 0, 15), parties);

        Rotation rotation = new Rotation(l.entier("rotation.duree-tour", 0, 6000), l.reel("rotation.flottement", 0, 1));

        Prise prise = new Prise(l.entier("ramassage.periode", 1, 20), l.reel("ramassage.rayon", 0.1, 4),
                l.reel("ramassage.en-dessous", 0, 3), l.reel("ramassage.au-dessus", 0.5, 4), l.reel("ramassage.distance-max", 1, 64));

        Gain gain = new Gain(l.reel("recompense.argent", 0, 1e9), commandes(l, "recompense.commandes"));

        Emeraude emeraude = emeraude(l, parties.size());

        Palier palier = new Palier(l.entier("palier.tous-les", 0, 1_000_000), commandes(l, "palier.commandes"));

        List<Integer> tons = l.entiers("serie.demi-tons");
        if (tons.isEmpty()) {
            throw new IllegalArgumentException("« serie.demi-tons » : au moins un nombre");
        }
        int[] demiTons = new int[tons.size()];
        for (int i = 0; i < demiTons.length; i++) {
            demiTons[i] = tons.get(i);
        }
        Suite suite = new Suite(l.reel("serie.delai", 0.1, 600), demiTons);

        Son son = son(l, "son");

        Retour retour = new Retour(particule(l, "retour.particules"),
                new Texte(l.entier("retour.texte.duree", 6, Pas.DUREE_MAX), l.reel("retour.texte.montee", 0, 4),
                        l.reel("retour.texte.hauteur", -1, 3), l.reel("retour.texte.devant", 0, 8), l.reel("retour.texte.taille", 0.1, 4), l.couleur("retour.texte.fond"),
                        l.bool("retour.texte.ombre"), orientation(l)),
                l.bool("retour.barre-d-action"), l.entier("retour.reapparition.duree", 0, 200),
                l.reel("retour.reapparition.taille-depart", 0.001, 1));

        Edition edition = new Edition(l.reel("editeur.distance", 8, 128), l.reel("editeur.ecart", 0, 8), l.entier("editeur.chute", 0, 64),
                l.reel("editeur.visee", 0.1, 3), l.entier("editeur.delai-clic", 0, 40), l.entier("editeur.annulations", 0, 200),
                new Outil(l.objet("editeur.outil.objet"), l.modele("editeur.outil.modele"), l.bool("editeur.outil.brille")),
                new Numero(l.reel("editeur.numero.hauteur", 0, 3), l.reel("editeur.numero.taille", 0.1, 4)),
                new Apercu(l.entier("editeur.apercu.periode", 1, 20), l.bool("editeur.apercu.lueur"), l.couleur("editeur.apercu.couleur")),
                new Barre(l.entier("editeur.barre.periode", 1, 1200), l.entier("editeur.barre.confirmation", 0, 1200)),
                son(l, "editeur.sons.pose"), son(l, "editeur.sons.retrait"), son(l, "editeur.sons.annulation"), son(l, "editeur.sons.refus"),
                effet(l, "editeur.particules.pose"), effet(l, "editeur.particules.retrait"));

        Liste liste = new Liste(l.entier("liste.plus-proches", 0, 50));

        return new Reglages(modele, rotation, l.entier("reapparition", 1, 604800), prise, gain, emeraude, palier, suite, son, retour,
                edition, liste);
    }

    /**
     * La section emeraude. Ses objets sont vérifiés comme ceux de affichage.pieces ; il en faut un par display dès que la
     * chance dépasse 0, et n'importe quel nombre sinon.
     */
    private static Emeraude emeraude(Lecteur l, int displays) {
        double chance = l.reel("emeraude.chance", 0, 100);
        List<Objet> objets = new ArrayList<>();
        List<?> elements = l.liste("emeraude.objets");
        for (int i = 0; i < elements.size(); i++) {
            String chemin = "emeraude.objets[" + (i + 1) + "]";
            if (!(elements.get(i) instanceof Map<?, ?> m)) {
                throw new IllegalArgumentException("« " + chemin + " » : un objet ou une tête (objet ou tete, et modele)");
            }
            objets.add(objet(l, chemin, m));
        }
        if (chance > 0 && objets.size() != displays) {
            throw new IllegalArgumentException("« emeraude.objets » : un élément par display de affichage.pieces, dans le même ordre ("
                    + displays + " attendu(s), " + objets.size() + " donné(s))");
        }
        return new Emeraude(chance, l.reel("emeraude.multiplicateur", 0, 1000), commandes(l, "emeraude.commandes"), objets,
                son(l, "emeraude.son"), particule(l, "emeraude.particules"));
    }

    // Une particule inconnue n'en lance aucune : son nombre passe à 0
    private static Particule particule(Lecteur l, String p) {
        Particle type = l.particule(p + ".type");
        return new Particule(type, type == null ? 0 : l.entier(p + ".nombre", 0, 200), l.reel(p + ".etalement", 0, 2),
                l.reel(p + ".vitesse", 0, 5), l.reel(p + ".devant", 0, 8));
    }

    private static Effet effet(Lecteur l, String p) {
        Particle type = l.particule(p + ".type");
        return new Effet(type, type == null ? 0 : l.entier(p + ".nombre", 0, 200), l.reel(p + ".etalement", 0, 2), l.reel(p + ".vitesse", 0, 5));
    }

    private static Son son(Lecteur l, String p) {
        return new Son(l.son(p + ".nom"), l.reel(p + ".volume", 0, 4), l.reel(p + ".hauteur", Serie.HAUTEUR_MIN, Serie.HAUTEUR_MAX));
    }

    private static List<String> commandes(Lecteur l, String cle) {
        List<String> out = new ArrayList<>();
        for (String c : l.textesFacultatifs(cle)) {
            String t = c.trim();
            if (t.startsWith("/")) {
                t = t.substring(1);
            }
            if (!t.isEmpty()) {
                out.add(t);
            }
        }
        return out;
    }

    private static Display.Billboard orientation(Lecteur l) {
        String o = l.texte("retour.texte.orientation").trim().toLowerCase(Locale.ROOT);
        return switch (o) {
            case "debout" -> Display.Billboard.VERTICAL;
            case "face" -> Display.Billboard.CENTER;
            default -> throw new IllegalArgumentException("« retour.texte.orientation » : « debout » ou « face », pas « " + o + " »");
        };
    }

    private static Partie partie(Lecteur l, String chemin, Object brut) {
        if (!(brut instanceof Map<?, ?> m)) {
            throw new IllegalArgumentException("« " + chemin + " » : une liste de réglages (objet, taille, ...)");
        }
        Objet o = objet(l, chemin, m);
        String c = chaine(m.get("transformation")).isEmpty() ? "FIXED" : chaine(m.get("transformation")).toUpperCase(Locale.ROOT);
        ItemDisplay.ItemDisplayTransform contexte = ItemDisplay.ItemDisplayTransform.FIXED;
        boolean connue = false;
        for (ItemDisplay.ItemDisplayTransform t : ItemDisplay.ItemDisplayTransform.values()) {
            if (t.name().equals(c)) {
                contexte = t;
                connue = true;
            }
        }
        if (!connue) {
            l.inconnu(chemin + ".transformation", "transformation", c, "FIXED à la place (FIXED, GROUND, HEAD, GUI, NONE...)");
        }
        Object d = m.get("decalage"), a = m.get("angle");
        float tx, ty, tz;
        Object taille = m.get("taille");
        if (taille instanceof Map<?, ?> axes) {
            tx = nombre(axes.get("x"), 1, 0.01, 8, chemin + ".taille.x");
            ty = nombre(axes.get("y"), 1, 0.01, 8, chemin + ".taille.y");
            tz = nombre(axes.get("z"), 1, 0.01, 8, chemin + ".taille.z");
        } else if (taille == null || taille instanceof Number) {
            tx = ty = tz = nombre(taille, 1, 0.01, 8, chemin + ".taille");
        } else {
            throw new IllegalArgumentException("« " + chemin + ".taille » : un nombre, ou x, y et z");
        }
        return new Partie(o.objet(), o.tete(), o.modele(), contexte, tx, ty, tz,
                nombre(sous(d, "x"), 0, -4, 4, chemin + ".decalage.x"), nombre(sous(d, "y"), 0, -4, 4, chemin + ".decalage.y"),
                nombre(sous(d, "z"), 0, -4, 4, chemin + ".decalage.z"),
                nombre(sous(a, "x"), 0, -360, 360, chemin + ".angle.x"), nombre(sous(a, "y"), 0, -360, 360, chemin + ".angle.y"),
                nombre(sous(a, "z"), 0, -360, 360, chemin + ".angle.z"));
    }

    /**
     * L'objet d'un display : « objet » ou « tete », un seul des deux, et un « modele » facultatif. Un objet que le jeu ne
     * connaît pas est signalé et le display reste vide.
     */
    private static Objet objet(Lecteur l, String chemin, Map<?, ?> m) {
        String objet = chaine(m.get("objet")), tete = chaine(m.get("tete")), modele = chaine(m.get("modele"));
        if (objet.isEmpty() == tete.isEmpty()) {
            throw new IllegalArgumentException("« " + chemin + " » : « objet » ou « tete », un seul des deux");
        }
        Material materiau = null;
        if (!objet.isEmpty()) {
            materiau = NomsJeu.materiau(objet, null, null);
            if (materiau == null) {
                l.inconnu(chemin + ".objet", "objet", objet, "ce display reste vide");
            }
        }
        if (!modele.isEmpty() && NamespacedKey.fromString(modele) == null) {
            throw new IllegalArgumentException("« " + chemin + ".modele » : « " + modele + " » n'est pas un nom de modèle (en minuscules, comme monpack:piece)");
        }
        return new Objet(materiau, tete, modele);
    }

    private static Object sous(Object m, String cle) {
        return m instanceof Map<?, ?> map ? map.get(cle) : null;
    }

    private static String chaine(Object o) {
        return o == null ? "" : String.valueOf(o).trim();
    }

    private static float nombre(Object o, double defaut, double min, double max, String chemin) {
        if (o == null) {
            return (float) defaut;
        }
        if (o instanceof Number n && n.doubleValue() >= min && n.doubleValue() <= max) {
            return n.floatValue();
        }
        throw new IllegalArgumentException("« " + chemin + " » : un nombre de " + min + " à " + max);
    }

    // ------------------------------------------------------------------ lecteur

    /** Lit une clé dans le fichier du serveur, sinon dans celui du jar, et dit laquelle est fausse. */
    private static final class Lecteur {
        private final YamlConfiguration fichier, defauts;
        private final Consumer<String> avertir;

        Lecteur(YamlConfiguration fichier, YamlConfiguration defauts, Consumer<String> avertir) {
            this.fichier = fichier;
            this.defauts = defauts;
            this.avertir = avertir;
        }

        /** Un nom que le jeu ne connaît pas : signalé, la lecture continue. */
        void inconnu(String cle, String quoi, String nom, String suite) {
            avertir.accept("config.yml : " + quoi + " inconnu « " + nom + " » (" + cle + "), " + suite
                    + ". Vérifiez le nom (identifiant du jeu, ex. minecraft:...).");
        }

        private Object valeur(String cle) {
            Object v = fichier.get(cle);
            if (v == null) {
                v = defauts.get(cle);
            }
            if (v == null) {
                throw new IllegalArgumentException("« " + cle + " » manque");
            }
            return v;
        }

        boolean bool(String cle) {
            if (valeur(cle) instanceof Boolean b) {
                return b;
            }
            throw new IllegalArgumentException("« " + cle + " » : true ou false");
        }

        int entier(String cle, int min, int max) {
            if (valeur(cle) instanceof Number n && n.doubleValue() == n.intValue() && n.intValue() >= min && n.intValue() <= max) {
                return n.intValue();
            }
            throw new IllegalArgumentException("« " + cle + " » : un nombre entier de " + min + " à " + max);
        }

        float reel(String cle, double min, double max) {
            if (valeur(cle) instanceof Number n && n.doubleValue() >= min && n.doubleValue() <= max) {
                return n.floatValue();
            }
            throw new IllegalArgumentException("« " + cle + " » : un nombre de " + min + " à " + max);
        }

        String texte(String cle) {
            return String.valueOf(valeur(cle));
        }

        List<?> liste(String cle) {
            if (valeur(cle) instanceof List<?> liste) {
                return liste;
            }
            throw new IllegalArgumentException("« " + cle + " » : une liste");
        }

        /** Une liste de textes qui peut être vide, et alors écrite sans rien après les deux points. */
        List<String> textesFacultatifs(String cle) {
            Object v = fichier.get(cle);
            if (v == null) {
                v = defauts.get(cle);
            }
            if (v == null) {
                return List.of();
            }
            if (v instanceof List<?> liste) {
                List<String> out = new ArrayList<>(liste.size());
                for (Object o : liste) {
                    out.add(String.valueOf(o));
                }
                return out;
            }
            throw new IllegalArgumentException("« " + cle + " » : une liste");
        }

        List<Integer> entiers(String cle) {
            List<Integer> out = new ArrayList<>();
            for (Object o : liste(cle)) {
                if (o instanceof Number n && n.doubleValue() == n.intValue()) {
                    out.add(n.intValue());
                } else {
                    throw new IllegalArgumentException("« " + cle + " » : « " + o + " » n'est pas un nombre entier");
                }
            }
            return out;
        }

        /** Nom d'un son du jeu, ou vide. Seule sa forme est vérifiée : un son que le jeu ne connaît pas ne s'entend pas, c'est tout. */
        String son(String cle) {
            String s = texte(cle).trim();
            if (s.equalsIgnoreCase("none")) {
                return "";
            }
            if (!s.isEmpty() && NamespacedKey.fromString(s) == null) {
                throw new IllegalArgumentException("« " + cle + " » : « " + s + " » n'est pas un nom de son (en minuscules, comme entity.item.pickup)");
            }
            return s;
        }

        /**
         * Un objet du jeu, par son nom (BLAZE_ROD). Qu'il se tienne en main, seul le serveur le dit : voir SHPieces. Un nom
         * inconnu du fichier du serveur est signalé et celui du jar prend sa place.
         */
        Material objet(String cle) {
            String s = texte(cle).trim();
            Material m = NomsJeu.materiau(s, null, null);
            if (m == null && !s.isEmpty() && fichier.isSet(cle) && defauts.get(cle) != null) {
                String jar = String.valueOf(defauts.get(cle)).trim();
                inconnu(cle, "objet", s, jar + " à la place");
                s = jar;
                m = NomsJeu.materiau(s, null, null);
            }
            if (m == null || m == Material.AIR || m == Material.CAVE_AIR || m == Material.VOID_AIR) {
                throw new IllegalArgumentException("« " + cle + " » : « " + s + " » n'est pas un objet du jeu");
            }
            return m;
        }

        /** Un nom de modèle (monpack:outil), ou vide. */
        String modele(String cle) {
            String s = texte(cle).trim();
            if (!s.isEmpty() && NamespacedKey.fromString(s) == null) {
                throw new IllegalArgumentException("« " + cle + " » : « " + s + " » n'est pas un nom de modèle (en minuscules, comme monpack:outil)");
            }
            return s;
        }

        /**
         * Une particule du jeu, par son identifiant (minecraft:wax_on, wax_on) ou son nom en capitales (WAX_ON) ; null, et
         * signalée, si le jeu ne la connaît pas ou si elle demande un réglage en plus (couleur, bloc...).
         */
        Particle particule(String cle) {
            String nom = texte(cle).trim();
            Particle p = particuleDuJeu(nom);
            if (p == null) {
                inconnu(cle, "particule", nom, "aucune particule");
                return null;
            }
            // celles qui demandent une couleur, un bloc ou un objet ne peuvent pas être lancées telles quelles
            if (p.getDataType() != Void.class) {
                avertir.accept("config.yml : la particule « " + nom + " » (" + cle
                        + ") a besoin d'un réglage en plus (couleur, bloc...), aucune particule. En choisir une autre.");
                return null;
            }
            return p;
        }

        /** Parmi les particules que connaît l'API du serveur (même liste que le jeu), sans passer par ses registres. */
        private static Particle particuleDuJeu(String nom) {
            if (nom.isEmpty()) {
                return null;
            }
            NamespacedKey cle = NamespacedKey.fromString(nom.toLowerCase(Locale.ROOT));
            for (Particle p : Particle.values()) {
                if (p.name().equalsIgnoreCase(nom) || p.getKey().equals(cle)) {
                    return p;
                }
            }
            return null;
        }

        Color couleur(String cle) {
            String s = texte(cle).trim();
            try {
                if (s.startsWith("#") && s.length() == 7) {
                    return Color.fromARGB(0xFF000000 | Integer.parseInt(s.substring(1), 16));
                }
                if (s.startsWith("#") && s.length() == 9) {
                    return Color.fromARGB((int) Long.parseLong(s.substring(1), 16));
                }
            } catch (NumberFormatException ignored) {
                // message commun plus bas
            }
            throw new IllegalArgumentException("« " + cle + " » : une couleur \"#RRGGBB\" ou \"#AARRGGBB\"");
        }
    }
}
