package net.toiletmc.tmail.gui;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class ChatInput {
    public enum Kind {
        TITLE,
        SIGNATURE,
        RECEIVER,
        SCHEDULE,
        EXPIRE,
        SEARCH,
        BROADCAST_NAMES,
        BROADCAST_SINCE,
        BROADCAST_START,
        BROADCAST_END
    }

    public record Pending(Kind kind, String extra) {
    }

    private final Map<UUID, Pending> pending = new ConcurrentHashMap<>();

    public void begin(UUID player, Kind kind) {
        pending.put(player, new Pending(kind, ""));
    }

    public void begin(UUID player, Kind kind, String extra) {
        pending.put(player, new Pending(kind, extra == null ? "" : extra));
    }

    public Pending take(UUID player) {
        return pending.remove(player);
    }

    public boolean waiting(UUID player) {
        return pending.containsKey(player);
    }

    public void cancel(UUID player) {
        pending.remove(player);
    }
}
