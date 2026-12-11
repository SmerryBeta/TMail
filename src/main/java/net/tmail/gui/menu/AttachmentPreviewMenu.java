package net.tmail.gui.menu;

import net.tmail.gui.MenuService;
import org.bukkit.entity.Player;

public final class AttachmentPreviewMenu {
    private final MenuService menus;

    public AttachmentPreviewMenu(MenuService menus) {
        this.menus = menus;
    }

    public void open(Player player, long mailId) {
        menus.openAttachments(player, mailId, "inbox", 1, true, false, false);
    }
}
