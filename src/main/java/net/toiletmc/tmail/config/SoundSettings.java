package net.toiletmc.tmail.config;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

public final class SoundSettings {
    private final PluginSettings settings;

    public SoundSettings(PluginSettings settings) {
        this.settings = settings;
    }

    public void play(Player player, String key) {
        if (player == null) {
            return;
        }
        FileConfiguration config = settings.raw();
        String path = "sounds." + key;
        if (!config.getBoolean(path + ".enabled", true)) {
            return;
        }
        String sound = config.getString(path + ".sound", "UI_BUTTON_CLICK");
        float volume = (float) config.getDouble(path + ".volume", 0.7);
        float pitch = (float) config.getDouble(path + ".pitch", 1.0);
        try {
            player.playSound(player.getLocation(), sound, volume, pitch);
        } catch (Exception ignored) {
            player.playSound(player.getLocation(), org.bukkit.Sound.UI_BUTTON_CLICK, volume, pitch);
        }
    }
}
