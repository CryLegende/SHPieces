package org.Cry_Legende.sHPieces;

/**
 * Des points rangés par cases carrées dans le plan horizontal : retrouver ceux qui sont près d'un endroit ne regarde
 * que les quelques cases autour, jamais tous les points. La table est faite une fois ; la parcourir n'alloue rien.
 * <pre>
 * for (int cx = g.cellule(minX); cx &lt;= g.cellule(maxX); cx++)
 *     for (int cz = g.cellule(minZ); cz &lt;= g.cellule(maxZ); cz++)
 *         for (int i = g.premier(cx, cz); i &gt;= 0; i = g.suivant(i)) ...
 * </pre>
 * Un point est désigné par son rang dans les tableaux donnés à la construction.
 */
final class Grille {

    private final int bits;
    private final int masque;
    private final long[] cles;
    /** Premier point de la case de ce logement, -1 si le logement est libre. */
    private final int[] tetes;
    /** Point suivant dans la même case, -1 au dernier. */
    private final int[] suivants;

    /** @param bits une case fait 2^bits blocs de côté */
    Grille(int bits, double[] x, double[] z, int n) {
        this.bits = bits;
        int taille = 16;
        while (taille < n * 2 + 2) {
            taille <<= 1;
        }
        masque = taille - 1;
        cles = new long[taille];
        tetes = new int[taille];
        java.util.Arrays.fill(tetes, -1);
        suivants = new int[Math.max(n, 1)];
        for (int i = 0; i < n; i++) {
            long cle = cle(cellule(x[i]), cellule(z[i]));
            int s = logement(cle);
            while (tetes[s] >= 0 && cles[s] != cle) {
                s = (s + 1) & masque;
            }
            cles[s] = cle;
            suivants[i] = tetes[s];
            tetes[s] = i;
        }
    }

    /** Numéro de la case qui contient cette coordonnée. */
    int cellule(double v) {
        return (int) Math.floor(v) >> bits;
    }

    /** Premier point de la case, -1 si elle est vide. */
    int premier(int cx, int cz) {
        long cle = cle(cx, cz);
        int s = logement(cle);
        while (tetes[s] >= 0) {
            if (cles[s] == cle) {
                return tetes[s];
            }
            s = (s + 1) & masque;
        }
        return -1;
    }

    /** Point suivant dans la même case, -1 s'il n'y en a plus. */
    int suivant(int i) {
        return suivants[i];
    }

    private static long cle(int cx, int cz) {
        return ((long) cx << 32) | (cz & 0xFFFFFFFFL);
    }

    private int logement(long cle) {
        return (int) ((cle * 0x9E3779B97F4A7C15L) >>> 40) & masque;
    }
}
