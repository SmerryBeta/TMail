package net.toiletmc.tmail.gui.menu;

import net.toiletmc.tmail.gui.MenuService;
import org.bukkit.entity.Player;

public final class ScheduleMenu {
    private final MenuService menus;

    public ScheduleMenu(MenuService menus) {
        this.menus = menus;
    }

    public void open(Player player) {
        menus.openSchedules(player);
    }
}
