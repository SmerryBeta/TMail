package net.toiletmc.tmail.listener;

import net.toiletmc.tmail.TMailPlugin;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

public final class MailNotifyListener implements Listener {
    private final TMailPlugin plugin;

    public MailNotifyListener(TMailPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> plugin.notifyUnread(player), 40L);
    }
}
