package net.toiletmc.tmail.api;

import java.util.UUID;

public final class PlayerIdentity {
    private final UUID uuid;
    private final String name;
    private final boolean premium;
    private final boolean online;
    private final long lastSeen;
    private final UUID supersededBy;
    private final int sendCount;

    public PlayerIdentity(UUID uuid, String name, boolean premium, boolean online, long lastSeen, UUID supersededBy, int sendCount) {
        this.uuid = uuid;
        this.name = name;
        this.premium = premium;
        this.online = online;
        this.lastSeen = lastSeen;
        this.supersededBy = supersededBy;
        this.sendCount = sendCount;
    }

    public UUID uuid() {
        return uuid;
    }

    public String name() {
        return name;
    }

    public boolean premium() {
        return premium;
    }

    public boolean online() {
        return online;
    }

    public long lastSeen() {
        return lastSeen;
    }

    public UUID supersededBy() {
        return supersededBy;
    }

    public boolean superseded() {
        return supersededBy != null;
    }

    public int sendCount() {
        return sendCount;
    }
}
