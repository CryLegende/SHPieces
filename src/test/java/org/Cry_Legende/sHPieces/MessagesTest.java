package org.Cry_Legende.sHPieces;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** messages.yml suit le format de la maison, et le code ne lit que des clés qui existent. */
class MessagesTest {

    private static YamlConfiguration jar() {
        return YamlConfiguration.loadConfiguration(new InputStreamReader(
                MessagesTest.class.getResourceAsStream("/messages.yml"), StandardCharsets.UTF_8));
    }

    /** « &7&l« &<couleur>&lSH &8&l» » : le préfixe de tous les messages du chat, suivi du texte en &7 ou d'un mot important dans une couleur de type. */
    private static final Pattern PREFIXE = Pattern.compile("^&7&l« &([aec6])&lSH &8&l» &[7aec6].+");
    /** Un « Libellé : valeur » : un mot, des deux-points entourés d'espaces. */
    private static final Pattern LIBELLE = Pattern.compile("[\\p{L}]+ : ");

    @Test
    void chaqueMessageDuChatALeBonPrefixe() {
        YamlConfiguration m = jar();
        int n = 0;
        for (String cle : m.getConfigurationSection("chat").getKeys(false)) {
            String texte = m.getString("chat." + cle);
            // une ligne de liste continue le message qui la précède : pas de préfixe
            if (!texte.isEmpty() && !cle.endsWith("-ligne")) {
                n++;
                assertTrue(PREFIXE.matcher(texte).matches(), "chat." + cle + " : " + texte);
            }
        }
        assertTrue(n > 20);
    }

    /** La couleur du préfixe est celle du type du message : &a succès, &e information, &6 avertissement, &c erreur. */
    @Test
    void couleurDuTypeDansLePrefixe() {
        YamlConfiguration m = jar();
        for (String cle : List.of("parcours-termine", "parcours-record", "parcours-cree", "piece-ajoutee", "piece-retiree", "reload-ok", "reset-ok", "tp-ok", "apercu-actif")) {
            assertTrue(m.getString("chat." + cle).startsWith("&7&l« &a&lSH"), cle);
        }
        for (String cle : List.of("usage", "usage-trail", "info", "info-cout", "info-pas", "parcours-liste-entete", "apercu-coupe")) {
            assertTrue(m.getString("chat." + cle).startsWith("&7&l« &e&lSH"), cle);
        }
        for (String cle : List.of("piece-existe", "info-erreurs")) {
            assertTrue(m.getString("chat." + cle).startsWith("&7&l« &6&lSH"), cle);
        }
        for (String cle : List.of("joueur-seulement", "parcours-existe", "parcours-inconnu", "piece-aucune", "reload-erreur", "joueur-inconnu", "info-arrete")) {
            assertTrue(m.getString("chat." + cle).startsWith("&7&l« &c&lSH"), cle);
        }
    }

    @Test
    void jamaisUnLibelleDeuxPointsValeur() {
        YamlConfiguration m = jar();
        for (String cle : m.getKeys(true)) {
            String texte = m.getString(cle);
            if (m.isString(cle) && !cle.startsWith("placeholders")) {
                assertFalse(LIBELLE.matcher(texte).find(), cle + " : " + texte);
            }
        }
    }

    @Test
    void chaqueCleLueParLeCodeExiste() throws IOException {
        YamlConfiguration m = jar();
        Pattern envoyer = Pattern.compile("envoyer\\([^\"\\n]*\"([a-z0-9-]+)\"");
        Pattern texte = Pattern.compile("texte\\(\"([a-z0-9.-]+)\"");
        Pattern ternaire = Pattern.compile("\"(parcours-record|parcours-termine|apercu-actif|apercu-coupe)\"");
        Set<String> lues = new HashSet<>();
        try (Stream<Path> fichiers = Files.walk(Path.of("src/main/java"))) {
            // Reglages lit config.yml avec la même méthode : seul le reste lit messages.yml
            for (Path f : fichiers.filter(p -> p.toString().endsWith(".java") && !p.endsWith("Reglages.java")).toList()) {
                String source = Files.readString(f, StandardCharsets.UTF_8);
                for (Matcher x = envoyer.matcher(source); x.find(); ) {
                    lues.add("chat." + x.group(1));
                }
                for (Matcher x = texte.matcher(source); x.find(); ) {
                    lues.add(x.group(1));
                }
                if (f.getFileName().toString().equals("Moteur.java") || f.getFileName().toString().equals("Commandes.java")) {
                    for (Matcher x = ternaire.matcher(source); x.find(); ) {
                        lues.add("chat." + x.group(1));
                    }
                }
            }
        }
        assertTrue(lues.size() > 25, lues.toString());
        for (String cle : lues) {
            assertNotNull(m.getString(cle), "le code lit « " + cle + " », absent de messages.yml");
        }
        // et l'inverse : rien d'inutile dans messages.yml, hors ce que le code compose lui-même
        List<String> composes = List.of("chat.piece", "temps.minutes", "temps.secondes");
        for (String cle : m.getKeys(true)) {
            if (m.isString(cle) && !lues.contains(cle) && !composes.contains(cle) && !cle.equals("placeholders.aucun-record")) {
                assertTrue(false, "messages.yml a « " + cle + " », que le code ne lit pas");
            }
        }
    }
}
