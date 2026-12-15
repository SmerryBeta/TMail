package net.toiletmc.tmail.listener;

import net.toiletmc.tmail.TMailPlugin;
import net.toiletmc.tmail.gui.MenuHolder;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

public final class MenuListener implements Listener {
    private final TMailPlugin plugin;

    public MenuListener(TMailPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        Inventory top = event.getView().getTopInventory();
        if (!(top.getHolder() instanceof MenuHolder holder)) {
            return;
        }
        event.setCancelled(true);
        if ("draft".equals(holder.type) && !holder.draftReadonly) {
            int attachment = plugin.menusGui().attachmentIndex(event.getRawSlot());
            if (event.getClickedInventory() == top && attachment >= 0) {
                ItemStack cursor = event.getCursor();
                if (cursor != null && !cursor.getType().isAir()) {
                    ItemStack placed = cursor.clone();
                    plugin.menusGui().placeAttachment(player, holder, placed, event.getRawSlot());
                    player.setItemOnCursor(null);
                    cursor.setAmount(0);
                } else {
                    plugin.menusGui().takeAttachment(player, attachment);
                }
                return;
            }
            if (event.isShiftClick() && event.getClickedInventory() != null && event.getClickedInventory() != top) {
                ItemStack current = event.getCurrentItem();
                if (current != null && !current.getType().isAir()) {
                    plugin.drafts().load(player.getUniqueId()).thenAccept(draft -> plugin.sync(() -> {
                        int empty = -1;
                        for (int i = 0; i < plugin.settings().attachmentSlots() && i < draft.items.size(); i++) {
                            ItemStack stored = draft.items.get(i);
                            if (stored == null || stored.getType().isAir()) {
                                empty = i;
                                break;
                            }
                        }
                        if (empty < 0) {
                            return;
                        }
                        if (!plugin.permissions().has(player, "tmail.attach") && !plugin.permissions().has(player, "tmail.admin.attach")) {
                            plugin.messages().send(player, "no-permission");
                            return;
                        }
                        draft.items.set(empty, current.clone());
                        current.setAmount(0);
                        plugin.drafts().save(draft).thenRun(() -> plugin.sync(() -> plugin.menusGui().openDraft(player)));
                    }));
                }
                return;
            }
        }
        if (event.getClickedInventory() != top) {
            return;
        }
        boolean right = event.isRightClick();
        boolean shift = event.isShiftClick();
        boolean drop = event.getClick() == ClickType.DROP || event.getClick() == ClickType.CONTROL_DROP;
        int hotbar = event.getHotbarButton();
        plugin.menusGui().handleClick(player, holder, event.getRawSlot(), right, shift, drop, hotbar);
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof MenuHolder) {
            event.setCancelled(true);
        }
    }
}
