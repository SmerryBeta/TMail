package net.toiletmc.tmail.gui.menu;

import net.toiletmc.tmail.gui.MenuService;
import org.bukkit.entity.Player;

public final class MailDetailMenu {
    private final MenuService menus;

    public MailDetailMenu(MenuService menus) {
        this.menus = menus;
    }

    public void open(Player player, long mailId) {
        menus.openDetail(player, mailId, false, false, "inbox", 1, 0);
    }
}
