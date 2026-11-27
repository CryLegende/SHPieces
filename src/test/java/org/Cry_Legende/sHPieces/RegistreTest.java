package org.Cry_Legende.sHPieces;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** pieces.yml : ce que l'éditeur écrit se relit à l'identique, ce qui est écrit à la main est vérifié, parcours.yml est repris. */
class RegistreTest {

    private static YamlConfiguration yaml(String texte) {
        YamlConfiguration f = new YamlConfiguration();
        try {
            f.loadFromString(texte);
        } catch (InvalidConfigurationException e) {
            throw new IllegalStateException(e);
        }
        return f;
    }

    private static Registre exemple() {
        Registre r = new Registre();
        r.prochain = 33;
        r.poser("spawn", 10.5, 65.0, 3.5);
        r.poser("spawn", -2.5, 64.9375, -30.5);
        r.poser("l'autre monde", 0.5, 70.5, 0.5);
        return r;
    }

    @Test
    void ecritureEtRelectureIdentiques() {
        Registre a = exemple();
        Registre b = Registre.lire(yaml(a.ecrire()));
        assertEquals(3, b.nombre());
        assertEquals(36, b.prochain);
        Piece p = b.piece(34);
        assertEquals("spawn", p.nomMonde);
        assertEquals(-2.5, p.x);
        assertEquals(64.9375, p.y);
        assertEquals(-30.5, p.z);
        assertEquals("l'autre monde", b.piece(35).nomMonde);
        // ce qu'on relit s'écrit pareil
        assertEquals(a.ecrire(), b.ecrire());
    }

    @Test
    void fichierEnBlocsSansAccoladesNiCrochets() {
        String texte = exemple().ecrire();
        for (String ligne : texte.split("\n")) {
            if (!ligne.startsWith("#")) {
                assertFalse(ligne.contains("{") || ligne.contains("["), ligne);
            }
        }
        assertTrue(texte.contains("prochain-id: 36\n"));
        assertTrue(texte.contains("pieces:\n  - id: 33\n    monde: 'spawn'\n    x: 10.5\n    y: 65.0\n    z: 3.5\n"), texte);
    }

    @Test
    void registreVide() {
        String texte = new Registre().ecrire();
        assertFalse(texte.contains("pieces:"), "une liste vide ne s'écrit pas");
        Registre r = Registre.lire(yaml(texte));
        assertEquals(0, r.nombre());
        assertEquals(1, r.prochain);
        assertEquals(0, Registre.lire(yaml("")).nombre());
    }

    /** Un numéro n'est jamais redonné : ni après un retrait, ni quand le fichier dit un prochain-id trop bas. */
    @Test
    void numeroJamaisRedonne() {
        Registre r = new Registre();
        Piece a = r.poser("world", 0.5, 65, 0.5);
        Piece b = r.poser("world", 1.5, 65, 0.5);
        r.pieces.remove(b.id);
        Piece c = r.poser("world", 2.5, 65, 0.5);
        assertEquals(1, a.id);
        assertEquals(2, b.id);
        assertEquals(3, c.id, "le numéro 2, retiré, n'est pas redonné");
        // la pièce retirée revient sous son propre numéro, sans faire reculer le prochain
        r.remettre(2, "world", 1.5, 65, 0.5);
        assertEquals(4, r.prochain);
        assertEquals(4, r.poser("world", 3.5, 65, 0.5).id);
        Registre lu = Registre.lire(yaml("""
                prochain-id: 2
                pieces:
                  - id: 9
                    monde: world
                    x: 1
                    y: 2
                    z: 3
                """));
        assertEquals(10, lu.prochain);
        assertNull(lu.piece(2));
        assertEquals(1.0, lu.piece(9).x);
    }

