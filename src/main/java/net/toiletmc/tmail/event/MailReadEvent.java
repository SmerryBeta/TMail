package net.toiletmc.tmail.event;

import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

import java.util.UUID;

public final class MailReadEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();
    private final long mailId;
    private final UUID reader;

    public MailReadEvent(long mailId, UUID reader) {
        this.mailId = mailId;
        this.reader = reader;
    }

    public long getMailId() {
        return mailId;
    }

    public UUID getReader() {
        return reader;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
