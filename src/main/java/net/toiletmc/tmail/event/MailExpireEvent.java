package net.toiletmc.tmail.event;

import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class MailExpireEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();
    private final long mailId;
    private final UUID recipient;
    private final UUID sender;
    private final List<ItemStack> items;

    public MailExpireEvent(long mailId, UUID recipient, UUID sender, List<ItemStack> items) {
        this.mailId = mailId;
        this.recipient = recipient;
        this.sender = sender;
        this.items = items == null ? new ArrayList<>() : new ArrayList<>(items);
    }

    public long getMailId() {
        return mailId;
    }

    public UUID getRecipient() {
        return recipient;
    }

    public UUID getSender() {
        return sender;
    }

    public List<ItemStack> getItems() {
        return items;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
