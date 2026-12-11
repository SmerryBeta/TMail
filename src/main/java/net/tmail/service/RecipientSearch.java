package net.tmail.service;

import net.tmail.model.PlayerRecord;
import net.tmail.storage.Database;
import net.tmail.storage.PlayerRepository;
import net.tmail.storage.SendStatsRepository;
import org.bukkit.Bukkit;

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
    private final Database database;
    private final PlayerRepository players;
    private final SendStatsRepository stats;

    public RecipientSearch(Database database, PlayerRepository players, SendStatsRepository stats) {
        this.database = database;
        this.players = players;
        this.stats = stats;
    }

    public CompletableFuture<List<PlayerRecord>> history(UUID viewer, boolean allowSelf) {
        return database.supply(() -> {
            List<PlayerRecord> result = new ArrayList<>();
            Set<UUID> seen = new HashSet<>();
            for (SendStatsRepository.Stat stat : stats.history(viewer)) {
                PlayerRecord record = players.find(stat.recipient);
                if (record == null) {
                    continue;
                }
                record.sendCount = stat.count;
                record.lastSent = stat.lastSent;
                result.add(record);
                seen.add(record.uuid);
            }
            List<PlayerRecord> others = new ArrayList<>(players.all());
            others.sort(Comparator.comparingLong((PlayerRecord record) -> record.lastSeen).reversed());
            for (PlayerRecord record : others) {
                if (seen.contains(record.uuid)) {
                    continue;
                }
                if (!allowSelf && record.uuid.equals(viewer)) {
                    continue;
                }
                record.sendCount = stats.count(viewer, record.uuid);
                record.lastSent = stats.lastSent(viewer, record.uuid);
                result.add(record);
            }
            return result;
        });
    }

    public CompletableFuture<List<PlayerRecord>> search(UUID viewer, String query) {
        return database.supply(() -> {
            String needle = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
            Map<UUID, List<String>> names = players.allNames();
            List<Scored> scored = new ArrayList<>();
            for (PlayerRecord record : players.all()) {
                int rank = rank(needle, record.name);
                List<String> aliases = names.getOrDefault(record.uuid, List.of());
                for (String alias : aliases) {
                    rank = Math.min(rank, rank(needle, alias));
                }
                if (rank >= 99) {
                    continue;
                }
                record.sendCount = viewer == null ? 0 : stats.count(viewer, record.uuid);
                record.lastSent = viewer == null ? 0 : stats.lastSent(viewer, record.uuid);
                scored.add(new Scored(rank, record));
            }
            scored.sort(Comparator.comparingInt((Scored item) -> item.rank)
                    .thenComparing(item -> item.record.name, String.CASE_INSENSITIVE_ORDER));
            List<PlayerRecord> result = new ArrayList<>();
            for (Scored item : scored) {
                result.add(item.record);
            }
            return result;
        });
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
        List<PlayerRecord> chosen = valid.isEmpty() ? pool : valid;
        chosen.sort((left, right) -> {
            boolean leftOnline = Bukkit.getPlayer(left.uuid) != null;
            boolean rightOnline = Bukkit.getPlayer(right.uuid) != null;
            if (leftOnline != rightOnline) {
                return leftOnline ? -1 : 1;
            }
            if (left.premium != right.premium) {
                return left.premium ? -1 : 1;
            }
            return Long.compare(right.lastSeen, left.lastSeen);
        });
        return chosen.get(0);
    }

    public CompletableFuture<PlayerRecord> findExactCurrent(String name) {
        return database.supply(() -> {
            PlayerRecord best = null;
            for (PlayerRecord record : players.all()) {
                if (record.name != null && record.name.equalsIgnoreCase(name)) {
                    if (best == null || (best.superseded() && !record.superseded()) || record.premium) {
                        best = record;
                    }
                }
            }
            return best;
        });
    }

    private int rank(String query, String name) {
        if (name == null) {
            return 99;
        }
        String value = name.toLowerCase(Locale.ROOT);
        if (query.isEmpty()) {
            return 2;
        }
        if (value.equals(query)) {
            return 0;
        }
        if (value.startsWith(query)) {
            return 1;
        }
        if (value.contains(query)) {
            return 2;
        }
        return 99;
    }

    private record Scored(int rank, PlayerRecord record) {
    }
}
