package net.tmail.gui.menu;

import net.tmail.gui.MenuService;
import net.tmail.model.PlayerRecord;
import org.bukkit.entity.Player;

import java.util.List;

public final class RecipientPreviewMenu {
    private final MenuService menus;

    public RecipientPreviewMenu(MenuService menus) {
        this.menus = menus;
    }

    public void open(Player player, List<PlayerRecord> records, int page) {
        menus.openRecipientPreview(player, records, page);
    }
}
