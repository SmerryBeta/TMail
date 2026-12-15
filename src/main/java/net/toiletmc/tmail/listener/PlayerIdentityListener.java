package net.toiletmc.tmail.listener;

import net.toiletmc.tmail.TMailPlugin;
import net.toiletmc.tmail.util.UuidKind;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class PlayerIdentityListener implements Listener {
    private final TMailPlugin plugin;

    public PlayerIdentityListener(TMailPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        var player = event.getPlayer();
        plugin.identity().join(player.getUniqueId(), player.getName()).thenRun(() -> {
            if (UuidKind.premium(player.getUniqueId())) {
                plugin.identity().markSeededSuperseded(player.getUniqueId(), player.getName());
            }
            plugin.sync(() -> {
                plugin.menusGui().deliverPending(player);
                plugin.notifyUnread(player);
            });
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.identity().quit(event.getPlayer().getUniqueId());
    }
}
