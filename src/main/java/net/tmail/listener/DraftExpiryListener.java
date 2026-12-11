package net.tmail.listener;

import net.tmail.TMailPlugin;
import net.tmail.service.MailService;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;

public final class DraftExpiryListener implements Listener {
    private final TMailPlugin plugin;

    public DraftExpiryListener(TMailPlugin plugin) {
        this.plugin = plugin;
    }

    public void checkOnline() {
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            boolean bypass = player.hasPermission("tmail.admin.bypass.outdate");
            plugin.drafts().open(player.getUniqueId(), false, bypass).thenAccept(opened -> plugin.sync(() -> {
                if (opened.expired()) {
                    MailService.give(player, opened.returned());
                    plugin.messages().send(player, "draft-expired");
                }
            }));
        }
    }
}
