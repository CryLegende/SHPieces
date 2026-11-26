package org.Cry_Legende.sHPieces;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** La série de pièces et la hauteur du son. */
class SerieTest {

    private static final int[] GAMME = {0, 2, 4, 5, 7, 9, 11, 12};

    @Test
    void gammeMajeure() {
        double[] attendu = {1.0, 1.122462, 1.259921, 1.334840, 1.498307, 1.681793, 1.887749, 2.0};
        for (int i = 0; i < attendu.length; i++) {
            assertEquals(attendu[i], Serie.hauteur(1f, GAMME, i), 1e-5, "rang " + i);
        }
    }

    @Test
    void plafonneApresLaDerniereNote() {
        assertEquals(2.0f, Serie.hauteur(1f, GAMME, 8));
        assertEquals(2.0f, Serie.hauteur(1f, GAMME, 50));
    }

    @Test
    void bornePar0Virgule5Et2() {
        // une base haute dépasse 2 : le jeu n'accepte pas plus
        assertEquals(2.0f, Serie.hauteur(1.8f, GAMME, 7));
        assertEquals(0.5f, Serie.hauteur(0.2f, GAMME, 0));
        // une base basse monte à 2^(demi-tons/12)
        assertEquals(0.8 * Math.pow(2, 7 / 12.0), Serie.hauteur(0.8f, GAMME, 4), 1e-5);
    }

    @Test
    void listeDeUneNote() {
        assertEquals(1.0f, Serie.hauteur(1f, new int[] {0}, 5));
        assertEquals(1.0f, Serie.hauteur(1f, new int[0], 5));
    }

    @Test
    void serieContinueDansLeDelai() {
        long delai = 3000;
        int rang = Serie.rang(0, Serie.AUCUN, 10_000, delai);
        assertEquals(0, rang, "la première pièce ouvre la série");
        rang = Serie.rang(rang, 10_000, 10_900, delai);
        assertEquals(1, rang);
        rang = Serie.rang(rang, 10_900, 11_000, delai);
        assertEquals(2, rang);
        // pile le délai : elle continue
        rang = Serie.rang(rang, 11_000, 14_000, delai);
        assertEquals(3, rang);
        // une milliseconde de plus : elle repart
        rang = Serie.rang(rang, 14_000, 17_001, delai);
        assertEquals(0, rang);
    }

    @Test
    void serieEnCours() {
        assertFalse(Serie.enCours(Serie.AUCUN, 0, 3000));
        assertTrue(Serie.enCours(1000, 3999, 3000));
        assertFalse(Serie.enCours(1000, 4001, 3000));
    }

    /** L'horloge monotone du serveur peut être négative : la différence seule compte. */
    @Test
    void horlogeNegative() {
        assertEquals(1, Serie.rang(0, -5_000, -4_000, 3000));
        assertEquals(0, Serie.rang(4, -5_000, -1_000, 3000));
    }
}
