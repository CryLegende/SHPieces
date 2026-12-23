package org.Cry_Legende.sHPieces;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Textes de messages.yml. Le fichier du jar sert de valeurs par défaut : une clé absente du fichier du serveur garde le
 * texte du jar, une valeur vide posée exprès reste muette.
 */
final class Textes {

    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.builder()
            .character('&').hexCharacter('#').hexColors().build();

    private final YamlConfiguration fichier;

    Textes(YamlConfiguration fichier) {
        this.fichier = fichier;
    }

    /** Envoie chat.« cle » ; un message vide n'est pas envoyé. */
    void envoyer(CommandSender a, String cle, String... remplacements) {
        String texte = texte("chat." + cle, remplacements);
        if (!texte.isEmpty()) {
            a.sendMessage(composant(texte));
        }
    }

    String texte(String cle, String... remplacements) {
        String texte = fichier.getString(cle);
        if (texte == null) {
            return "";
        }
        return remplacer(texte, remplacements);
    }

    /** Une liste de lignes (le lore de l'outil), chacune avec ses remplacements. */
    List<String> lignes(String cle, String... remplacements) {
        List<String> out = new ArrayList<>();
        for (String l : fichier.getStringList(cle)) {
            out.add(remplacer(l, remplacements));
        }
        return out;
    }

    private static String remplacer(String texte, String... remplacements) {
        for (int i = 0; i + 1 < remplacements.length; i += 2) {
            texte = texte.replace("{" + remplacements[i] + "}", remplacements[i + 1]);
        }
        return texte;
    }

    static Component composant(String texte) {
        return LEGACY.deserialize(texte);
    }

    /** Le nom ou une ligne d'un objet : le jeu les écrit en italique si on ne dit rien. */
    static Component objet(String texte) {
        return LEGACY.deserialize(texte).decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    /** Un montant sans décimales quand il est rond (50), avec deux sinon (12,5). */
    static String montant(double v) {
        if (v == Math.rint(v) && Math.abs(v) < 1e15) {
            return Long.toString((long) v);
        }
        return String.format(Locale.FRENCH, "%.2f", v);
    }

    /** Un montant avec une espace entre les milliers : 4 050 ou 1 212,50. */
    static String nombre(double v) {
        long entier = (long) Math.floor(Math.abs(v) + 0.005);
        String s = String.format(Locale.ROOT, "%,d", entier).replace(',', ' ');
        long centimes = Math.round((Math.abs(v) - entier) * 100);
        return (v < 0 ? "-" : "") + s + (centimes > 0 ? String.format(Locale.ROOT, ",%02d", centimes) : "");
    }

    /** Une coordonnée telle qu'on la lit : 12, 64,5 ou 64,94. */
    static String coordonnee(double v) {
        if (v == Math.rint(v)) {
            return Long.toString((long) v);
        }
        String s = String.format(Locale.FRENCH, "%.2f", v);
        return s.endsWith("0") ? s.substring(0, s.length() - 1) : s;
    }
}
