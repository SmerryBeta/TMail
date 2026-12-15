package net.toiletmc.tmail.model;

import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class MailDraft {
    public UUID playerUuid;
    public UUID receiverUuid;
    public String receiverName;
    public String title;
    public String icon;
    public String body;
    public List<ItemStack> items = new ArrayList<>();
    public String signature;
    public Integer expireDays;
    public String broadcastScope;
    public Long scheduleAt;
    public long updatedAt;

    public boolean hasAttachments() {
        if (items == null) {
            return false;
        }
        for (ItemStack item : items) {
            if (item != null && !item.getType().isAir() && item.getAmount() > 0) {
                return true;
            }
        }
        return false;
    }

    public List<ItemStack> attachmentCopies() {
        List<ItemStack> copies = new ArrayList<>();
        if (items == null) {
            return copies;
        }
        for (ItemStack item : items) {
            if (item != null && !item.getType().isAir() && item.getAmount() > 0) {
                copies.add(item.clone());
            }
        }
        return copies;
    }
}
