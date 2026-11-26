package org.Cry_Legende.sHPieces;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;

import java.util.Locale;

/**
 * Les placeholders de SHPieces : %shpieces_total%, %shpieces_serie%, %shpieces_record_&lt;parcours&gt;% et
 * %shpieces_parcours_&lt;parcours&gt;%. Lus depuis n'importe quel fil : tout ce qu'ils lisent est volatil ou concurrent.
 */
final class Expansion extends PlaceholderExpansion {

    private final SHPieces plugin;

    Expansion(SHPieces plugin) {
        this.plugin = plugin;
    }

    @Override
    public String getIdentifier() {
        return "shpieces";
    }

    @Override
    public String getAuthor() {
        return "Cry_Legende";
    }

    @Override
    public String getVersion() {
        return plugin.getPluginMeta().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public String onRequest(OfflinePlayer joueur, String params) {
        Moteur moteur = plugin.moteur();
        if (joueur == null || moteur == null) {
            return null;
        }
        Etat etat = moteur.etat(joueur.getUniqueId());
        String p = params.toLowerCase(Locale.ROOT);
        if (p.equals("total")) {
            return etat == null ? "0" : Integer.toString(etat.total);
        }
        if (p.equals("serie")) {
            long delai = Math.round(plugin.reglages().suite().delai() * 1000);
            return etat == null ? "0" : Integer.toString(etat.serie(System.nanoTime() / 1_000_000L, delai));
        }
        if (p.startsWith("record_")) {
            String parcours = p.substring("record_".length());
            if (moteur.carte().parcours.get(parcours) == null) {
                return null;
            }
            Long ms = etat == null ? null : etat.records.get(parcours);
            return ms == null ? plugin.textes().texte("placeholders.aucun-record") : plugin.textes().duree(ms);
        }
        if (p.startsWith("parcours_")) {
            String parcours = p.substring("parcours_".length());
            Carte.Info info = moteur.carte().parcours.get(parcours);
            if (info == null) {
                return null;
            }
            return (etat == null ? 0 : etat.compte(parcours)) + "/" + info.pieces();
        }
        return null;
    }
}
