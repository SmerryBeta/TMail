package net.toiletmc.tmail.model;

import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

public final class AttachmentBundle {
    private final List<ItemStack> items = new ArrayList<>();

    public AttachmentBundle() {
    }

    public AttachmentBundle(List<ItemStack> source) {
        if (source != null) {
            for (ItemStack item : source) {
                if (item != null && !item.getType().isAir() && item.getAmount() > 0) {
                    items.add(item.clone());
                }
            }
        }
    }

    public List<ItemStack> items() {
        return items;
    }

    public boolean isEmpty() {
        return items.isEmpty();
    }

    public List<ItemStack> copies() {
        List<ItemStack> copies = new ArrayList<>();
        for (ItemStack item : items) {
            copies.add(item.clone());
        }
        return copies;
    }
}
