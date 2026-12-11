package net.tmail.command;

import net.tmail.service.PermissionService;
import org.bukkit.command.CommandSender;

public final class CommandAccess {
    private final PermissionService permissions;

    public CommandAccess(PermissionService permissions) {
        this.permissions = permissions;
    }

    public boolean allows(CommandSender sender, String permission) {
        return permissions.has(sender, permission);
    }
}
