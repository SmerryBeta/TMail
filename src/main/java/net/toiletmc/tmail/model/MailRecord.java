package net.toiletmc.tmail.model;

import java.util.UUID;

public final class MailRecord {
    public long id;
    public UUID senderUuid;
    public String senderName;
    public UUID operatorUuid;
    public String operatorName;
    public String displayName;
    public UUID replyUuid;
    public boolean allowReply;
    public UUID recipientUuid;
    public String recipientName;
    public String title;
    public String icon;
    public String body;
    public long createdAt;
    public boolean read;
    public byte[] items;
    public int claimed;
    public long expireAt;
    public boolean expiryDone;
    public boolean systemMail;
    public boolean hiddenSender;

    public boolean hasItems() {
        return items != null && items.length > 0;
    }

    public boolean unclaimedAttachments() {
        return hasItems() && claimed == 0;
    }
}
