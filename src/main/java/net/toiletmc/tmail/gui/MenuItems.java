package net.toiletmc.tmail.gui;

import net.toiletmc.tmail.config.MenuSettings;
import net.toiletmc.tmail.util.Text;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

public final class MenuItems {
    private final MenuSettings menus;

    public MenuItems(MenuSettings menus) {
        this.menus = menus;
    }

    public ItemStack filler() {
        return named(menus.fillerMaterial(), menus.fillerName(), List.of());
    }

    public ItemStack item(String key, String fallbackMaterial, String fallbackName, String... replacements) {
        Material material = menus.material(key, fallbackMaterial);
        String name = menus.name(key, fallbackName);
        List<String> lore = new ArrayList<>();
        for (String line : menus.lore(key)) {
            lore.add(apply(line, replacements));
        }
        return named(material, apply(name, replacements), lore);
    }

    public ItemStack named(Material material, String name, List<String> lore) {
        ItemStack item = new ItemStack(material == null ? Material.STONE : material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(Text.color(name));
            if (lore != null && !lore.isEmpty()) {
                List<net.kyori.adventure.text.Component> lines = new ArrayList<>();
                for (String line : lore) {
                    lines.add(Text.color(line));
                }
                meta.lore(lines);
            }
            item.setItemMeta(meta);
        }
        return item;
    }

    public ItemStack named(Material material, String name, String... lore) {
        return named(material, name, List.of(lore));
    }

    private String apply(String text, String... replacements) {
        String result = text == null ? "" : text;
        for (int i = 0; i + 1 < replacements.length; i += 2) {
            result = result.replace(replacements[i], replacements[i + 1] == null ? "" : replacements[i + 1]);
        }
        return result;
    }
}
