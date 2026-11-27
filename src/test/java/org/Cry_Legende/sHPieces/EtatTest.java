package org.Cry_Legende.sHPieces;

import org.junit.jupiter.api.Test;

import java.util.SplittableRandom;
import java.util.UUID;
import java.util.random.RandomGenerator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Ce qu'un joueur a ramassé, quand ça lui revient, et l'allure de chaque pièce pour lui. */
class EtatTest {

    /** Un tirage qui sort toujours le plus petit nombre (émeraude dès que la chance dépasse 0), et un qui sort le plus grand. */
    private static final RandomGenerator BAS = () -> 0L, HAUT = () -> -1L;

    private static Etat etat() {
        return new Etat(UUID.randomUUID());
    }

    /** Un tirage qui sort toujours le plus petit nombre et compte combien de fois on l'a fait. */
    private static final class Compteur implements RandomGenerator {
        int tirages;

        @Override
        public long nextLong() {
            tirages++;
            return 0L;
        }
    }

    private static Carte carte(int... numeros) {
        Registre r = new Registre();
        for (int n : numeros) {
            r.remettre(n, "world", n, 65, 0);
        }
        return Carte.construire(r);
    }

    @Test
    void rienAvantLeMoment() {
        Etat e = etat();
        e.ajouter(5, 301_000);
        assertTrue(e.collectees.get(5));
        assertEquals(301_000, e.prochainRetour());
        assertEquals(0, e.retours(300_999));
        assertTrue(e.collectees.get(5));
        assertEquals(1, e.retours(301_000));
        assertEquals(5, e.revenues[0]);
        assertFalse(e.collectees.get(5));
        assertEquals(Long.MAX_VALUE, e.prochainRetour());
    }

    /** Les pièces reviennent chacune à son heure, dans l'ordre où elles ont été prises. */
    @Test
    void chaquePieceRevientALaSienne() {
        Etat e = etat();
        for (int i = 0; i < 40; i++) {
            e.ajouter(100 + i, i * 1000L + 300_000);
        }
        assertEquals(40, e.ramassees());
        assertEquals(300_000, e.prochainRetour());
        assertEquals(3, e.retours(302_500));
        assertEquals(100, e.revenues[0]);
        assertEquals(101, e.revenues[1]);
        assertEquals(102, e.revenues[2]);
        assertEquals(37, e.ramassees());
        assertEquals(303_000, e.prochainRetour());
        assertFalse(e.collectees.get(100));
        assertTrue(e.collectees.get(103));
        assertEquals(37, e.retours(Long.MAX_VALUE - 1));
        assertEquals(0, e.ramassees());
    }

    @Test
    void unePieceDejaRamasseeNeCompteQuUneFois() {
        Etat e = etat();
        e.ajouter(1, 1000);
        e.ajouter(1, 1500);
        assertEquals(1, e.ramassees());
        assertEquals(1000, e.prochainRetour());
    }

    @Test
    void oublierRemetToutEtLaSerieMaisPasLeTotal() {
        Etat e = etat();
        e.ajouter(1, 1000);
        e.total = 12;
        e.rang = 4;
        e.dernierMs = 500;
        e.oublier();
        assertEquals(0, e.ramassees());
        assertFalse(e.collectees.get(1));
        assertEquals(0, e.rang);
        assertEquals(Serie.AUCUN, e.dernierMs);
        assertEquals(0, e.serie(10, 3000));
        assertEquals(12, e.total, "reset ne remet pas le total à zéro");
        // reprend normalement ensuite
        e.ajouter(1, 1000);
        assertTrue(e.collectees.get(1));
    }

    @Test
    void serieAffichee() {
        Etat e = etat();
        assertEquals(0, e.serie(1000, 3000));
        e.rang = 2;
        e.dernierMs = 1000;
        assertEquals(3, e.serie(3000, 3000));
        assertEquals(0, e.serie(4500, 3000));
    }

