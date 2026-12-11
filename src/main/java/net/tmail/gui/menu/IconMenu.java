package net.tmail.gui.menu;

import net.tmail.gui.MenuService;
import org.bukkit.entity.Player;

public final class IconMenu {
    private final MenuService menus;

    public IconMenu(MenuService menus) {
        this.menus = menus;
    }

    public void open(Player player) {
        menus.openIcons(player);
    }
}
