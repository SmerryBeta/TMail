package net.tmail.listener;

import net.tmail.TMailPlugin;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerEditBookEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

public final class BookEditListener implements Listener {
    private final TMailPlugin plugin;

    public BookEditListener(TMailPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onEdit(PlayerEditBookEvent event) {
        Player player = event.getPlayer();
        if (!plugin.books().editing(player) && !plugin.books().isEditorBook(player.getInventory().getItemInMainHand())) {
            return;
        }
        event.setCancelled(true);
        List<String> pages = new ArrayList<>();
        if (event.getNewBookMeta() != null && event.getNewBookMeta().getPages() != null) {
            pages.addAll(event.getNewBookMeta().getPages());
        }
        plugin.books().savePages(player, pages);
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent event) {
        if (plugin.books().isEditorBook(event.getItemDrop().getItemStack()) || plugin.books().editing(event.getPlayer())) {
            event.setCancelled(true);
            plugin.books().restore(event.getPlayer());
        }
    }

    @EventHandler
    public void onSwap(PlayerSwapHandItemsEvent event) {
        if (plugin.books().editing(event.getPlayer()) || plugin.books().isEditorBook(event.getMainHandItem())
                || plugin.books().isEditorBook(event.getOffHandItem())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (plugin.books().isEditorBook(event.getCurrentItem()) || plugin.books().isEditorBook(event.getCursor())) {
            event.setCancelled(true);
        }
        if (plugin.books().editing(player) && plugin.books().isEditorBook(player.getInventory().getItemInMainHand())) {
            // Keep the temporary book in hand while the editor is open.
            if (event.getClickedInventory() != null && event.getSlot() == player.getInventory().getHeldItemSlot()) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        plugin.books().restoreIfAbandoned(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInventoryOpen(InventoryOpenEvent event) {
        if (event.getPlayer() instanceof Player player) {
            plugin.books().restoreIfAbandoned(player);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onHeld(PlayerItemHeldEvent event) {
        if (plugin.books().editing(event.getPlayer()) && plugin.books().isEditorBook(event.getPlayer().getInventory().getItemInMainHand())) {
            event.setCancelled(true);
            return;
        }
        plugin.books().restoreIfAbandoned(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        if (plugin.books().editing(player) && plugin.books().isEditorBook(player.getInventory().getItemInMainHand())) {
            return;
        }
        plugin.books().restoreIfAbandoned(player);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        plugin.sync(() -> plugin.books().restoreIfAbandoned(player));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.books().restore(event.getPlayer());
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        event.getDrops().removeIf(plugin.books()::isEditorBook);
        plugin.books().restore(event.getEntity());
    }
}
