package net.toiletmc.tmail.event;

import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

public final class MailBroadcastEvent extends Event implements Cancellable {
    private static final HandlerList HANDLERS = new HandlerList();
    private String signature;
    private String title;
    private String body;
    private boolean cancelled;

    public MailBroadcastEvent(String signature, String title, String body) {
        this.signature = signature;
        this.title = title;
        this.body = body;
    }

    public String getSignature() {
        return signature;
    }

    public void setSignature(String signature) {
        this.signature = signature;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getBody() {
        return body;
    }

    public void setContent(String body) {
        this.body = body;
    }

    public void setBody(String body) {
        this.body = body;
    }

    public String getContent() {
        return body;
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void setCancelled(boolean cancelled) {
        this.cancelled = cancelled;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
