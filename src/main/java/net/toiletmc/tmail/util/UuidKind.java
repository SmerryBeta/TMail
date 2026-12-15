package net.toiletmc.tmail.util;

import java.util.UUID;

public final class UuidKind {
    private UuidKind() {
    }

    public static boolean premium(UUID uuid) {
        return uuid != null && uuid.version() == 4;
    }

    public static UUID offlineUuid(String name) {
        return UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
}
