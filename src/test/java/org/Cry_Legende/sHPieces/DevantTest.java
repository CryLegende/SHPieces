package org.Cry_Legende.sHPieces;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Où naît le gain : devant le joueur, dans le sens où il va. */
class DevantTest {

    private static double[] direction(double mx, double mz, float lacet) {
        double[] d = new double[2];
        Devant.direction(mx, mz, lacet, d);
        return d;
    }

    private static void egal(double x, double z, double[] d) {
        assertEquals(x, d[0], 1e-9, "x");
        assertEquals(z, d[1], 1e-9, "z");
    }

    @Test
    void leDeplacementDecide() {
        egal(1, 0, direction(0.43, 0, 0));
        egal(-1, 0, direction(-0.2, 0, 0));
        egal(0, 1, direction(0, 0.4, 180));
        egal(Math.sqrt(0.5), Math.sqrt(0.5), direction(0.3, 0.3, 90));
        // la longueur ne compte pas, seulement le sens
        egal(0, -1, direction(0, -5, 0));
    }

    @Test
    void immobileOnPrendLeRegard() {
        // le lacet du jeu : 0 regarde le sud (+z), 90 l'ouest (-x), 180 le nord (-z), -90 l'est (+x)
        egal(0, 1, direction(0, 0, 0));
        egal(-1, 0, direction(0, 0, 90));
        egal(0, -1, direction(0, 0, 180));
        egal(1, 0, direction(0, 0, -90));
        egal(1, 0, direction(0, 0, 270));
        // un déplacement sous le seuil compte pour immobile
        egal(-1, 0, direction(0.01, 0.01, 90));
    }

    @Test
    void leSeuilDeMouvement() {
        egal(1, 0, direction(Devant.MOUVEMENT_MIN, 0, 90));
        egal(-1, 0, direction(Devant.MOUVEMENT_MIN * 0.99, 0, 90));
    }

    @Test
    void unMurRapprocheJusquAL_airLibre() {
        // rien devant : la distance voulue
        assertEquals(1.6, Devant.distance(1.6, 3.0), 1e-9);
        assertEquals(1.6, Devant.distance(1.6, 1.6 + Devant.MARGE), 1e-9);
        // un mur à 1 bloc : on s'arrête avant, de la marge
        assertEquals(1.0 - Devant.MARGE, Devant.distance(1.6, 1.0), 1e-9);
        // un mur collé au joueur : on reste sur lui, jamais derrière
        assertEquals(0, Devant.distance(1.6, 0.2), 1e-9);
        assertEquals(0, Devant.distance(1.6, 0), 1e-9);
    }
}
