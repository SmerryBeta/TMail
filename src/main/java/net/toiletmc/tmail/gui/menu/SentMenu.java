package net.toiletmc.tmail.gui.menu;

import net.toiletmc.tmail.gui.MenuService;
import org.bukkit.entity.Player;

public final class SentMenu {
    private final MenuService menus;

    public SentMenu(MenuService menus) {
        this.menus = menus;
    }

    public void open(Player player, int page) {
        menus.openSent(player, page);
    }
}
