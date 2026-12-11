package net.tmail.listener;

import net.tmail.TMailPlugin;
import net.tmail.gui.MenuHolder;
import net.tmail.util.Text;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.view.AnvilView;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class MenuListener implements Listener {
    private final TMailPlugin plugin;
    private final Map<UUID, String> searchQueries = new ConcurrentHashMap<>();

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
        if ("search".equals(holder.type)) {
            if (event.getRawSlot() == 2) {
                String text = "";
                if (player.getOpenInventory() instanceof AnvilView anvil && anvil.getRenameText() != null) {
                    text = anvil.getRenameText();
                } else if (event.getView() instanceof AnvilView anvil && anvil.getRenameText() != null) {
                    text = anvil.getRenameText();
                }
                if (text.isBlank()) {
                    text = searchQueries.getOrDefault(player.getUniqueId(), "");
                }
                if (text.isBlank()) {
                    text = renameText(player);
                }
                if (text.isBlank()) {
                    ItemStack result = top.getItem(2);
                    if (result != null && result.hasItemMeta() && result.getItemMeta().hasDisplayName()) {
                        String named = Text.plain(result.getItemMeta().displayName());
                        if (!named.isBlank() && !"搜索".equals(named) && !"输入名称".equals(named)) {
                            text = named;
                        }
                    }
                }
                String query = text;
                plugin.getServer().getScheduler().runTask(plugin, () -> {
                    player.closeInventory();
                    plugin.menusGui().applySearch(player, query);
                });
            }
            return;
        }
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
                        if (plugin.mail().blocked(current)) {
                            plugin.messages().send(player, "blacklist-item");
                            plugin.sounds().play(player, "error");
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

    private String renameText(Player player) {
        try {
            Object handle = player.getClass().getMethod("getHandle").invoke(player);
            Object menu = null;
            Class<?> type = handle.getClass();
            while (type != null && menu == null) {
                try {
                    var field = type.getField("containerMenu");
                    menu = field.get(handle);
                } catch (NoSuchFieldException ignored) {
                    try {
                        var field = type.getDeclaredField("containerMenu");
                        field.setAccessible(true);
                        menu = field.get(handle);
                    } catch (NoSuchFieldException ignoredAgain) {
                        type = type.getSuperclass();
                    }
                }
            }
            if (menu == null) {
                plugin.getLogger().info("Search rename menu missing");
                return "";
            }
            Object target = menu;
            try {
                var delegate = menu.getClass().getDeclaredField("delegate");
                delegate.setAccessible(true);
                Object inner = delegate.get(menu);
                if (inner != null) {
                    target = inner;
                }
            } catch (NoSuchFieldException ignored) {
            }
            Object value = null;
            Class<?> menuType = target.getClass();
            while (menuType != null && value == null) {
                try {
                    var field = menuType.getDeclaredField("itemName");
                    field.setAccessible(true);
                    value = field.get(target);
                    break;
                } catch (NoSuchFieldException ignored) {
                    menuType = menuType.getSuperclass();
                }
            }
            return value == null ? "" : value.toString();
        } catch (Exception ignored) {
            return "";
        }
    }

    @EventHandler
    public void onOpen(org.bukkit.event.inventory.InventoryOpenEvent event) {
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }
        if (!(event.getInventory().getHolder() instanceof MenuHolder holder) || !"search".equals(holder.type)) {
            return;
        }
        searchQueries.put(player.getUniqueId(), "");
        watchRenamePackets(player);
    }

    private void watchRenamePackets(Player player) {
        try {
            Object handle = player.getClass().getMethod("getHandle").invoke(player);
            Object listener = fieldValue(handle, "connection");
            if (listener == null) {
                return;
            }
            Object connection = fieldValue(listener, "connection");
            if (connection == null) {
                connection = listener;
            }
            Object channel = fieldValue(connection, "channel");
            if (channel == null) {
                return;
            }
            Object pipeline = channel.getClass().getMethod("pipeline").invoke(channel);
            String handlerName = "tmail_search";
            Object existing = pipeline.getClass().getMethod("get", String.class).invoke(pipeline, handlerName);
            if (existing != null) {
                return;
            }
            UUID id = player.getUniqueId();
            ClassLoader loader = channel.getClass().getClassLoader();
            Class<?> inbound = Class.forName("io.netty.channel.ChannelInboundHandler", true, loader);
            Class<?> handlerType = Class.forName("io.netty.channel.ChannelHandler", true, loader);
            Object handler = java.lang.reflect.Proxy.newProxyInstance(loader, new Class<?>[]{inbound, handlerType},
                    (proxy, method, args) -> forward(proxy, method, args, id));
            Object loop = channel.getClass().getMethod("eventLoop").invoke(channel);
            loop.getClass().getMethod("execute", Runnable.class).invoke(loop, (Runnable) () -> {
                try {
                    Object present = pipeline.getClass().getMethod("get", String.class).invoke(pipeline, handlerName);
                    if (present == null) {
                        pipeline.getClass().getMethod("addBefore", String.class, String.class, handlerType)
                                .invoke(pipeline, "packet_handler", handlerName, handler);
                    }
                } catch (Exception ex) {
                    plugin.getLogger().warning("Search rename watch failed: " + ex.getMessage());
                }
            });
        } catch (Exception ex) {
            plugin.getLogger().warning("Search rename watch failed: " + ex.getMessage());
        }
    }

    private Object forward(Object proxy, java.lang.reflect.Method method, Object[] args, UUID id) throws Exception {
        String name = method.getName();
        if (args == null) {
            if ("toString".equals(name)) {
                return "tmail-search";
            }
            if ("hashCode".equals(name)) {
                return System.identityHashCode(proxy);
            }
            return null;
        }
        if ("equals".equals(name)) {
            return proxy == args[0];
        }
        Class<?> context = Class.forName("io.netty.channel.ChannelHandlerContext", true, args[0].getClass().getClassLoader());
        if ("channelRead".equals(name) && args.length == 2) {
            Object packet = args[1];
            if (packet != null && packet.getClass().getName().endsWith("ServerboundRenameItemPacket")) {
                Object value = packet.getClass().getMethod("getName").invoke(packet);
                searchQueries.put(id, value == null ? "" : value.toString());
            }
            context.getMethod("fireChannelRead", Object.class).invoke(args[0], packet);
            return null;
        }
        switch (name) {
            case "channelRegistered" -> context.getMethod("fireChannelRegistered").invoke(args[0]);
            case "channelUnregistered" -> context.getMethod("fireChannelUnregistered").invoke(args[0]);
            case "channelActive" -> context.getMethod("fireChannelActive").invoke(args[0]);
            case "channelInactive" -> context.getMethod("fireChannelInactive").invoke(args[0]);
            case "channelReadComplete" -> context.getMethod("fireChannelReadComplete").invoke(args[0]);
            case "channelWritabilityChanged" -> context.getMethod("fireChannelWritabilityChanged").invoke(args[0]);
            case "userEventTriggered" -> context.getMethod("fireUserEventTriggered", Object.class).invoke(args[0], args[1]);
            case "exceptionCaught" -> context.getMethod("fireExceptionCaught", Throwable.class).invoke(args[0], args[1]);
            default -> {
            }
        }
        return null;
    }

    private Object fieldValue(Object owner, String name) throws Exception {
        Class<?> type = owner.getClass();
        while (type != null) {
            try {
                var field = type.getDeclaredField(name);
                field.setAccessible(true);
                return field.get(owner);
            } catch (NoSuchFieldException ignored) {
                type = type.getSuperclass();
            }
        }
        return null;
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof MenuHolder) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onAnvil(PrepareAnvilEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof MenuHolder holder && "search".equals(holder.type)) {
            String text = "";
            if (event.getView() instanceof AnvilView anvil && anvil.getRenameText() != null) {
                text = anvil.getRenameText();
            }
            if (text.isBlank() && event.getView().getPlayer() instanceof Player player
                    && player.getOpenInventory() instanceof AnvilView open && open.getRenameText() != null) {
                text = open.getRenameText();
            }
            ItemStack current = event.getResult();
            if (text.isBlank() && current != null && current.hasItemMeta() && current.getItemMeta().hasDisplayName()) {
                text = Text.plain(current.getItemMeta().displayName());
            }
            if (event.getView().getPlayer() != null && text != null && !text.isBlank()) {
                searchQueries.put(event.getView().getPlayer().getUniqueId(), text);
            }
            event.setResult(plugin.menusGui().items().named(org.bukkit.Material.PAPER, "&e搜索", "&7点击结果开始搜索"));
        }
    }
}
