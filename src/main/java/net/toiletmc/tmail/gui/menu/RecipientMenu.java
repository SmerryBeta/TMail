package net.toiletmc.tmail.gui.menu;

import net.toiletmc.tmail.gui.MenuService;
import org.bukkit.entity.Player;

public final class RecipientMenu {
    private final MenuService menus;

    public RecipientMenu(MenuService menus) {
        this.menus = menus;
    }

    public void open(Player player, int page, String query) {
        menus.openRecipients(player, page);
    }
}
