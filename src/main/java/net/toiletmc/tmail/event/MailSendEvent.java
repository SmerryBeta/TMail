package net.toiletmc.tmail.event;

import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

import java.util.UUID;

public final class MailSendEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();
    private final long mailId;
    private final UUID sender;
    private final UUID recipient;

    public MailSendEvent(long mailId, UUID sender, UUID recipient) {
        this.mailId = mailId;
        this.sender = sender;
        this.recipient = recipient;
    }

    public long getMailId() {
        return mailId;
    }

    public UUID getSender() {
        return sender;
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
