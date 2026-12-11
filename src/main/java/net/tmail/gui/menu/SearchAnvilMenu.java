package net.tmail.gui.menu;

import net.tmail.gui.MenuService;
import org.bukkit.entity.Player;

public final class SearchAnvilMenu {
    private final MenuService menus;

    public SearchAnvilMenu(MenuService menus) {
        this.menus = menus;
    }

    public void open(Player player) {
        menus.openSearch(player);
    }
}
