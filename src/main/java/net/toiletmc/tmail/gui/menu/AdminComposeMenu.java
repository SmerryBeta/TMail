package net.toiletmc.tmail.gui.menu;

import net.toiletmc.tmail.gui.MenuService;
import org.bukkit.entity.Player;

public final class AdminComposeMenu {
    private final MenuService menus;

    public AdminComposeMenu(MenuService menus) {
        this.menus = menus;
    }

    public void open(Player player) {
        menus.openAdvance(player);
    }
}
