package org.Cry_Legende.sHPieces;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Ce qu'un joueur a ramassé et quand ça lui revient. */
class EtatTest {

    private static Etat etat() {
        return new Etat(UUID.randomUUID());
    }

    @Test
    void rienAvantLeMoment() {
        Etat e = etat();
        e.ajouter(5, "bassin", 1_000, 301_000);
        assertTrue(e.collectees.get(5));
        assertEquals(1, e.compte("bassin"));
        assertEquals(301_000, e.prochainRetour());
        assertEquals(0, e.retours(300_999));
        assertTrue(e.collectees.get(5));
        assertEquals(1, e.retours(301_000));
        assertEquals(5, e.revenues[0]);
        assertFalse(e.collectees.get(5));
        assertEquals(0, e.compte("bassin"));
        assertEquals(Long.MAX_VALUE, e.prochainRetour());
    }

    /** Les pièces reviennent chacune à son heure, dans l'ordre où elles ont été prises. */
    @Test
    void chaquePieceARevientALaSienne() {
        Etat e = etat();
        for (int i = 0; i < 40; i++) {
            e.ajouter(100 + i, i % 2 == 0 ? "a" : "b", i * 1000L, i * 1000L + 300_000);
        }
        assertEquals(20, e.compte("a"));
        assertEquals(20, e.compte("b"));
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
        e.ajouter(1, "a", 0, 1000);
        e.ajouter(1, "a", 500, 1500);
        assertEquals(1, e.ramassees());
        assertEquals(1, e.compte("a"));
        assertEquals(1000, e.prochainRetour());
    }

    @Test
    void debutDuTourEstLaPlusAncienne() {
        Etat e = etat();
        e.ajouter(1, "a", 5_000, 305_000);
        e.ajouter(2, "b", 1_000, 301_000);
        e.ajouter(3, "a", 9_000, 309_000);
        assertEquals(5_000, e.debut("a"));
        assertEquals(1_000, e.debut("b"));
        assertEquals(Long.MAX_VALUE, e.debut("c"));
    }

    @Test
    void oublierRemetToutEtLaSerie() {
        Etat e = etat();
        e.ajouter(1, "a", 0, 1000);
        e.rang = 4;
        e.dernierMs = 500;
        e.oublier();
        assertEquals(0, e.ramassees());
        assertFalse(e.collectees.get(1));
        assertEquals(0, e.compte("a"));
        assertEquals(0, e.rang);
        assertEquals(Serie.AUCUN, e.dernierMs);
        assertEquals(0, e.serie(10, 3000));
        // reprend normalement ensuite
        e.ajouter(1, "a", 0, 1000);
        assertEquals(1, e.compte("a"));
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

    @Test
    void pieceRetireeParUnAdmin() {
        Etat e = etat();
        e.ajouter(1, "a", 0, 1000);
        e.ajouter(2, "a", 0, 2000);
        e.reconcilier(Carte.VIDE);
        assertEquals(0, e.ramassees());
        assertFalse(e.collectees.get(1));
        assertEquals(0, e.compte("a"));
    }
}
