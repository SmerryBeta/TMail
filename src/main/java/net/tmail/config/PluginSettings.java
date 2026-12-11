package net.tmail.config;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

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

    public int mailboxCapacity() {
        return Math.max(1, config.getInt("mailbox-capacity", 200));
    }

    public int draftHours() {
        return Math.max(1, config.getInt("draft-hours", 24));
    }

    public int attachmentExpireDays() {
        return Math.max(0, config.getInt("attachment-expire-days", 7));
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

    public List<String> blacklistMaterials() {
        return config.getStringList("attachment-blacklist.materials");
    }

    public List<String> blacklistNames() {
        return config.getStringList("attachment-blacklist.display-name");
    }

    public List<String> blacklistLore() {
        return config.getStringList("attachment-blacklist.lore");
    }

    public String defaultIcon() {
        return config.getString("icons.default", "BOOK");
    }

    public Map<String, Material> icons() {
        Map<String, Material> icons = new LinkedHashMap<>();
        ConfigurationSection section = config.getConfigurationSection("icons");
        if (section == null) {
            icons.put("default", Material.BOOK);
            return icons;
        }
        for (String key : section.getKeys(false)) {
            Material material = Material.matchMaterial(section.getString(key, "BOOK"));
            if (material != null && material.isItem()) {
                icons.put(key, material);
            }
        }
        if (icons.isEmpty()) {
            icons.put("default", Material.BOOK);
        }
        return icons;
    }

    public Material iconMaterial(String name) {
        if (name == null || name.isBlank()) {
            name = defaultIcon();
        }
        Material material = Material.matchMaterial(name);
        if (material == null || !material.isItem()) {
            material = Material.matchMaterial(defaultIcon());
        }
        return material == null ? Material.BOOK : material;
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

    public boolean materialBlacklisted(String material) {
        for (String blocked : blacklistMaterials()) {
            if (blocked != null && blocked.equalsIgnoreCase(material)) {
                return true;
            }
        }
        return false;
    }

    public boolean containsBlacklisted(String text, List<String> fragments) {
        if (text == null || text.isEmpty()) {
            return false;
        }
        String lower = text.toLowerCase(Locale.ROOT);
        for (String fragment : fragments) {
            if (fragment != null && !fragment.isEmpty() && lower.contains(fragment.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    public List<String> emptyIfNull(List<String> values) {
        return values == null ? new ArrayList<>() : values;
    }
}
