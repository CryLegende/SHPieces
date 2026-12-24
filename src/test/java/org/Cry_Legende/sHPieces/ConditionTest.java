package org.Cry_Legende.sHPieces;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.function.UnaryOperator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Les conditions de themes.<nom>.monnaie.si. */
class ConditionTest {

    private static UnaryOperator<String> phase(String valeur) {
        return texte -> texte.replace("%phase%", valeur);
    }

    @Test
    void uneValeurOuPlusieurs() {
        Condition c = Condition.lire("%phase% = avent|village");
        assertEquals(List.of("avent", "village"), c.valeurs());
        assertTrue(c.vraie(phase("avent")));
        assertTrue(c.vraie(phase("Village")));
        assertFalse(c.vraie(phase("fermee")));
        // le plugin qui répond est absent : le placeholder reste tel quel, la condition est fausse
        assertFalse(c.vraie(texte -> texte));
    }

    @Test
    void differentDe() {
        Condition c = Condition.lire("%phase%!=fermee");
        assertTrue(c.vraie(phase("avent")));
        assertFalse(c.vraie(phase("fermee")));
        // personne ne répond : fausse aussi, une monnaie d'évènement ne s'ouvre pas parce que le plugin de l'évènement manque
        assertFalse(c.vraie(texte -> texte));
        // rien après le signe : « n'est pas vide »
        Condition pleine = Condition.lire("%phase% != ");
        assertTrue(pleine.vraie(phase("avent")));
        assertFalse(pleine.vraie(phase("")));
    }

    @Test
    void uneLigneFausseEstNommee() {
        for (String ligne : List.of("%phase%", "= avent", "!= avent", "")) {
            String e = assertThrows(IllegalArgumentException.class, () -> Condition.lire(ligne)).getMessage();
            assertTrue(e.contains("« " + ligne + " »"), e);
        }
    }
}
