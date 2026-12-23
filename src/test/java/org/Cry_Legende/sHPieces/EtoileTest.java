package org.Cry_Legende.sHPieces;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/** L'étoile du jour : quand le jour change, où elle va, et ce qu'on en garde dans etat.yml. */
class EtoileTest {

    private static final long NOEL = LocalDate.of(2026, 12, 25).toEpochDay();

    /** À 5 h 59 c'est encore la veille ; à 6 h le jour change. */
    @Test
    void leJourChangeALHeureVoulue() {
        assertEquals(NOEL - 1, Etoile.jour(LocalDateTime.of(2026, 12, 25, 5, 59, 59), 6));
        assertEquals(NOEL, Etoile.jour(LocalDateTime.of(2026, 12, 25, 6, 0), 6));
        assertEquals(NOEL, Etoile.jour(LocalDateTime.of(2026, 12, 26, 2, 0), 6));
        assertEquals(NOEL, Etoile.jour(LocalDateTime.of(2026, 12, 25, 0, 0), 0));
        assertEquals(LocalDate.of(2026, 12, 31).toEpochDay(), Etoile.jour(LocalDateTime.of(2027, 1, 1, 3, 0), 6));
    }

    /** Jamais deux jours de suite au même endroit, et toutes les autres places sortent. */
    @Test
    void jamaisLaPlaceDeLaVeille() {
        SplittableRandom hasard = new SplittableRandom(3);
        List<Integer> candidates = List.of(4, 8, 15, 16, 23);
        Set<Integer> sorties = new HashSet<>();
        for (int i = 0; i < 2000; i++) {
            int place = Etoile.tirer(candidates, 15, hasard);
            assertNotEquals(15, place);
            sorties.add(place);
        }
        assertEquals(Set.of(4, 8, 16, 23), sorties);
    }

    @Test
    void uneSeulePieceOuAucune() {
        SplittableRandom hasard = new SplittableRandom(3);
        assertEquals(7, Etoile.tirer(List.of(7), 7, hasard), "une seule pièce : l'étoile y revient");
        assertEquals(0, Etoile.tirer(List.of(), 7, hasard));
        assertEquals(7, Etoile.tirer(List.of(7), 0, hasard));
    }

    private static Memoire relire(Memoire m) throws InvalidConfigurationException {
        YamlConfiguration f = new YamlConfiguration();
        f.loadFromString(m.ecrire());
        return Memoire.lire(f);
    }

    @Test
    void laMemoireSeRelitCommeElleSEcrit() throws InvalidConfigurationException {
        Memoire m = new Memoire();
        Memoire vide = relire(m);
        assertEquals("", vide.theme);
        assertEquals(Long.MIN_VALUE, vide.jour);
        assertEquals(0, vide.piece);
        m.theme = "l'hiver";
        m.jour = NOEL;
        m.piece = 41;
        m.veille = 143;
        m.prises = 12;
        Memoire relue = relire(m);
        assertEquals("l'hiver", relue.theme);
        assertEquals(NOEL, relue.jour);
        assertEquals(41, relue.piece);
        assertEquals(143, relue.veille);
        assertEquals(12, relue.prises);
    }

    /** Un etat.yml abîmé à la main ne bloque rien : une étoile sera tirée de nouveau. */
    @Test
    void uneMemoireIllisibleEstOubliee() throws InvalidConfigurationException {
        YamlConfiguration f = new YamlConfiguration();
        f.loadFromString("theme: 12\netoile:\n  jour: hier\n  piece: ici\n");
        Memoire m = Memoire.lire(f);
        assertEquals("12", m.theme);
        assertEquals(Long.MIN_VALUE, m.jour);
        assertEquals(0, m.piece);
    }
}
