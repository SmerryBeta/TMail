package net.toiletmc.tmail.event;

import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

import java.util.UUID;

public final class MailReceiveEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();
    private final long mailId;
    private final UUID recipient;

    public MailReceiveEvent(long mailId, UUID recipient) {
        this.mailId = mailId;
        this.recipient = recipient;
    }

    public long getMailId() {
        return mailId;
    }

    public UUID getRecipient() {
        return recipient;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
