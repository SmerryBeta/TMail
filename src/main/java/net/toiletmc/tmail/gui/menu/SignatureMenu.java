package net.toiletmc.tmail.gui.menu;

import net.toiletmc.tmail.gui.MenuService;
import org.bukkit.entity.Player;

public final class SignatureMenu {
    private final MenuService menus;

    public SignatureMenu(MenuService menus) {
        this.menus = menus;
    }

    public void open(Player player) {
        menus.openSignatures(player);
    }
}
