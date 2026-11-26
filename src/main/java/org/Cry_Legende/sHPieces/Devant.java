package org.Cry_Legende.sHPieces;

/**
 * Où naissent le texte et les particules d'un gain : devant le joueur, dans le sens où il va, pour qu'il les voie au lieu de
 * les laisser derrière lui. Rien ici ne touche au serveur.
 */
final class Devant {

    /** Déplacement horizontal entre deux contrôles, en blocs, sous lequel le joueur compte pour immobile : on prend son regard. */
    static final double MOUVEMENT_MIN = 0.05;
    /** Distance gardée entre ce qu'on place et le bloc plein qui l'arrête. */
    static final double MARGE = 0.35;

    private Devant() {
    }

    /**
     * La direction à plat, de longueur 1, que suit le joueur : son déplacement (mx, mz) s'il bouge, sinon son regard (le lacet
     * du jeu : 0 regarde le sud, 90 l'ouest, 180 le nord, -90 l'est). Résultat dans sortie[0] (x) et sortie[1] (z).
     */
    static void direction(double mx, double mz, float lacet, double[] sortie) {
        double longueur = Math.hypot(mx, mz);
        if (longueur >= MOUVEMENT_MIN) {
            sortie[0] = mx / longueur;
            sortie[1] = mz / longueur;
        } else {
            double a = Math.toRadians(lacet);
            sortie[0] = -Math.sin(a);
            sortie[1] = Math.cos(a);
        }
    }

    /**
     * La distance à laquelle placer ce qui devait l'être à « souhaitee » devant le joueur, quand le premier bloc plein se
     * trouve à « libre » : on se rapproche jusqu'à l'air libre, sans passer sous zéro.
     */
    static double distance(double souhaitee, double libre) {
        return Math.max(0, Math.min(souhaitee, libre - MARGE));
    }
}
