package org.Cry_Legende.sHPieces;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Les nombres tels que les joueurs les lisent. */
class TextesTest {

    @Test
    void unTotalAUneEspaceEntreLesMilliers() {
        assertEquals("0", Textes.nombre(0));
        assertEquals("700", Textes.nombre(700));
        assertEquals("4 050", Textes.nombre(4050));
        assertEquals("1 212,50", Textes.nombre(1212.5));
        assertEquals("12 345 678", Textes.nombre(12_345_678));
        assertEquals("0,05", Textes.nombre(0.05));
        // 0,1 ajouté trente fois ne tombe pas juste en binaire
        double somme = 0;
        for (int i = 0; i < 30; i++) {
            somme += 0.1;
        }
        assertEquals("3", Textes.nombre(somme));
        assertEquals("1", Textes.nombre(0.999));
        assertEquals("-50", Textes.nombre(-50));
    }
}
