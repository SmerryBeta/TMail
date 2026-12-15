package net.toiletmc.tmail.config;

import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public final class PluginSettings {
    private final JavaPlugin plugin;
    private FileConfiguration config;

    public PluginSettings(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public void reload() {
        plugin.saveDefaultConfig();
        plugin.reloadConfig();
        config = plugin.getConfig();
    }

    public boolean allowSelfSend() {
        return config.getBoolean("allow-self-send", false);
    }

    public int sendCooldownSeconds() {
        return Math.max(0, config.getInt("send-cooldown-seconds", 3));
    }

    public int titleMaxLength() {
        return Math.max(1, config.getInt("title-max-length", 32));
    }

    public int bodyMaxLength() {
        return Math.max(1, config.getInt("body-max-length", 1024));
    }

    public int bodyMaxPages() {
        return Math.max(1, config.getInt("body-max-pages", 10));
    }

    public int attachmentSlots() {
        return Math.max(1, Math.min(7, config.getInt("attachment-slots", 7)));
    }

    public int pageSize() {
        return Math.max(1, config.getInt("page-size", 28));
    }

    public int mailboxCapacityItems() {
        return Math.max(1, config.getInt("mailbox-capacity-items", 200));
    }

    public int mailboxCapacityPlus() {
        return Math.max(mailboxCapacityItems(), config.getInt("mailbox-capacity-plus", 500));
    }

    public String defaultTitle() {
        return config.getString("default-title", "未命名邮件");
    }

    public String serverSignature() {
        return config.getString("server-signature", "服务器");
    }

    public List<String> signaturePresets() {
        return config.getStringList("signature-presets");
    }

    public List<String> broadcastBlacklist() {
        return config.getStringList("broadcast-blacklist");
    }

    public boolean testSeed() {
        return config.getBoolean("test-seed", false);
    }

    public Material iconMaterial(String name) {
        return Material.BOOK;
    }

    public String defaultIcon() {
        return "BOOK";
    }

    public FileConfiguration raw() {
        return config;
    }

    public File dataFile(String name) {
        return new File(plugin.getDataFolder(), name);
    }

    public YamlConfiguration loadYaml(String name, String resource) {
        File file = dataFile(name);
        if (!file.exists()) {
            plugin.saveResource(resource, false);
        }
        return YamlConfiguration.loadConfiguration(file);
    }

    public boolean blacklistedName(String playerName) {
        if (playerName == null) {
            return false;
        }
        for (String blocked : broadcastBlacklist()) {
            if (blocked != null && blocked.equalsIgnoreCase(playerName)) {
                return true;
            }
        }
        return false;
    }

    public List<String> emptyIfNull(List<String> values) {
        return values == null ? new ArrayList<>() : values;
    }
}
