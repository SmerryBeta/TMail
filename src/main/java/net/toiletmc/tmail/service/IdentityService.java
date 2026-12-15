package net.toiletmc.tmail.service;

import net.toiletmc.tmail.model.PlayerRecord;
import net.toiletmc.tmail.storage.Database;
import net.toiletmc.tmail.storage.PlayerRepository;
import net.toiletmc.tmail.storage.SendStatsRepository;
import net.toiletmc.tmail.util.UuidKind;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public final class IdentityService {
    private final Database database;
    private final PlayerRepository players;
    private final SendStatsRepository stats;

    public IdentityService(Database database, PlayerRepository players, SendStatsRepository stats) {
        this.database = database;
        this.players = players;
        this.stats = stats;
    }

    public CompletableFuture<Void> join(UUID uuid, String name) {
        return database.run(() -> players.recordJoin(uuid, name, System.currentTimeMillis()));
    }

    public CompletableFuture<Void> quit(UUID uuid) {
        return database.run(() -> players.recordQuit(uuid, System.currentTimeMillis()));
    }

    public CompletableFuture<Void> markOfflineAll() {
        return database.run(players::markOfflineAll);
    }

    public CompletableFuture<PlayerRecord> find(UUID uuid) {
        return database.supply(() -> players.find(uuid));
    }

    public CompletableFuture<Void> seedTestData() {
        return database.run(() -> {
            long now = System.currentTimeMillis();
            seed("MailFriend", UuidKind.offlineUuid("MailFriend"), false, now - 2L * 86_400_000L, null);
            seed("SearchTarget", UuidKind.offlineUuid("SearchTarget"), false, now - 3L * 86_400_000L, null);
            seed("ExcludedPlayer", UuidKind.offlineUuid("ExcludedPlayer"), false, now - 86_400_000L, null);
            UUID premium = UUID.fromString("11111111-1111-4111-8111-111111111111");
            seed("PremiumGuest", premium, true, now - 4L * 86_400_000L, null);
            seed("LegacyHero", UuidKind.offlineUuid("LegacyHero"), false, now - 10L * 86_400_000L, premium);
            UUID offlineSame = UuidKind.offlineUuid("SmerryBeta");
            seed("SmerryBeta", offlineSame, false, now - 20L * 86_400_000L, null);
        });
    }

    public CompletableFuture<Void> markSeededSuperseded(UUID premiumUuid, String name) {
        return database.run(() -> {
            if (!UuidKind.premium(premiumUuid)) {
                return;
            }
            PlayerRecord offline = players.find(UuidKind.offlineUuid(name));
            if (offline != null && !offline.premium) {
                players.updateSuperseded(offline.uuid, premiumUuid);
            }
        });
    }

    private void seed(String name, UUID uuid, boolean premium, long lastSeen, UUID supersededBy) throws Exception {
        PlayerRecord record = new PlayerRecord();
        record.uuid = uuid;
        record.name = name;
        record.premium = premium;
        record.firstJoin = lastSeen;
        record.lastSeen = lastSeen;
        record.online = false;
        record.supersededBy = supersededBy;
        players.insertSeed(record);
    }

    public PlayerRepository repository() {
        return players;
    }

    public SendStatsRepository stats() {
        return stats;
    }
}
