package org.Cry_Legende.sHPieces;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Le joueur touche-t-il la pièce, sur le trajet fait depuis le contrôle précédent ? */
class MoteurTest {

    private static final Piece PIECE = new Piece(1, "world", 0.5, 64, 0.5);

    /** Un trajet de (x0, z0) à (x1, z1), les pieds à 64, avec les réglages de la configuration livrée. */
    private static boolean touche(double x0, double z0, double x1, double z1, double pieds) {
        return Moteur.touche(PIECE, x0, z0, x1 - x0, z1 - z0, 0.9, pieds - 0.5, pieds + 2.2, 0.6);
    }

    @Test
    void surPlace() {
        assertTrue(touche(0.5, 0.5, 0.5, 0.5, 64));
        assertTrue(touche(1.3, 0.5, 1.3, 0.5, 64));
        assertFalse(touche(1.5, 0.5, 1.5, 0.5, 64));
    }

    /** Un joueur rapide ne passe pas au travers : la pièce est au milieu de son trajet, loin des deux bouts. */
    @Test
    void auMilieuDuTrajet() {
        assertTrue(touche(-4.5, 0.5, 5.5, 0.5, 64));
        assertTrue(touche(-4.5, 1.2, 5.5, 1.2, 64));
        assertFalse(touche(-4.5, 1.6, 5.5, 1.6, 64));
        // le trajet s'arrête avant elle
        assertFalse(touche(-4.5, 0.5, -1.5, 0.5, 64));
    }

    @Test
    void auDessusOuEnDessous() {
        assertTrue(touche(0.5, 0.5, 0.5, 0.5, 65), "au sommet d'un saut");
        assertFalse(touche(0.5, 0.5, 0.5, 0.5, 66), "un étage plus haut");
        assertFalse(touche(0.5, 0.5, 0.5, 0.5, 61), "un étage plus bas");
    }
}
