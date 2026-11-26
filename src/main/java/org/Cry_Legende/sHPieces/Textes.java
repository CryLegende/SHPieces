package org.Cry_Legende.sHPieces;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;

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
        for (int i = 0; i + 1 < remplacements.length; i += 2) {
            texte = texte.replace("{" + remplacements[i] + "}", remplacements[i + 1]);
        }
        return texte;
    }

    static Component composant(String texte) {
        return LEGACY.deserialize(texte);
    }

    /** Un montant sans décimales quand il est rond (50), avec deux sinon (12,5). */
    static String montant(double v) {
        if (v == Math.rint(v) && Math.abs(v) < 1e15) {
            return Long.toString((long) v);
        }
        return String.format(Locale.FRENCH, "%.2f", v);
    }

    /** Une durée écrite avec les formats de messages.yml : 12,4 s, puis 1 min 05 s à partir d'une minute. */
    String duree(long ms) {
        if (ms < 60_000) {
            return texte("temps.secondes", "s", String.format(Locale.FRENCH, "%.1f", ms / 1000.0));
        }
        long s = Math.round(ms / 1000.0);
        return texte("temps.minutes", "m", Long.toString(s / 60), "s", String.format(Locale.FRENCH, "%02d", s % 60));
    }
}
