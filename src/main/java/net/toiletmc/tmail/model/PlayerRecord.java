package net.toiletmc.tmail.model;

import java.util.UUID;

public final class PlayerRecord {
    public UUID uuid;
    public String name;
    public boolean premium;
    public long firstJoin;
    public long lastSeen;
    public boolean online;
    public UUID supersededBy;
    public int sendCount;
    public long lastSent;

    public boolean superseded() {
        return supersededBy != null;
    }
}
