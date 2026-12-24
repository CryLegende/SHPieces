package org.Cry_Legende.sHPieces;

import org.bukkit.Location;
import org.bukkit.Tag;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

import java.util.UUID;

/**
 * Ce que l'outil de l'éditeur ne fait pas : se jeter, se ranger dans un conteneur ou un cadre, casser ou poser un bloc,
 * survivre au mode édition. Et ses deux gestes, clic droit et clic gauche, déposés pour le fil principal avec l'œil et le
 * regard du joueur au moment du clic.
 * <p>
 * Chaque contrôle ne lit que l'objet en cause : il se fait sur le fil de l'événement, sans rien toucher du moteur.
 */
final class Gardien implements Listener {

    private final Outil outil;
    private final Moteur moteur;
    private final Atelier atelier;

    Gardien(Outil outil, Moteur moteur, Atelier atelier) {
        this.outil = outil;
        this.moteur = moteur;
        this.atelier = atelier;
    }

    // ------------------------------------------------------------------ les deux gestes

    /** Les zones protégées annulent l'événement avant nous : on le prend même annulé, et c'est nous qui avons le dernier mot. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInteract(PlayerInteractEvent e) {
        Action a = e.getAction();
        Player p = e.getPlayer();
        if (a == Action.PHYSICAL || !outil.enMain(p)) {
            return;
        }
        // rien ne s'ouvre, ne se casse ni ne se pose, même de l'autre main
        e.setCancelled(true);
        if (e.getHand() != EquipmentSlot.HAND) {
            return;
        }
        boolean droit = a == Action.RIGHT_CLICK_AIR || a == Action.RIGHT_CLICK_BLOCK;
        Location oeil = p.getEyeLocation();
        Vector d = oeil.getDirection();
        UUID monde = oeil.getWorld().getUID();
        double ex = oeil.getX(), ey = oeil.getY(), ez = oeil.getZ(), dx = d.getX(), dy = d.getY(), dz = d.getZ();
        long quand = System.nanoTime();
        moteur.plusTard(() -> atelier.clic(p, droit, monde, ex, ey, ez, dx, dy, dz, quand));
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onBreak(BlockBreakEvent e) {
        if (outil.enMain(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlace(BlockPlaceEvent e) {
        if (outil.est(e.getItemInHand()) || outil.enMain(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    // ------------------------------------------------------------------ ni jeté, ni rangé

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onEntite(PlayerInteractEntityEvent e) {
        Player p = e.getPlayer();
        if (outil.enMain(p) || outil.est(p.getInventory().getItem(e.getHand()))) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onSupport(PlayerArmorStandManipulateEvent e) {
        if (outil.est(e.getPlayerItem())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onJeter(PlayerDropItemEvent e) {
        if (outil.est(e.getItemDrop().getItemStack())) {
            e.setCancelled(true);
        }
    }

    /**
     * Un outil qui arriverait au sol par un chemin qu'on n'a pas vu ne naît pas : il disparaît. Des milliers d'objets tombent
     * chaque minute sur les îles : sans éditeur il n'existe aucun outil, et rien n'est lu.
     */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onObjet(ItemSpawnEvent e) {
        if (atelier.editeurs() > 0 && outil.est(e.getEntity().getItemStack())) {
            e.setCancelled(true);
        }
    }

    /**
     * Conteneur ouvert : aucun clic ne touche l'outil. Dans son propre inventaire, il change de case librement, sauf vers la
     * grille d'artisanat ou dans un sac.
     */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onClic(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) {
            return;
        }
        ItemStack touche = null;
        if (e.getClick() == ClickType.NUMBER_KEY && e.getHotbarButton() >= 0) {
            touche = p.getInventory().getItem(e.getHotbarButton());
        } else if (e.getClick() == ClickType.SWAP_OFFHAND) {
            touche = p.getInventory().getItemInOffHand();
        }
        ItemStack courant = e.getCurrentItem(), curseur = e.getCursor();
        if (!outil.est(courant) && !outil.est(curseur) && !outil.est(touche)) {
            return;
        }
        InventoryView vue = e.getView();
        boolean conteneur = vue.getTopInventory().getType() != InventoryType.CRAFTING;
        InventoryType.SlotType type = e.getSlotType();
        if (conteneur || type == InventoryType.SlotType.CRAFTING || type == InventoryType.SlotType.RESULT
                || type == InventoryType.SlotType.OUTSIDE || sac(courant) || sac(curseur)
                || e.getClick() == ClickType.DROP || e.getClick() == ClickType.CONTROL_DROP
                || e.getClick() == ClickType.CREATIVE && e.getSlot() < 0) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onGlisser(InventoryDragEvent e) {
        if (!outil.est(e.getOldCursor())) {
            return;
        }
        InventoryView vue = e.getView();
        int haut = vue.getTopInventory().getSize();
        boolean conteneur = vue.getTopInventory().getType() != InventoryType.CRAFTING;
        for (int brut : e.getRawSlots()) {
            // dans la vue de son propre inventaire, les cases 0 à 4 sont la grille d'artisanat et son résultat
            if (brut < haut && (conteneur || brut <= 4)) {
                e.setCancelled(true);
                return;
            }
        }
    }

    private static boolean sac(ItemStack i) {
        return i != null && Tag.ITEMS_BUNDLES.isTagged(i.getType());
    }

    // ------------------------------------------------------------------ fin du mode édition

    /** Avant que d'autres plugins ne gardent son inventaire : l'outil n'est déjà plus là. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onDepart(PlayerQuitEvent e) {
        outil.retirer(e.getPlayer());
    }

    /** Un outil resté d'avant (arrêt brutal du serveur) disparaît à l'arrivée. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onArrivee(PlayerJoinEvent e) {
        outil.retirer(e.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onMonde(PlayerChangedWorldEvent e) {
        Player p = e.getPlayer();
        outil.retirer(p);
        moteur.plusTard(() -> atelier.arreter(p, "editeur-fin"));
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onMort(PlayerDeathEvent e) {
        Player p = e.getPlayer();
        e.getDrops().removeIf(outil::est);
        e.getItemsToKeep().removeIf(outil::est);
        outil.retirer(p);
        moteur.plusTard(() -> atelier.arreter(p, "editeur-fin"));
    }
}
