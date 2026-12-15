package net.toiletmc.tmail.gui.menu;

import net.toiletmc.tmail.gui.MenuService;
import org.bukkit.entity.Player;

public final class AttachmentPreviewMenu {
    private final MenuService menus;

    public AttachmentPreviewMenu(MenuService menus) {
        this.menus = menus;
    }

    public void open(Player player, long mailId) {
        menus.openAttachments(player, mailId, "inbox", 1, 0, false, false);
    }
}
