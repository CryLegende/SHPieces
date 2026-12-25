package org.Cry_Legende.sHPieces;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Le mouvement d'une pièce, tel que le jeu d'un joueur le montre à partir des seuls messages qu'il reçoit. */
class PasTest {

    /** Le délai de Moteur entre l'apparition d'une entité et son premier mouvement. */
    private static final int DELAI = 4;

    /** Une entité chez un joueur : elle apparaît, puis glisse vers chaque but reçu. */
    private static final class Client {
        final Pas.Cadence cadence;
        final long bougeable;
        double hauteur, angle, buts, butAngle;
        int reste;

        Client(Pas.Cadence cadence, long tick) {
            this.cadence = cadence;
            this.bougeable = tick + DELAI;
            int m = cadence.prochain(bougeable);
            this.hauteur = cadence.hauteur(m);
            this.angle = cadence.angle(m);
            this.buts = hauteur;
        }

        /** Un tick : le message qui part, puis le glissement du jeu. */
        void tick(long tick) {
            int m = tick < bougeable ? -1 : cadence.partant(tick);
            if (m >= 0) {
                buts += cadence.montee(m, cadence.premier(m, tick, bougeable));
                butAngle = cadence.vise(m) * 360.0 / 256;
                reste = cadence.glisse;
            }
            if (reste > 0) {
                hauteur += (buts - hauteur) / reste;
                angle += ecart(butAngle, angle) / reste;
                reste--;
            }
        }
    }

    /** L'écart entre deux angles, par le plus court. */
    private static double ecart(double a, double b) {
        double d = (a - b) % 360;
        return d > 180 ? d - 360 : d < -180 ? d + 360 : d;
    }

    @Test
    void autantDeMessagesQuAvantEnPlusDoux() {
        Pas p = Pas.pour(60, 0.08, 120, 3);
        assertEquals(120, p.cycle);
        assertEquals(2, p.tours);
        assertTrue(p.porte());
        // avant : quatre messages par tour pour chacune des trois entités, et un demi-tour à 0,17 pixel par tick
        int messages = p.porteuse.nombre() + 2 * p.portees.nombre();
        assertTrue(messages <= 24, messages + " messages par cycle");
        // un joueur Bedrock : trois entités qui flottent chacune de leur côté, pour à peine plus de messages
        assertTrue(3 * p.libre.nombre() <= 30, 3 * p.libre.nombre() + " messages par cycle sans porteuse");
        Client c = new Client(p.porteuse, 0);
        double avant = 0, vitesse = 0, accroc = 0, haut = 0, bas = 0;
        for (long t = 1; t <= 600; t++) {
            c.tick(t);
            double pixels = c.hauteur / 256, v = pixels - avant;
            if (t > 240) {
                accroc = Math.max(accroc, Math.abs(v - vitesse));
                assertEquals(1.28 * Math.sin(2 * Math.PI * (t + 1) / 120), pixels, 0.12, "au tick " + t);
            }
            haut = Math.max(haut, pixels);
            bas = Math.min(bas, pixels);
            avant = pixels;
            vitesse = v;
        }
        assertTrue(accroc < 0.03, "la vitesse change de " + accroc);
        assertEquals(1.28, haut, 0.1);
        assertEquals(-1.28, bas, 0.1);
    }

    /** Une pièce qui apparaît à n'importe quel moment est tout de suite où sont les autres, et y reste. */
    @Test
    void apparitionEnPhase() {
        Pas p = Pas.pour(60, 0.08, 120, 3);
        for (Pas.Cadence cadence : new Pas.Cadence[] {p.porteuse, p.portees, p.libre}) {
            Client reference = new Client(cadence, -1000);
            Client[] tardifs = new Client[120];
            for (long t = -999; t < 600; t++) {
                reference.tick(t);
                if (t >= 0 && t < 120) {
                    tardifs[(int) t] = new Client(cadence, t);
                }
                for (Client c : tardifs) {
                    if (c == null || t < c.bougeable) {
                        continue;
                    }
                    c.tick(t);
                    if (c.reste > 0) {
                        assertEquals(reference.hauteur, c.hauteur, 16, "hauteur au tick " + t);
                        assertEquals(0, ecart(reference.angle, c.angle), 3, "angle au tick " + t);
                    }
                }
            }
        }
    }

    /** Pour tout réglage : un tour à vitesse constante, jamais une demi-tour en un message, un flottement qui se referme. */
    @Test
    void tousLesReglages() {
        for (int tour : new int[] {4, 5, 7, 10, 20, 37, 60, 61, 90, 100, 240, 400, 1000, 3000, 6000}) {
            for (double amplitude : new double[] {0, 0.08, 0.5}) {
                Pas p = Pas.pour(tour, amplitude, 120, 3);
                String ou = "tour " + tour + ", flottement " + amplitude;
                assertEquals(amplitude > 0, p.porte(), ou);
                // la durée de glissement est écrite une fois sur l'entité : la même, portée ou non (joueur Bedrock)
                assertEquals(p.portees.glisse, p.porteuse.glisse, ou);
                assertEquals(p.portees.glisse, p.libre.glisse, ou);
                double reel = p.cycle / (double) p.tours;
                assertTrue(Math.abs(reel - tour) <= Math.max(1, tour * 0.05), ou + " : tour de " + reel);
                for (Pas.Cadence cadence : new Pas.Cadence[] {p.porteuse, p.portees, p.libre}) {
                    long somme = 0;
                    int ticks = 0;
                    for (int m = 0; m < cadence.nombre(); m++) {
                        somme += cadence != p.portees ? cadence.montee(m, false) : 0;
                        ticks += cadence.duree(m);
                        assertTrue(cadence.duree(m) <= cadence.glisse, ou);
                    }
                    assertEquals(0, somme, ou + " : le flottement ne revient pas à sa hauteur");
                    assertEquals(p.cycle, ticks, ou);
                    assertTrue(cadence.glisse <= Pas.DUREE_MAX, ou);
                    Client c = new Client(cadence, 0);
                    double angle = c.angle;
                    for (long t = 1; t < Math.min(2000, 3L * p.cycle); t++) {
                        c.tick(t);
                        if (t > DELAI + cadence.glisse) {
                            assertEquals(360 / reel, c.angle - angle, Math.max(0.8, 4 / reel * 4), ou + " au tick " + t);
                        }
                        angle = c.angle;
                    }
                }
            }
        }
    }

    @Test
    void sansRotation() {
        Pas p = Pas.pour(0, 0.08, 120, 3);
        assertFalse(p.actif());
        assertFalse(p.porte());
    }

    @Test
    void sansFlottementPersonneNePorte() {
        Pas p = Pas.pour(60, 0, 120, 3);
        assertFalse(p.porte());
        assertSame(p.cadence(0), p.cadence(2));
        assertTrue(p.portees.nombre() <= 3 * p.tours, "trois messages par tour au plus");
    }
}
