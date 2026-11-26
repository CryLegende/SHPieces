package org.Cry_Legende.sHPieces;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** parcours.yml : ce que les commandes écrivent se relit à l'identique, et ce qui est écrit à la main est vérifié. */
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
        Parcours bassin = new Parcours("bassin", "Le bassin d'Henri", "world");
        bassin.pieces.add(new Piece(1, bassin, 10.5, 65.0, 3.5));
        bassin.pieces.add(new Piece(4, bassin, -2.5, 64.5, -30.5));
        r.parcours.put("bassin", bassin);
        Parcours vide = new Parcours("moulin-2", "Moulin", "world_nether");
        r.parcours.put("moulin-2", vide);
        r.prochain = 7;
        return r;
    }

    @Test
    void ecritureEtRelectureIdentiques() {
        Registre a = exemple();
        Registre b = Registre.lire(yaml(a.ecrire()));
        assertEquals(2, b.parcours.size());
        assertEquals(7, b.prochain);
        Parcours bassin = b.parcours.get("bassin");
        assertEquals("Le bassin d'Henri", bassin.nom);
        assertEquals("world", bassin.monde);
        assertEquals(2, bassin.pieces.size());
        Piece p = bassin.piece(4);
        assertEquals(-2.5, p.x);
        assertEquals(64.5, p.y);
        assertEquals(-30.5, p.z);
        assertEquals("world_nether", b.parcours.get("moulin-2").monde);
        assertTrue(b.parcours.get("moulin-2").pieces.isEmpty());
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
    }

    @Test
    void registreVide() {
        Registre r = Registre.lire(yaml(new Registre().ecrire()));
        assertTrue(r.parcours.isEmpty());
        assertEquals(1, r.prochain);
        assertTrue(Registre.lire(yaml("")).parcours.isEmpty());
    }

    @Test
    void prochainNumeroJamaisSousUnNumeroExistant() {
        Registre r = Registre.lire(yaml("""
                prochain-id: 2
                parcours:
                  a:
                    nom: A
                    monde: world
                    pieces:
                      - id: 9
                        x: 1
                        y: 2
                        z: 3
                """));
        assertEquals(10, r.prochain);
        assertNull(r.piece(2));
        assertEquals(1.0, r.piece(9).x);
    }

    @Test
    void unNumeroNeSeRepetePas() {
        String texte = """
                parcours:
                  a:
                    monde: world
                    pieces:
                      - id: 1
                        x: 1
                        y: 2
                        z: 3
                  b:
                    monde: world
                    pieces:
                      - id: 1
                        x: 5
                        y: 2
                        z: 3
                """;
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> Registre.lire(yaml(texte)));
        assertTrue(e.getMessage().contains("parcours.b.pieces[1].id"), e.getMessage());
    }

    @Test
    void valeursFaussesNommees() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> Registre.lire(yaml("""
                parcours:
                  Mon Parcours:
                    monde: world
                """)));
        assertTrue(e.getMessage().contains("parcours.Mon Parcours"), e.getMessage());
        e = assertThrows(IllegalArgumentException.class, () -> Registre.lire(yaml("""
                parcours:
                  a:
                    nom: A
                """)));
        assertTrue(e.getMessage().contains("parcours.a.monde"), e.getMessage());
        e = assertThrows(IllegalArgumentException.class, () -> Registre.lire(yaml("""
                parcours:
                  a:
                    monde: world
                    pieces:
                      - id: 1
                        x: beaucoup
                        y: 2
                        z: 3
                """)));
        assertTrue(e.getMessage().contains("parcours.a.pieces[1].x"), e.getMessage());
        e = assertThrows(IllegalArgumentException.class, () -> Registre.lire(yaml("""
                parcours:
                  a:
                    monde: world
                    pieces:
                      - id: 0
                        x: 1
                        y: 2
                        z: 3
                """)));
        assertTrue(e.getMessage().contains("parcours.a.pieces[1].id"), e.getMessage());
    }

    @Test
    void identifiants() {
        assertTrue(Registre.IDENTIFIANT.matcher("bassin-2_b").matches());
        assertFalse(Registre.IDENTIFIANT.matcher("Bassin").matches());
        assertFalse(Registre.IDENTIFIANT.matcher("le bassin").matches());
        assertFalse(Registre.IDENTIFIANT.matcher("").matches());
        assertFalse(Registre.IDENTIFIANT.matcher("a".repeat(33)).matches());
    }
}
