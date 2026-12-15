package net.toiletmc.tmail.api;

import java.util.List;
import java.util.UUID;

public final class MailView {
    private final long id;
    private final UUID sender;
    private final String displayName;
    private final UUID recipient;
    private final String recipientName;
    private final String title;
    private final String body;
    private final String icon;
    private final long createdAt;
    private final boolean read;
    private final boolean claimed;
    private final boolean systemMail;
    private final boolean allowReply;
    private final List<AttachmentView> attachments;

    public MailView(long id, UUID sender, String displayName, UUID recipient, String recipientName, String title, String body,
                    String icon, long createdAt, boolean read, boolean claimed, boolean systemMail, boolean allowReply,
                    List<AttachmentView> attachments) {
        this.id = id;
        this.sender = sender;
        this.displayName = displayName;
        this.recipient = recipient;
        this.recipientName = recipientName;
        this.title = title;
        this.body = body;
        this.icon = icon;
        this.createdAt = createdAt;
        this.read = read;
        this.claimed = claimed;
        this.systemMail = systemMail;
        this.allowReply = allowReply;
        this.attachments = attachments;
    }

    public long id() {
        return id;
    }

    public UUID sender() {
        return sender;
    }

    public String displayName() {
        return displayName;
    }

    public UUID recipient() {
        return recipient;
    }

    public String recipientName() {
        return recipientName;
    }

    public String title() {
        return title;
    }

    public String body() {
        return body;
    }

    public String icon() {
        return icon;
    }

    public long createdAt() {
        return createdAt;
    }

    public boolean read() {
        return read;
    }

    public boolean claimed() {
        return claimed;
    }

    public boolean systemMail() {
        return systemMail;
    }

    public boolean allowReply() {
        return allowReply;
    }

    public List<AttachmentView> attachments() {
        return attachments;
    }

    public boolean hasAttachments() {
        return attachments != null && !attachments.isEmpty();
    }
}
