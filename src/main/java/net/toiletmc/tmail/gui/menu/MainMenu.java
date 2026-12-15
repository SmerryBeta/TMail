package net.toiletmc.tmail.gui.menu;

import net.toiletmc.tmail.gui.MenuService;
import org.bukkit.entity.Player;

public final class MainMenu {
    private final MenuService menus;

    public MainMenu(MenuService menus) {
        this.menus = menus;
    }

    public void open(Player player) {
        menus.openMain(player);
    }
}
