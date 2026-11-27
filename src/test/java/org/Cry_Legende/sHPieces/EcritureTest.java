package org.Cry_Legende.sHPieces;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** pieces.yml est écrit hors du fil principal, et le fichier finit toujours sur le dernier état. */
class EcritureTest {

    @TempDir
    Path dossier;

    @Test
    void leDernierEtatGagne() throws IOException {
        Path f = dossier.resolve("pieces.yml");
        Ecriture e = new Ecriture(f);
        AtomicInteger echecs = new AtomicInteger();
        for (int i = 1; i <= 500; i++) {
            e.demander("prochain-id: " + i + "\n", x -> echecs.incrementAndGet());
        }
        e.attendre();
        assertEquals("prochain-id: 500\n", Files.readString(f, StandardCharsets.UTF_8));
        assertFalse(Files.exists(dossier.resolve("pieces.yml.tmp")), "le fichier à côté est mis en place");
        e.demander("prochain-id: 501\n", x -> echecs.incrementAndGet());
        e.fermer();
        assertEquals("prochain-id: 501\n", Files.readString(f, StandardCharsets.UTF_8), "l'arrêt écrit ce qui attendait");
        assertEquals(0, echecs.get());
        // une fois arrêté, une demande est écrite tout de suite, sur le fil qui la fait
        e.demander("prochain-id: 502\n", x -> echecs.incrementAndGet());
        assertEquals("prochain-id: 502\n", Files.readString(f, StandardCharsets.UTF_8));
    }

    @Test
    void unEchecEstDit() throws IOException {
        // un dossier à la place du fichier : il ne peut pas être remplacé
        Path f = dossier.resolve("pieces.yml");
        Files.createDirectories(f.resolve("dedans"));
        Ecriture e = new Ecriture(f);
        AtomicInteger echecs = new AtomicInteger();
        e.demander("prochain-id: 1\n", x -> echecs.incrementAndGet());
        e.fermer();
        assertTrue(echecs.get() >= 1);
    }
}
