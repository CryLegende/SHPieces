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
}
