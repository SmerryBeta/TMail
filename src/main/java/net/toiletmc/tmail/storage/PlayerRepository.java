package net.toiletmc.tmail.storage;

import net.toiletmc.tmail.model.PlayerRecord;
import net.toiletmc.tmail.util.UuidKind;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public final class PlayerRepository {
    private final Database database;

    public PlayerRepository(Database database) {
        this.database = database;
    }

    public void recordJoin(UUID uuid, String name, long now) throws Exception {
        PlayerRecord existing = find(uuid);
        if (existing != null && existing.name != null && !existing.name.equalsIgnoreCase(name)) {
            rememberName(uuid, existing.name);
        }
        if (existing == null) {
            try (PreparedStatement statement = database.connection().prepareStatement(
                    "INSERT INTO players(uuid, name, premium, first_join, last_seen, online, superseded_by) VALUES(?,?,0,?,?,1,NULL)")) {
                statement.setString(1, uuid.toString());
                statement.setString(2, name);
                statement.setLong(3, now);
                statement.setLong(4, now);
                statement.executeUpdate();
            }
        } else {
            try (PreparedStatement statement = database.connection().prepareStatement(
                    "UPDATE players SET name=?, premium=0, last_seen=?, online=1, superseded_by=NULL WHERE uuid=?")) {
                statement.setString(1, name);
                statement.setLong(2, now);
                statement.setString(3, uuid.toString());
                statement.executeUpdate();
            }
        }
        rememberName(uuid, name);
        if (UuidKind.premium(uuid)) {
            markSuperseded(uuid, name);
        }
    }

    public void recordQuit(UUID uuid, long now) throws Exception {
        try (PreparedStatement statement = database.connection().prepareStatement(
                "UPDATE players SET last_seen=?, online=0 WHERE uuid=?")) {
            statement.setLong(1, now);
            statement.setString(2, uuid.toString());
            statement.executeUpdate();
        }
    }

    public void markOfflineAll() throws Exception {
        try (PreparedStatement statement = database.connection().prepareStatement("UPDATE players SET online=0")) {
            statement.executeUpdate();
        }
    }

    public PlayerRecord find(UUID uuid) throws Exception {
        try (PreparedStatement statement = database.connection().prepareStatement("SELECT * FROM players WHERE uuid=?")) {
            statement.setString(1, uuid.toString());
            try (ResultSet result = statement.executeQuery()) {
                if (result.next()) {
                    return map(result);
                }
            }
        }
        return null;
    }

    public List<PlayerRecord> all() throws Exception {
        List<PlayerRecord> players = new ArrayList<>();
        try (PreparedStatement statement = database.connection().prepareStatement("SELECT * FROM players");
             ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                players.add(map(result));
            }
        }
        return players;
    }

    public List<String> names(UUID uuid) throws Exception {
        List<String> names = new ArrayList<>();
        try (PreparedStatement statement = database.connection().prepareStatement("SELECT name FROM player_names WHERE uuid=?")) {
            statement.setString(1, uuid.toString());
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    names.add(result.getString(1));
                }
            }
        }
        return names;
    }

    public Map<UUID, List<String>> allNames() throws Exception {
        Map<UUID, List<String>> names = new LinkedHashMap<>();
        try (PreparedStatement statement = database.connection().prepareStatement("SELECT uuid, name FROM player_names");
             ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                UUID uuid = UUID.fromString(result.getString(1));
                names.computeIfAbsent(uuid, key -> new ArrayList<>()).add(result.getString(2));
            }
        }
        return names;
    }

    public void insertSeed(PlayerRecord record) throws Exception {
        if (find(record.uuid) != null) {
            return;
        }
        try (PreparedStatement statement = database.connection().prepareStatement(
                "INSERT INTO players(uuid, name, premium, first_join, last_seen, online, superseded_by) VALUES(?,?,?,?,?,?,?)")) {
            statement.setString(1, record.uuid.toString());
            statement.setString(2, record.name);
            statement.setInt(3, 0);
            statement.setLong(4, record.firstJoin);
            statement.setLong(5, record.lastSeen);
            statement.setInt(6, record.online ? 1 : 0);
            statement.setString(7, record.supersededBy == null ? null : record.supersededBy.toString());
            statement.executeUpdate();
        }
        rememberName(record.uuid, record.name);
    }

    public void updateSuperseded(UUID uuid, UUID premiumUuid) throws Exception {
        try (PreparedStatement statement = database.connection().prepareStatement(
                "UPDATE players SET superseded_by=? WHERE uuid=?")) {
            statement.setString(1, premiumUuid.toString());
            statement.setString(2, uuid.toString());
            statement.executeUpdate();
        }
    }

    private void rememberName(UUID uuid, String name) throws Exception {
        try (PreparedStatement statement = database.connection().prepareStatement(
                "INSERT OR IGNORE INTO player_names(uuid, name) VALUES(?,?)")) {
            statement.setString(1, uuid.toString());
            statement.setString(2, name);
            statement.executeUpdate();
        }
    }

    private void markSuperseded(UUID premiumUuid, String name) throws Exception {
        List<UUID> ids = new ArrayList<>();
        for (PlayerRecord record : all()) {
            if (record.uuid.equals(premiumUuid) || UuidKind.premium(record.uuid)) {
                continue;
            }
            if (record.name != null && record.name.equalsIgnoreCase(name)) {
                ids.add(record.uuid);
                continue;
            }
            for (String previous : names(record.uuid)) {
                if (previous.equalsIgnoreCase(name)) {
                    ids.add(record.uuid);
                    break;
                }
            }
        }
        for (UUID id : ids) {
            updateSuperseded(id, premiumUuid);
        }
    }

    private PlayerRecord map(ResultSet result) throws Exception {
        PlayerRecord record = new PlayerRecord();
        record.uuid = UUID.fromString(result.getString("uuid"));
        record.name = result.getString("name");
        record.premium = UuidKind.premium(record.uuid);
        record.firstJoin = result.getLong("first_join");
        record.lastSeen = result.getLong("last_seen");
        record.online = result.getInt("online") == 1;
        String superseded = result.getString("superseded_by");
        record.supersededBy = superseded == null || superseded.isBlank() ? null : UUID.fromString(superseded);
        return record;
    }
}
