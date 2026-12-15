package net.toiletmc.tmail.gui.menu;

import net.toiletmc.tmail.gui.MenuService;
import org.bukkit.entity.Player;

public final class InboxMenu {
    private final MenuService menus;

    public InboxMenu(MenuService menus) {
        this.menus = menus;
    }

    public void open(Player player, boolean unreadOnly, int page) {
        menus.openInbox(player, unreadOnly, page);
    }

    public void open(Player player, int filterMode, int page) {
        menus.openInbox(player, filterMode, page);
    }
}
