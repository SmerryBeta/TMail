package net.toiletmc.tmail.gui.menu;

import net.toiletmc.tmail.gui.MenuService;
import org.bukkit.entity.Player;

public final class ComposeMenu {
    private final MenuService menus;

    public ComposeMenu(MenuService menus) {
        this.menus = menus;
    }

    public void open(Player player) {
        menus.openDraft(player);
    }
}
