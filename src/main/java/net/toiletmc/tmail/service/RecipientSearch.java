package net.toiletmc.tmail.service;

import net.toiletmc.tmail.model.PlayerRecord;
import net.toiletmc.tmail.storage.Database;
import net.toiletmc.tmail.storage.PlayerRepository;
import net.toiletmc.tmail.storage.SendStatsRepository;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public final class RecipientSearch {
    private static final int RECENT_LIMIT = 28;

    private final Database database;
    private final PlayerRepository players;
    private final SendStatsRepository stats;

    public RecipientSearch(Database database, PlayerRepository players, SendStatsRepository stats) {
        this.database = database;
        this.players = players;
        this.stats = stats;
    }

    /** Recent send recipients only, ordered by last online time. */
    public CompletableFuture<List<PlayerRecord>> history(UUID viewer, boolean allowSelf) {
        return database.supply(() -> {
            Set<UUID> recent = new HashSet<>();
            for (SendStatsRepository.Stat stat : stats.history(viewer)) {
                recent.add(stat.recipient);
            }
            List<PlayerRecord> result = new ArrayList<>();
            for (UUID id : recent) {
                PlayerRecord record = players.find(id);
                if (record == null) {
                    continue;
                }
                if (!allowSelf && record.uuid.equals(viewer)) {
                    continue;
                }
                record.lastSent = stats.lastSent(viewer, record.uuid);
                result.add(record);
            }
            result.sort(Comparator.comparingLong((PlayerRecord record) -> record.lastSeen).reversed());
            if (result.size() > RECENT_LIMIT) {
                return new ArrayList<>(result.subList(0, RECENT_LIMIT));
            }
            return result;
        });
    }

    /** No free-text search; return recent contacts for empty/any query. */
    public CompletableFuture<List<PlayerRecord>> search(UUID viewer, String query) {
        return history(viewer, false);
    }

    public CompletableFuture<PlayerRecord> resolve(String name) {
        return database.supply(() -> resolveSync(name));
    }

    public PlayerRecord resolveSync(String name) throws Exception {
        if (name == null || name.isBlank()) {
            return null;
        }
        List<PlayerRecord> exact = new ArrayList<>();
        List<PlayerRecord> alias = new ArrayList<>();
        Map<UUID, List<String>> names = players.allNames();
        for (PlayerRecord record : players.all()) {
            if (record.name != null && record.name.equalsIgnoreCase(name)) {
                exact.add(record);
                continue;
            }
            for (String previous : names.getOrDefault(record.uuid, List.of())) {
                if (previous.equalsIgnoreCase(name)) {
                    alias.add(record);
                    break;
                }
            }
        }
        List<PlayerRecord> pool = exact.isEmpty() ? alias : exact;
        if (pool.isEmpty()) {
            return null;
        }
        List<PlayerRecord> valid = new ArrayList<>();
        for (PlayerRecord record : pool) {
            if (!record.superseded()) {
                valid.add(record);
            }
        }
        if (valid.isEmpty()) {
            return pool.get(0);
        }
        valid.sort(Comparator.comparingLong((PlayerRecord record) -> record.lastSeen).reversed());
        return valid.get(0);
    }
}
