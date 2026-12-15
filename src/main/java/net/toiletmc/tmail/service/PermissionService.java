package net.toiletmc.tmail.service;

import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.entity.Player;

public final class PermissionService {
    public boolean has(CommandSender sender, String permission) {
        if (sender == null) {
            return false;
        }
        if (sender instanceof ConsoleCommandSender || !(sender instanceof Player)) {
            return true;
        }
        return sender.hasPermission(permission);
    }

    public boolean playerHas(Player player, String permission) {
        return player != null && player.hasPermission(permission);
    }

    public boolean anyAdmin(CommandSender sender) {
        return has(sender, "tmail.admin.send")
                || has(sender, "tmail.admin.sendall")
                || has(sender, "tmail.admin.inspect")
                || has(sender, "tmail.admin.template")
                || has(sender, "tmail.admin.schedule")
                || has(sender, "tmail.admin.check")
                || has(sender, "tmail.admin.reload");
    }
}
