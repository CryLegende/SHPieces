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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
        assertTrue(n > 30);
    }

    /** La couleur du préfixe est celle du type du message : &a succès, &e information, &6 avertissement, &c erreur. */
    @Test
    void couleurDuTypeDansLePrefixe() {
        YamlConfiguration m = jar();
        for (String cle : List.of("editeur-actif", "annule-pose", "annule-retrait", "retrait-ok", "reload-ok", "reset-ok", "tp-piece",
                "theme-actif", "theme-aucun", "etoile")) {
            assertTrue(m.getString("chat." + cle).startsWith("&7&l« &a&lSH"), cle);
        }
        for (String cle : List.of("usage", "usage-tp-piece", "etat", "info-cout", "info-pas", "liste-entete", "liste-proches", "editeur-coupe",
                "editeur-fin", "annule-vide", "theme-etat", "theme-liste", "theme-vide", "theme-autre", "usage-star", "etoile-place", "etoile-aucune")) {
            assertTrue(m.getString("chat." + cle).startsWith("&7&l« &e&lSH"), cle);
        }
        for (String cle : List.of("annule-disparue", "annule-occupe", "info-erreurs")) {
            assertTrue(m.getString("chat." + cle).startsWith("&7&l« &6&lSH"), cle);
        }
        for (String cle : List.of("joueur-seulement", "editeur-plein", "pose-rien", "pose-sol", "pose-place", "pose-proche", "retrait-rien",
                "numero-inconnu", "tp-monde", "reload-erreur", "joueur-inconnu", "info-arrete", "ecriture-pieces", "permission", "theme-inconnu")) {
            assertTrue(m.getString("chat." + cle).startsWith("&7&l« &c&lSH"), cle);
        }
    }

    /** Les textes du gain suivent la charte des gains de monnaie du serveur. */
    @Test
    void gainsALaCharte() {
        YamlConfiguration m = jar();
        assertEquals("&a+{argent} SHCoins", m.getString("flottant.texte"));
        assertEquals("&a+{argent} SHCoins &2×{serie}", m.getString("flottant.texte-serie"));
        assertEquals("&a+{argent} SHCoins &7(/money)", m.getString("barre.texte"));
        // la ligne du palier : un texte posé dans le monde, couleur et nom, sans commande
        assertEquals("&b+1 exp de network%shnetworklevel_bonus_texte%", m.getString("flottant.palier"));
    }

    /** Les textes d'une pièce émeraude : en vert, marqués d'une étoile, avec les remplacements de ceux de l'or ; rien dans le chat. */
    @Test
    void gainsEmeraude() {
        YamlConfiguration m = jar();
        assertEquals("&a+{argent} SHCoins &#3FDF7C✦", m.getString("flottant.texte-emeraude"));
        assertEquals("&a+{argent} SHCoins &#3FDF7C✦ &2×{serie}", m.getString("flottant.texte-serie-emeraude"));
        assertEquals("&a+{argent} SHCoins &#3FDF7C✦ &7(/money)", m.getString("barre.texte-emeraude"));
        assertTrue(m.isString("chat.piece-emeraude"));
        assertEquals("", m.getString("chat.piece-emeraude"));
        for (String cle : List.of("flottant.texte", "flottant.texte-serie", "barre.texte", "chat.piece")) {
            assertEquals(remplacements(m.getString(cle)), remplacements(m.getString(cle + "-emeraude")), cle);
        }
    }

    @Test
    void jamaisUnLibelleDeuxPointsValeur() {
        YamlConfiguration m = jar();
        for (String cle : m.getKeys(true)) {
            if (m.isString(cle)) {
                assertFalse(LIBELLE.matcher(m.getString(cle)).find(), cle + " : " + m.getString(cle));
            }
        }
        for (String ligne : m.getStringList("editeur.outil.lore")) {
            assertFalse(LIBELLE.matcher(ligne).find(), ligne);
        }
    }

    /** Plus rien des parcours : ni message, ni placeholder de record. */
    @Test
    void plusAucunParcours() {
        YamlConfiguration m = jar();
        for (String cle : m.getKeys(true)) {
            assertFalse(cle.contains("parcours") || cle.contains("record") || cle.startsWith("temps") || cle.startsWith("placeholders"), cle);
            if (m.isString(cle)) {
                assertFalse(m.getString(cle).toLowerCase().contains("parcours"), cle);
            }
        }
    }

    @Test
    void chaqueCleLueParLeCodeExiste() throws IOException {
        YamlConfiguration m = jar();
        // la clé est le deuxième argument, écrite telle quelle
        Pattern envoyer = Pattern.compile("envoyer\\(\\s*[^,\"\\n]+,\\s*\"([a-z0-9-]+)\"");
        Pattern texte = Pattern.compile("(?:texte|lignes)\\(\"([a-z0-9.-]+)\"");
        // les clés passées d'une méthode à l'autre : un refus, un usage, une fin de mode, un thème, un texte de barre, un total
        Pattern indirect = Pattern.compile("\"((?:pose|retrait|editeur|usage|theme)-[a-z-]+|(?:editeur\\.barre|serie\\.total|ruee\\.[a-z]+)(?:-[a-z]+)?)\"");
        Set<String> lues = new HashSet<>();
        try (Stream<Path> fichiers = Files.walk(Path.of("src/main/java"))) {
            // Reglages lit config.yml avec la même méthode : seul le reste lit messages.yml
            for (Path f : fichiers.filter(p -> p.toString().endsWith(".java") && !p.endsWith("Reglages.java")).toList()) {
                String source = Files.readString(f, StandardCharsets.UTF_8);
                for (Matcher x = envoyer.matcher(source); x.find(); ) {
                    lues.add("chat." + x.group(1));
                }
                for (Matcher x = texte.matcher(source); x.find(); ) {
                    // une clé qui finit par un point est suivie d'un nom de thème
                    if (!x.group(1).endsWith(".")) {
                        lues.add(x.group(1));
                    }
                }
                for (Matcher x = indirect.matcher(source); x.find(); ) {
                    lues.add(x.group(1).contains(".") ? x.group(1) : "chat." + x.group(1));
                }
            }
        }
        assertTrue(lues.size() > 35, lues.toString());
        for (String cle : lues) {
            assertTrue(m.contains(cle), "le code lit « " + cle + " », absent de messages.yml");
        }
        // et l'inverse : rien d'inutile dans messages.yml
        for (String cle : m.getKeys(true)) {
            if ((m.isString(cle) || m.isList(cle)) && !lues.contains(cle) && !cle.startsWith("flottant.monnaie.")) {
                assertTrue(false, "messages.yml a « " + cle + " », que le code ne lit pas");
            }
        }
    }

    private static final Pattern REMPLACEMENT = Pattern.compile("\\{([a-z-]+)}");

    private static Set<String> remplacements(String texte) {
        Set<String> out = new HashSet<>();
        for (Matcher x = REMPLACEMENT.matcher(texte); x.find(); ) {
            out.add(x.group(1));
        }
        return out;
    }

    /**
     * Le messages.yml d'Opale, celui de la 1.2, reste en place quand le jar change : chaque texte qu'il donne encore à la 2.0
     * ne demande que des remplacements que la 2.0 fait. Les messages dont le sens a changé ont une clé neuve, que le fichier
     * d'Opale ne connaît pas : ils viennent du jar.
     */
    @Test
    void leFichierDOpaleDeLaVersionUnResteJuste() {
        YamlConfiguration jar = jar();
        YamlConfiguration opale = YamlConfiguration.loadConfiguration(new InputStreamReader(
                MessagesTest.class.getResourceAsStream("/messages-1.2-opale.yml"), StandardCharsets.UTF_8));
        opale.setDefaults(jar);
        int gardes = 0;
        for (String cle : jar.getKeys(true)) {
            if (!jar.isString(cle) || !opale.isSet(cle)) {
                continue;
            }
            gardes++;
            Set<String> faits = remplacements(jar.getString(cle));
            for (String r : remplacements(opale.getString(cle))) {
                assertTrue(faits.contains(r), cle + " : le texte d'Opale demande {" + r + "}, que la 2.0 ne remplace pas");
            }
        }
        assertTrue(gardes > 10, String.valueOf(gardes));
        // les gains d'Opale sont ceux de la charte, la 2.0 les garde
        assertEquals("&a+{argent} SHCoins &2×{serie}", opale.getString("flottant.texte-serie"));
        // et l'état, l'usage du tp, la téléportation et le retrait par numéro viennent du jar
        for (String cle : List.of("chat.etat", "chat.usage-tp-piece", "chat.tp-piece", "chat.retrait-ok", "chat.numero-inconnu",
                "chat.ecriture-pieces", "editeur.numero", "editeur.barre")) {
            assertFalse(opale.isSet(cle), cle);
            assertEquals(jar.getString(cle), opale.getString(cle), cle);
        }
    }
}
