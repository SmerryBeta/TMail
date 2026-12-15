package net.toiletmc.tmail.gui;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class MenuHolder implements InventoryHolder {
    public String type = "";
    public int page = 1;
    /** 0=all, 1=unread, 2=read */
    public int filterMode;
    public boolean unreadOnly;
    public UUID target;
    public String targetName = "";
    public boolean inspect;
    public boolean systemOutbox;
    public long mailId;
    public String search = "";
    public boolean searchMode;
    public UUID draftOwner;
    public boolean draftReadonly;
    public final List<Long> mailIds = new ArrayList<>();
    public final List<UUID> heads = new ArrayList<>();
    public final List<String> icons = new ArrayList<>();
    public String backType = "inbox";
    public int backPage = 1;
    public int backFilterMode;
    public boolean backUnread;
    public boolean sentView;
    private Inventory inventory;

    public void inventory(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
