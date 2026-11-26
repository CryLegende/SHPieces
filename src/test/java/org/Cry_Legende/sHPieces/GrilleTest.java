package org.Cry_Legende.sHPieces;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** La grille retrouve exactement les points proches, sans en oublier ni en inventer. */
class GrilleTest {

    private static Set<Integer> proches(Grille g, double x, double z, double r, double[] xs, double[] zs) {
        Set<Integer> out = new HashSet<>();
        for (int cx = g.cellule(x - r); cx <= g.cellule(x + r); cx++) {
            for (int cz = g.cellule(z - r); cz <= g.cellule(z + r); cz++) {
                for (int i = g.premier(cx, cz); i >= 0; i = g.suivant(i)) {
                    double dx = xs[i] - x, dz = zs[i] - z;
                    if (dx * dx + dz * dz <= r * r) {
                        out.add(i);
                    }
                }
            }
        }
        return out;
    }

    private static Set<Integer> force(double x, double z, double r, double[] xs, double[] zs) {
        Set<Integer> out = new HashSet<>();
        for (int i = 0; i < xs.length; i++) {
            double dx = xs[i] - x, dz = zs[i] - z;
            if (dx * dx + dz * dz <= r * r) {
                out.add(i);
            }
        }
        return out;
    }

    @Test
    void memeReponseQueLaForceBrute() {
        Random hasard = new Random(42);
        int n = 3000;
        double[] xs = new double[n], zs = new double[n];
        for (int i = 0; i < n; i++) {
            // des coordonnées négatives, grandes, et des points très proches
            xs[i] = (hasard.nextDouble() - 0.5) * 600;
            zs[i] = (hasard.nextDouble() - 0.5) * 600;
        }
        for (int bits : new int[] {2, 4}) {
            Grille g = new Grille(bits, xs, zs, n);
            for (int q = 0; q < 600; q++) {
                double x = (hasard.nextDouble() - 0.5) * 640, z = (hasard.nextDouble() - 0.5) * 640;
                double r = hasard.nextDouble() * 40;
                assertEquals(force(x, z, r, xs, zs), proches(g, x, z, r, xs, zs), "bits " + bits + " requête " + q);
            }
        }
    }

    @Test
    void caseVideEtGrilleVide() {
        Grille g = new Grille(2, new double[0], new double[0], 0);
        assertEquals(-1, g.premier(0, 0));
        assertEquals(-1, g.premier(-5, 12));
        Grille un = new Grille(2, new double[] {-0.5}, new double[] {0.5}, 1);
        assertEquals(0, un.premier(-1, 0));
        assertEquals(-1, un.suivant(0));
        assertEquals(-1, un.premier(0, 0));
    }

    @Test
    void chaquePointEstDansUneSeuleCase() {
        int n = 500;
        Random hasard = new Random(7);
        double[] xs = new double[n], zs = new double[n];
        for (int i = 0; i < n; i++) {
            xs[i] = hasard.nextInt(40) - 20;
            zs[i] = hasard.nextInt(40) - 20;
        }
        Grille g = new Grille(2, xs, zs, n);
        int total = 0;
        for (int cx = g.cellule(-21); cx <= g.cellule(21); cx++) {
            for (int cz = g.cellule(-21); cz <= g.cellule(21); cz++) {
                for (int i = g.premier(cx, cz); i >= 0; i = g.suivant(i)) {
                    assertTrue(g.cellule(xs[i]) == cx && g.cellule(zs[i]) == cz);
                    total++;
                }
            }
        }
        assertEquals(n, total);
    }
}
