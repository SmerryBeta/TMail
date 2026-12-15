package net.toiletmc.tmail.model;

import java.util.UUID;

public final class ScheduledMail {
    public long id;
    public UUID ownerUuid;
    public String ownerName;
    public String snapshot;
    public long sendAt;
    public String status;
}
