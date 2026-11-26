package org.Cry_Legende.sHPieces;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Le découpage d'un tour en pas, et la pose où apparaît une pièce. */
class PasTest {

    private static boolean puissanceDeDeux(int n) {
        return n > 0 && (n & (n - 1)) == 0;
    }

    @Test
    void tourParDefaut() {
        Pas p = Pas.pour(60);
        assertEquals(4, p.nombre);
        assertEquals(15, p.duree);
        assertEquals(60, p.periode());
        assertEquals(64, p.octet(1));
        assertEquals((byte) 192, p.octet(3));
        assertEquals(270f, p.degres(3));
    }

    @Test
    void sansRotation() {
        Pas p = Pas.pour(0);
        assertFalse(p.actif());
        assertFalse(p.frontiere(0));
        assertFalse(p.frontiere(60));
    }

    /** Pour tout tour demandé : quatre pas au moins, une puissance de deux, jamais plus de 59 ticks par pas, un pas sous 180 degrés. */
    @Test
    void decoupageValideSurToutesLesDurees() {
        for (int tour = 1; tour <= 6000; tour++) {
            Pas p = Pas.pour(tour);
            assertTrue(p.nombre >= 4 && p.nombre <= 256, "tour " + tour + " : " + p.nombre + " pas");
            assertTrue(puissanceDeDeux(p.nombre), "tour " + tour);
            assertTrue(p.duree >= 1 && p.duree <= Pas.DUREE_MAX, "tour " + tour + " : pas de " + p.duree + " ticks");
            assertTrue(360f / p.nombre < 180f);
            // la durée réelle reste proche de celle demandée, à un pas près
            assertTrue(Math.abs(p.periode() - tour) <= p.nombre * 0.5 + 4, "tour " + tour + " devient " + p.periode());
        }
    }

    @Test
    void anglesExactsEnOctets() {
        for (int tour : new int[] {4, 20, 60, 100, 600, 3000, 6000}) {
            Pas p = Pas.pour(tour);
            for (int i = 0; i < p.nombre; i++) {
                assertEquals(i * 256 / p.nombre, p.octet(i) & 0xFF);
                assertEquals(i * 256 % p.nombre, 0, "l'angle de la pose " + i + " ne tombe pas juste en octets");
                // le serveur écrit l'angle en octets avec floor(degrés × 256 / 360) : la même valeur
                assertEquals(p.octet(i), (byte) Math.floor(p.degres(i) * 256.0f / 360.0f), "tour " + tour + " pose " + i);
            }
        }
    }

    @Test
    void frontieresEtPoses() {
        Pas p = Pas.pour(60);
        assertTrue(p.frontiere(0));
        assertFalse(p.frontiere(1));
        assertTrue(p.frontiere(15));
        assertEquals(0, p.depart(0));
        assertEquals(1, p.depart(15));
        assertEquals(3, p.depart(45));
        assertEquals(0, p.depart(60));
        assertEquals(1, p.suivant(0));
        assertEquals(0, p.suivant(3));
    }

    /**
     * Une pièce qui apparaît à n'importe quel tick reçoit son premier mouvement au moins quatre ticks plus tard, à la
     * première frontière qui le permet, et apparaît déjà dans la pose qu'a alors toute pièce de la même série.
     */
    @Test
    void apparitionEnPhase() {
        for (int tour : new int[] {4, 8, 20, 60, 100, 400, 3000}) {
            Pas p = Pas.pour(tour);
            for (long tick = 0; tick < 3 * (long) p.periode() + 7; tick++) {
                long premier = p.premierMouvement(tick, 4);
                assertTrue(p.frontiere(premier), "tour " + tour + " tick " + tick);
                assertTrue(premier - tick >= 4, "tour " + tour + " tick " + tick + " : premier mouvement à +" + (premier - tick));
                // c'est la première frontière à au moins quatre ticks
                assertTrue(premier - p.duree - tick < 4, "tour " + tour + " tick " + tick + " : une frontière plus tôt était permise");
                assertEquals(p.depart(premier), p.apparition(tick, 4), "tour " + tour + " tick " + tick);
            }
        }
    }

    @Test
    void apparitionMilieuDePas() {
        Pas p = Pas.pour(60);
        // à 0 : prochaine frontière à 15, 15 ticks plus tard, la pose 1
        assertEquals(1, p.apparition(0, 4));
        // à 10 : la frontière à 15 est à 5 ticks, la pose 1
        assertEquals(1, p.apparition(10, 4));
        // à 12 : la frontière à 15 est trop proche (3 ticks), la suivante à 30, la pose 2
        assertEquals(2, p.apparition(12, 4));
        assertEquals(30, p.premierMouvement(12, 4));
        // à 11 : 4 ticks pile, la frontière à 15 convient
        assertEquals(1, p.apparition(11, 4));
        assertEquals(15, p.premierMouvement(11, 4));
        // un tour plus loin, même chose
        assertEquals(2, p.apparition(72, 4));
    }

    @Test
    void flottementEntierEtBoucle() {
        Pas p = Pas.pour(60);
        long somme = 0;
        for (int i = 0; i < p.nombre; i++) {
            somme += p.hauteur(66, 0.08, p.suivant(i)) - p.hauteur(66, 0.08, i);
        }
        assertEquals(0, somme, "un tour ramène la pièce à sa hauteur");
        assertEquals(66 * 4096, p.hauteur(66, 0.08, 0));
        // la plus haute et la plus basse, à l'amplitude près
        assertEquals(Math.round((66 + 0.08) * 4096), p.hauteur(66, 0.08, 1));
        assertEquals(Math.round((66 - 0.08) * 4096), p.hauteur(66, 0.08, 3));
        assertEquals(66.0, Pas.blocs(p.hauteur(66, 0.08, 0)));
    }
}
