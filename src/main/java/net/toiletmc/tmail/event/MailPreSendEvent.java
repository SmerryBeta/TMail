package net.toiletmc.tmail.event;

import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class MailPreSendEvent extends Event implements Cancellable {
    private static final HandlerList HANDLERS = new HandlerList();
    private final UUID sender;
    private List<UUID> recipients;
    private String title;
    private String body;
    private List<ItemStack> attachments;
    private String signature;
    private boolean cancelled;

    public MailPreSendEvent(UUID sender, List<UUID> recipients, String title, String body, List<ItemStack> attachments, String signature) {
        this.sender = sender;
        this.recipients = new ArrayList<>(recipients);
        this.title = title;
        this.body = body;
        this.attachments = attachments == null ? new ArrayList<>() : new ArrayList<>(attachments);
        this.signature = signature;
    }

    public UUID getSender() {
        return sender;
    }

    public List<UUID> getRecipients() {
        return recipients;
    }

    public void setRecipients(List<UUID> recipients) {
        this.recipients = recipients == null ? new ArrayList<>() : new ArrayList<>(recipients);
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

    public void setBody(String body) {
        this.body = body;
    }

    public List<ItemStack> getAttachments() {
        return attachments;
    }

    public void setAttachments(List<ItemStack> attachments) {
        this.attachments = attachments == null ? new ArrayList<>() : new ArrayList<>(attachments);
    }

    public String getSignature() {
        return signature;
    }

    public void setSignature(String signature) {
        this.signature = signature;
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
