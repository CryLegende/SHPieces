package org.Cry_Legende.sHPieces;

import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.List;

/**
 * L'outil de l'éditeur : un objet marqué dans ses données, reconnu à cette marque seule (son objet et son nom se règlent).
 * Il n'existe que le temps du mode édition, dans l'inventaire de l'éditeur.
 */
final class Outil {

    private final NamespacedKey cle;

    Outil(Plugin plugin) {
        this.cle = new NamespacedKey(plugin, "outil");
    }

    ItemStack fabriquer(Reglages.Outil r, Textes textes) {
        ItemStack outil = new ItemStack(r.objet());
        outil.editMeta(meta -> {
            meta.displayName(Textes.objet(textes.texte("editeur.outil.nom")));
            List<Component> lore = new ArrayList<>();
            for (String ligne : textes.lignes("editeur.outil.lore")) {
                lore.add(Textes.objet(ligne));
            }
            meta.lore(lore);
            if (!r.modele().isEmpty()) {
                meta.setItemModel(NamespacedKey.fromString(r.modele()));
            }
            if (r.brille()) {
                meta.setEnchantmentGlintOverride(true);
            }
            meta.setMaxStackSize(1);
            meta.getPersistentDataContainer().set(cle, PersistentDataType.BYTE, (byte) 1);
        });
        return outil;
    }

    boolean est(ItemStack objet) {
        return objet != null && !objet.isEmpty() && objet.getPersistentDataContainer().has(cle);
    }

    /** Tient-il l'outil dans sa main principale ? */
    boolean enMain(Player p) {
        return est(p.getInventory().getItemInMainHand());
    }

    /**
     * Donne l'outil : dans une case libre de la barre, qu'il prend en main, sinon ailleurs dans l'inventaire. Faux si
     * l'inventaire est plein.
     */
    boolean donner(Player p, ItemStack outil) {
        PlayerInventory inv = p.getInventory();
        for (int i = 0; i < 9; i++) {
            ItemStack c = inv.getItem(i);
            if (c == null || c.isEmpty()) {
                inv.setItem(i, outil);
                inv.setHeldItemSlot(i);
                return true;
            }
        }
        int libre = inv.firstEmpty();
        if (libre < 0) {
            return false;
        }
        inv.setItem(libre, outil);
        return true;
    }

    /** Retire tous les outils de son inventaire, de son curseur et de sa grille d'artisanat. Vrai s'il y en avait. */
    boolean retirer(Player p) {
        boolean trouve = false;
        PlayerInventory inv = p.getInventory();
        ItemStack[] contenu = inv.getContents();
        for (int i = 0; i < contenu.length; i++) {
            if (est(contenu[i])) {
                inv.setItem(i, null);
                trouve = true;
            }
        }
        if (est(p.getItemOnCursor())) {
            p.setItemOnCursor(null);
            trouve = true;
        }
        Inventory haut = p.getOpenInventory().getTopInventory();
        if (haut.getType() == InventoryType.CRAFTING) {
            for (int i = 0; i < haut.getSize(); i++) {
                if (est(haut.getItem(i))) {
                    haut.setItem(i, null);
                    trouve = true;
                }
            }
        }
        return trouve;
    }
}
