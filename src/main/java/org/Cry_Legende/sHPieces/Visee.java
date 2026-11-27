package org.Cry_Legende.sHPieces;

/**
 * Ce que vise un regard parmi des points : le centre d'une pièce peut être visé quand il passe à moins de « rayon » du
 * rayon parti de l'œil. Entre plusieurs, celle dont le centre est le plus près de la croix du viseur, c'est-à-dire le
 * plus petit angle avec le regard : une pièce juste devant une autre, vue en biais, ne prend pas la place de celle qu'on
 * vise. Rien ici ne touche au serveur.
 */
final class Visee {

    private Visee() {
    }

    /**
     * L'angle (en radians, petit : l'écart au rayon divisé par la distance) sous lequel le point est vu depuis le regard ;
     * NaN s'il ne peut pas être visé (derrière l'œil, au-delà de « max » le long du rayon, ou à plus de « rayon » du rayon).
     * La direction (dx, dy, dz) est de longueur 1.
     */
    static double angle(double ex, double ey, double ez, double dx, double dy, double dz, double px, double py, double pz,
                        double max, double rayon) {
        double vx = px - ex, vy = py - ey, vz = pz - ez;
        double t = vx * dx + vy * dy + vz * dz;
        if (t <= 0 || t > max) {
            return Double.NaN;
        }
        double ecart2 = Math.max(0, vx * vx + vy * vy + vz * vz - t * t);
        return ecart2 <= rayon * rayon ? Math.sqrt(ecart2) / t : Double.NaN;
    }
}
