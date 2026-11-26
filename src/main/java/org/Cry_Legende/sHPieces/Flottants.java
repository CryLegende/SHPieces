package org.Cry_Legende.sHPieces;

import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.TextDisplay;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;

/**
 * Les textes qui montent au ramassage. Un petit nombre de displays, faits une fois et réutilisés à tour de rôle : un
 * joueur qui ramasse une pièce reçoit son texte à lui, que les autres ne voient pas, et le jeu du joueur le fait monter
 * tout seul. Les paquets d'un texte ne servent qu'à un joueur à la fois, le display change juste de texte entre deux.
 */
final class Flottants {

    /** Un texte à la fois par joueur dure moins d'une seconde : bien plus que ce qu'un joueur peut ramasser dans ce temps. */
    private static final int TAILLE = 32;

    /** Textes différents gardés par display avant de repartir de zéro : un joueur n'en fait guère plus que la longueur d'une série. */
    private static final int TEXTES_GARDES = 32;

    /**
     * Un display du lot, avec ses deux paquets fixes : celui qui le fait monter et celui qui le retire. Les données de chaque
     * texte déjà écrit sur lui sont gardées : un « +50 ×3 » écrit une fois ne se refait plus.
     */
    static final class Entree {
        final Affichage affichage;
        private final java.util.Map<String, Object> donnees = new java.util.HashMap<>();
        /** Null sur un serveur qui ne sait pas déplacer une entité vers le haut : le texte reste en place. */
        final Object monte;
        final Object fin;

        Entree(Affichage affichage, Object monte) {
            this.affichage = affichage;
            this.monte = monte;
            this.fin = affichage.retrait();
        }
    }

    private final Pont pont;
    private final Entree[] entrees = new Entree[TAILLE];
    private int suivant;

    Flottants(Pont pont, World monde, Reglages.Texte style, int delaiMouvement, Reglages.Modele modele) {
        this.pont = pont;
        for (int i = 0; i < TAILLE; i++) {
            Affichage a = Affichage.texte(pont, monde, 0, 0, 0);
            TextDisplay t = a.texte();
            t.setBillboard(style.orientation());
            t.setBrightness(new Display.Brightness(modele.luminositeBloc(), modele.luminositeCiel()));
            t.setSeeThrough(false);
            t.setShadowed(style.ombre());
            t.setDefaultBackground(false);
            t.setBackgroundColor(style.fond());
            t.setAlignment(TextDisplay.TextAlignment.CENTER);
            t.setLineWidth(400);
            // la montée commence quand le jeu a eu le temps de poser le display, et finit avec le texte
            t.setTeleportDuration(Math.max(0, style.duree() - delaiMouvement));
            float taille = style.taille();
            t.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(taille, taille, taille), new Quaternionf()));
            Object monte = null;
            if (pont.montePuisTourne() && style.montee() > 0) {
                monte = pont.rotationHauteur(a.id, (int) Math.round(style.montee() * 4096), (byte) 0);
            }
            entrees[i] = new Entree(a, monte);
        }
    }

    /** Le prochain display du lot, réglé sur ce texte (écrit en codes &) ; son apparition à cet endroit est ajoutée à « dans ». */
    Entree prendre(String texte, double x, double y, double z, List<Object> dans) {
        Entree e = entrees[suivant];
        suivant = (suivant + 1) % TAILLE;
        Object donnees = e.donnees.get(texte);
        if (donnees == null) {
            e.affichage.texte().text(Textes.composant(texte));
            donnees = e.affichage.donnees();
            if (e.donnees.size() >= TEXTES_GARDES) {
                e.donnees.clear();
            }
            e.donnees.put(texte, donnees);
        }
        dans.add(e.affichage.ajout(x, y, z, 0f));
        dans.add(donnees);
        return e;
    }
}