    /** Une pièce retirée par un admin sort de l'état de chacun ; les autres restent, avec leur heure de retour. */
    @Test
    void pieceRetireeOublieeDeLEtat() {
        Etat e = etat();
        e.ajouter(1, 1000);
        e.ajouter(2, 2000);
        e.ajouter(3, 3000);
        e.reconcilier(carte(1, 3));
        assertEquals(2, e.ramassees());
        assertTrue(e.collectees.get(1));
        assertFalse(e.collectees.get(2));
        assertTrue(e.collectees.get(3));
        assertEquals(1000, e.prochainRetour());
        assertEquals(1, e.retours(1000));
        assertEquals(1, e.revenues[0]);
        e.reconcilier(Carte.VIDE);
        assertEquals(0, e.ramassees());
        assertFalse(e.collectees.get(3));
        assertEquals(Long.MAX_VALUE, e.prochainRetour());
    }

    /**
     * Une pièce sortie en émeraude le reste, quoi que sortent les tirages suivants, jusqu'à ce qu'il la ramasse ; une pièce
     * d'or aussi. Ramassée, elle oublie son allure ; revenue, elle est tirée de nouveau.
     */
    @Test
    void allureGardeeJusquAuRamassage() {
        Etat e = etat();
        assertTrue(e.emeraude(5, 0.1, BAS));
        assertTrue(e.emeraude(5, 0.1, HAUT), "la revoir ne la tire pas de nouveau");
        assertFalse(e.emeraude(6, 0.1, HAUT));
        assertFalse(e.emeraude(6, 0.1, BAS), "une pièce d'or reste d'or");
        e.ajouter(5, 301_000);
        assertFalse(e.tirees.get(5));
        assertFalse(e.enEmeraude.get(5));
        assertTrue(e.tirees.get(6), "les autres gardent la leur");
        assertEquals(1, e.retours(301_000));
        assertFalse(e.emeraude(5, 0.1, HAUT), "revenue, elle est tirée de nouveau");
        assertTrue(e.tirees.get(5));
    }

    /** Un seul tirage par apparition, aussi souvent qu'on demande son allure ; un de plus après un ramassage. */
    @Test
    void unTirageParApparition() {
        Etat e = etat();
        Compteur c = new Compteur();
        for (int i = 0; i < 10; i++) {
            assertTrue(e.emeraude(7, 0.5, c));
        }
        assertEquals(1, c.tirages);
        e.ajouter(7, 1000);
        e.retours(1000);
        e.emeraude(7, 0.5, c);
        assertEquals(2, c.tirages);
    }

    /** Chance nulle : rien n'est tiré, la pièce est d'or. Chance pleine : toujours émeraude. */
    @Test
    void chanceNulleOuPleine() {
        Etat e = etat();
        Compteur c = new Compteur();
        assertFalse(e.emeraude(3, 0, c));
        assertEquals(0, c.tirages);
        assertFalse(e.tirees.get(3));
        assertTrue(e.emeraude(4, 1, HAUT));
        SplittableRandom hasard = new SplittableRandom(1);
        for (int id = 10; id < 1010; id++) {
            assertTrue(e.emeraude(id, 1, hasard));
        }
    }

    /** /shpieces reset oublie toutes les allures, sans toucher au compte des émeraudes ; une pièce retirée oublie la sienne. */
    @Test
    void oublierEtReconcilierEffacentLesAllures() {
        Etat e = etat();
        e.emeraude(1, 0.5, BAS);
        e.emeraude(2, 0.5, BAS);
        e.emeraude(3, 0.5, HAUT);
        e.reconcilier(carte(1, 3));
        assertTrue(e.enEmeraude.get(1));
        assertFalse(e.tirees.get(2));
        assertFalse(e.enEmeraude.get(2));
        assertTrue(e.tirees.get(3));
        assertFalse(e.enEmeraude.get(3));
        e.emeraudes = 4;
        e.total = 12;
        e.oublier();
        assertTrue(e.tirees.isEmpty());
        assertTrue(e.enEmeraude.isEmpty());
        assertEquals(4, e.emeraudes, "reset ne remet pas les émeraudes à zéro");
        assertEquals(12, e.total);
        assertFalse(e.emeraude(1, 0.5, HAUT), "tirée de nouveau");
    }
}
