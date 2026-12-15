package net.toiletmc.tmail.config;

import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;

public final class MenuSettings {
    private final PluginSettings settings;
    private YamlConfiguration menus;

    public MenuSettings(JavaPlugin plugin, PluginSettings settings) {
        this.settings = settings;
    }

    public void reload() {
        menus = settings.loadYaml("menus.yml", "menus.yml");
    }

    public String title(String path, String fallback) {
        return menus.getString(path, fallback);
    }

    public int size(String path, int fallback) {
        int size = menus.getInt(path, fallback);
        if (size < 9 || size > 54 || size % 9 != 0) {
            return fallback;
        }
        return size;
    }

    public int slot(String path, int fallback) {
        return menus.getInt(path, fallback);
    }

    public List<Integer> slots(String path, List<Integer> fallback) {
        List<Integer> values = menus.getIntegerList(path);
        return values == null || values.isEmpty() ? fallback : values;
    }

    public Material fillerMaterial() {
        Material material = Material.matchMaterial(menus.getString("filler.material", "BLACK_STAINED_GLASS_PANE"));
        return material == null ? Material.BLACK_STAINED_GLASS_PANE : material;
    }

    public String fillerName() {
        return menus.getString("filler.name", "&0");
    }

    public Material material(String item, String fallback) {
        Material material = Material.matchMaterial(menus.getString("items." + item + ".material", fallback));
        Material fallbackMaterial = Material.matchMaterial(fallback);
        return material == null ? (fallbackMaterial == null ? Material.STONE : fallbackMaterial) : material;
    }

    public String name(String item, String fallback) {
        return menus.getString("items." + item + ".name", fallback);
    }

    public List<String> lore(String item) {
        List<String> lore = menus.getStringList("items." + item + ".lore");
        return lore == null ? new ArrayList<>() : lore;
    }
}
