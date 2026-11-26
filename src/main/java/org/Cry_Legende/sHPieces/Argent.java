package org.Cry_Legende.sHPieces;

import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;

/** Verse de l'argent par Vault. Cette classe n'est chargée que si Vault est là : sans lui, rien ne la nomme. */
final class Argent {

    private Argent() {
    }

    static void deposer(Player joueur, double montant) {
        RegisteredServiceProvider<Economy> fournisseur = Bukkit.getServicesManager().getRegistration(Economy.class);
        if (fournisseur != null) {
            fournisseur.getProvider().depositPlayer(joueur, montant);
        }
    }
}
