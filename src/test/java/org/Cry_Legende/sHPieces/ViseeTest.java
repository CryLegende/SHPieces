package org.Cry_Legende.sHPieces;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Le regard vise le centre d'une pièce : à moins du rayon, devant l'œil, pas plus loin que le premier bloc. */
class ViseeTest {

    @Test
    void droitDevant() {
        // œil en (0, 66.62, 0), regard vers +x : en plein dans le rayon, l'angle est nul
        assertEquals(0, Visee.angle(0, 66.62, 0, 1, 0, 0, 10, 66.62, 0, 64, 0.6), 1e-9);
        // à 0,5 du rayon, à 10 blocs : visable, sous un angle de 0,05
        assertEquals(0.05, Visee.angle(0, 66.62, 0, 1, 0, 0, 10, 66.62, 0.5, 64, 0.6), 1e-9);
    }

    @Test
    void horsDuRayonDerriereOuTropLoin() {
        assertTrue(Double.isNaN(Visee.angle(0, 0, 0, 1, 0, 0, 10, 0, 0.7, 64, 0.6)), "à 0,7 du rayon");
        assertTrue(Double.isNaN(Visee.angle(0, 0, 0, 1, 0, 0, -3, 0, 0, 64, 0.6)), "derrière l'œil");
        assertTrue(Double.isNaN(Visee.angle(0, 0, 0, 1, 0, 0, 70, 0, 0, 64, 0.6)), "au-delà de la portée");
        // un bloc à 8 : la pièce à 10 est derrière, celle à 7,5 devant
        assertTrue(Double.isNaN(Visee.angle(0, 0, 0, 1, 0, 0, 10, 0, 0, 8, 0.6)));
        assertEquals(0, Visee.angle(0, 0, 0, 1, 0, 0, 7.5, 0, 0, 8, 0.6), 1e-9);
    }

    /**
     * Deux pièces l'une derrière l'autre, vues en biais vers le bas : celle de devant passe près du rayon, mais la croix du
     * viseur est sur celle de derrière, qui a le plus petit angle.
     */
    @Test
    void enBiaisCelleSousLaCroix() {
        double dx = 6, dy = -1.62, n = Math.sqrt(dx * dx + dy * dy);
        double visee = Visee.angle(0.5, 66.62, 0.5, dx / n, dy / n, 0, 6.5, 65, 0.5, 64, 0.6);
        double devant = Visee.angle(0.5, 66.62, 0.5, dx / n, dy / n, 0, 5.5, 65, 0.5, 64, 0.6);
        assertEquals(0, visee, 1e-9);
        assertTrue(!Double.isNaN(devant) && devant > visee, "celle de devant est visable mais sous un plus grand angle : " + devant);
    }
}
