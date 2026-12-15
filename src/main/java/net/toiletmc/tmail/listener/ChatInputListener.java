package net.toiletmc.tmail.listener;

import net.toiletmc.tmail.TMailPlugin;
import net.toiletmc.tmail.gui.ChatInput;
import net.toiletmc.tmail.util.TimeFormat;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class ChatInputListener implements Listener {
    private final TMailPlugin plugin;

    public ChatInputListener(TMailPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        if (!plugin.chat().waiting(player.getUniqueId())) {
            return;
        }
        event.setCancelled(true);
        String message = event.getMessage();
        plugin.sync(() -> handle(player, message));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.chat().cancel(event.getPlayer().getUniqueId());
    }

    private void handle(Player player, String message) {
        ChatInput.Pending pending = plugin.chat().take(player.getUniqueId());
        if (pending == null) {
            return;
        }
        if (message == null || message.equalsIgnoreCase("cancel")) {
            plugin.messages().send(player, "input-cancelled");
            plugin.menusGui().openDraft(player);
            return;
        }
        switch (pending.kind()) {
            case TITLE -> plugin.drafts().load(player.getUniqueId()).thenAccept(draft -> plugin.sync(() -> {
                if (message.length() > plugin.settings().titleMaxLength()) {
                    plugin.messages().send(player, "title-too-long");
                    plugin.menusGui().openDraft(player);
                    return;
                }
                draft.title = message;
                plugin.drafts().save(draft).thenRun(() -> plugin.sync(() -> {
                    plugin.messages().send(player, "title-set");
                    plugin.menusGui().openDraft(player);
                }));
            }));
            case SIGNATURE -> plugin.drafts().load(player.getUniqueId()).thenAccept(draft -> plugin.sync(() -> {
                draft.signature = message;
                plugin.drafts().save(draft).thenRun(() -> plugin.sync(() -> {
                    plugin.messages().send(player, "signature-set");
                    plugin.menusGui().openAdvance(player);
                }));
            }));
            case RECEIVER -> plugin.search().resolve(message).thenAccept(record -> plugin.sync(() -> {
                if (record == null) {
                    plugin.messages().send(player, "never-joined", "%name%", message);
                    plugin.menusGui().openDraft(player);
                    return;
                }
                if (record.superseded()) {
                    plugin.messages().send(player, "superseded");
                    plugin.menusGui().openDraft(player);
                    return;
                }
                plugin.drafts().load(player.getUniqueId()).thenAccept(draft -> {
                    draft.receiverUuid = record.uuid;
                    draft.receiverName = record.name;
                    plugin.drafts().save(draft).thenRun(() -> plugin.sync(() -> {
                        plugin.messages().send(player, "receiver-set", "%name%", record.name);
                        plugin.menusGui().openDraft(player);
                    }));
                });
            }));
            case SCHEDULE -> {
                Long time = TimeFormat.parseDateTime(message);
                if (time == null) {
                    plugin.messages().send(player, "schedule-bad-time");
                    plugin.menusGui().openAdvance(player);
                    return;
                }
                plugin.drafts().load(player.getUniqueId()).thenAccept(draft -> {
                    draft.scheduleAt = time;
                    plugin.drafts().save(draft).thenRun(() -> plugin.sync(() -> {
                        plugin.menusGui().sendDraft(player);
                    }));
                });
            }
            case EXPIRE -> {
                try {
                    int days = Integer.parseInt(message.trim());
                    plugin.drafts().load(player.getUniqueId()).thenAccept(draft -> {
                        draft.expireDays = Math.max(0, days);
                        plugin.drafts().save(draft).thenRun(() -> plugin.sync(() -> plugin.menusGui().openAdvance(player)));
                    });
                } catch (NumberFormatException ex) {
                    plugin.messages().send(player, "schedule-bad-time");
                    plugin.menusGui().openAdvance(player);
                }
            }
            case SEARCH -> plugin.menusGui().openRecipients(player, 1);
            case BROADCAST_NAMES -> plugin.drafts().load(player.getUniqueId()).thenAccept(draft -> {
                draft.broadcastScope = message;
                plugin.drafts().save(draft).thenRun(() -> plugin.sync(() -> plugin.menusGui().openAdvance(player)));
            });
            case BROADCAST_SINCE -> {
                try {
                    int days = Integer.parseInt(message.trim());
                    plugin.drafts().load(player.getUniqueId()).thenAccept(draft -> {
                        draft.broadcastScope = "@recent:" + Math.max(1, days);
                        plugin.drafts().save(draft).thenRun(() -> plugin.sync(() -> plugin.menusGui().openAdvance(player)));
                    });
                } catch (NumberFormatException ex) {
                    plugin.messages().send(player, "schedule-bad-time");
                    plugin.menusGui().openAdvance(player);
                }
            }
            case BROADCAST_START -> {
                Long start = TimeFormat.parseDateTime(message);
                if (start == null) {
                    plugin.messages().send(player, "schedule-bad-time");
                    plugin.menusGui().openAdvance(player);
                    return;
                }
                plugin.chat().begin(player.getUniqueId(), ChatInput.Kind.BROADCAST_END, String.valueOf(start));
                plugin.messages().sendRaw(player, "&b请输入结束时间，格式 yyyy-MM-dd HH:mm:ss。输入 cancel 取消。");
            }
            case BROADCAST_END -> {
                Long end = TimeFormat.parseDateTime(message);
                if (end == null) {
                    plugin.messages().send(player, "schedule-bad-time");
                    plugin.menusGui().openAdvance(player);
                    return;
                }
                plugin.drafts().load(player.getUniqueId()).thenAccept(draft -> {
                    draft.broadcastScope = "@between:" + pending.extra() + ":" + end;
                    plugin.drafts().save(draft).thenRun(() -> plugin.sync(() -> plugin.menusGui().openAdvance(player)));
                });
            }
        }
    }
}