    @Test
    void unNumeroNeSeRepetePas() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> Registre.lire(yaml("""
                pieces:
                  - id: 1
                    monde: world
                    x: 1
                    y: 2
                    z: 3
                  - id: 1
                    monde: world
                    x: 5
                    y: 2
                    z: 3
                """)));
        assertTrue(e.getMessage().contains("pieces[2].id"), e.getMessage());
    }

    @Test
    void valeursFaussesNommees() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> Registre.lire(yaml("""
                pieces:
                  - id: 1
                    x: 1
                    y: 2
                    z: 3
                """)));
        assertTrue(e.getMessage().contains("pieces[1].monde"), e.getMessage());
        e = assertThrows(IllegalArgumentException.class, () -> Registre.lire(yaml("""
                pieces:
                  - id: 1
                    monde: world
                    x: beaucoup
                    y: 2
                    z: 3
                """)));
        assertTrue(e.getMessage().contains("pieces[1].x"), e.getMessage());
        e = assertThrows(IllegalArgumentException.class, () -> Registre.lire(yaml("""
                pieces:
                  - id: 0
                    monde: world
                    x: 1
                    y: 2
                    z: 3
                """)));
        assertTrue(e.getMessage().contains("pieces[1].id"), e.getMessage());
        e = assertThrows(IllegalArgumentException.class, () -> Registre.lire(yaml("prochain-id: bientôt")));
        assertTrue(e.getMessage().contains("prochain-id"), e.getMessage());
        e = assertThrows(IllegalArgumentException.class, () -> Registre.lire(yaml("pieces: 3")));
        assertTrue(e.getMessage().contains("pieces"), e.getMessage());
        e = assertThrows(IllegalArgumentException.class, () -> Registre.lire(yaml("pieces:\n  - 3")));
        assertTrue(e.getMessage().contains("pieces[1]"), e.getMessage());
    }

    /** Le parcours.yml d'Opale : 32 pièces retirées, prochain-id 33. Rien d'autre à reprendre que ce numéro. */
    @Test
    void repriseDuParcoursDOpale() {
        Registre r = Registre.depuisParcours(yaml("""
                # Parcours et pièces de SHPieces.
                prochain-id: 33
                """));
        assertEquals(0, r.nombre());
        assertEquals(33, r.prochain);
        assertEquals(33, r.poser("spawn", 0.5, 65, 0.5).id);
    }

    /** Un parcours.yml avec des pièces : chacune garde son numéro et prend le monde de son parcours. */
    @Test
    void repriseDesPiecesDesParcours() {
        Registre r = Registre.depuisParcours(yaml("""
                prochain-id: 12
                parcours:
                  bassin:
                    nom: Le bassin
                    monde: spawn
                    pieces:
                      - id: 3
                        x: 10.5
                        y: 65.0
                        z: 3.5
                      - id: 7
                        x: 11.5
                        y: 65.0
                        z: 3.5
                  haut:
                    nom: En haut
                    monde: spawn_haut
                    pieces:
                      - id: 15
                        x: -1.5
                        y: 90.0
                        z: 2.5
                  vide:
                    nom: Vide
                    monde: spawn
                """));
        assertEquals(3, r.nombre());
        assertEquals("spawn", r.piece(3).nomMonde);
        assertEquals(11.5, r.piece(7).x);
        assertEquals("spawn_haut", r.piece(15).nomMonde);
        assertEquals(16, r.prochain, "au-dessus du plus grand numéro");
        // et ce qui s'écrit ensuite se relit en pieces.yml
        Registre b = Registre.lire(yaml(r.ecrire()));
        assertEquals(r.ecrire(), b.ecrire());
    }

    @Test
    void repriseDUnParcoursFauxNommee() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> Registre.depuisParcours(yaml("""
                parcours:
                  bassin:
                    monde: spawn
                    pieces:
                      - id: 3
                        x: 10.5
                        y: rien
                        z: 3.5
                """)));
        assertTrue(e.getMessage().contains("parcours.bassin.pieces[1].y"), e.getMessage());
        e = assertThrows(IllegalArgumentException.class, () -> Registre.depuisParcours(yaml("""
                parcours:
                  a:
                    monde: spawn
                    pieces:
                      - id: 3
                        x: 1
                        y: 2
                        z: 3
                  b:
                    monde: spawn
                    pieces:
                      - id: 3
                        x: 1
                        y: 2
                        z: 4
                """)));
        assertTrue(e.getMessage().contains("parcours.b.pieces[1].id"), e.getMessage());
    }

    @Test
    void nombresEcrits() {
        assertEquals("65.0", Registre.nombre(65));
        assertEquals("64.9375", Registre.nombre(64.9375));
        assertEquals("-30.5", Registre.nombre(-30.5));
        assertEquals("0.1", Registre.nombre(0.1));
    }
}
