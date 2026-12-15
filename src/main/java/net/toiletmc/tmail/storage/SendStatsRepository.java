package net.toiletmc.tmail.storage;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class SendStatsRepository {
    private final Database database;

    public SendStatsRepository(Database database) {
        this.database = database;
    }

    public void increment(UUID sender, UUID recipient, long now) throws Exception {
        try (PreparedStatement statement = database.connection().prepareStatement("""
                INSERT INTO send_stats(sender_uuid, recipient_uuid, send_count, last_sent) VALUES(?,?,1,?)
                ON CONFLICT(sender_uuid, recipient_uuid) DO UPDATE SET send_count = send_count + 1, last_sent = excluded.last_sent
                """)) {
            statement.setString(1, sender.toString());
            statement.setString(2, recipient.toString());
            statement.setLong(3, now);
            statement.executeUpdate();
        }
    }

    public int count(UUID sender, UUID recipient) throws Exception {
        try (PreparedStatement statement = database.connection().prepareStatement(
                "SELECT send_count FROM send_stats WHERE sender_uuid=? AND recipient_uuid=?")) {
            statement.setString(1, sender.toString());
            statement.setString(2, recipient.toString());
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? result.getInt(1) : 0;
            }
        }
    }

    public long lastSent(UUID sender, UUID recipient) throws Exception {
        try (PreparedStatement statement = database.connection().prepareStatement(
                "SELECT last_sent FROM send_stats WHERE sender_uuid=? AND recipient_uuid=?")) {
            statement.setString(1, sender.toString());
            statement.setString(2, recipient.toString());
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? result.getLong(1) : 0L;
            }
        }
    }

    public List<Stat> history(UUID sender) throws Exception {
        List<Stat> stats = new ArrayList<>();
        try (PreparedStatement statement = database.connection().prepareStatement(
                "SELECT recipient_uuid, send_count, last_sent FROM send_stats WHERE sender_uuid=? ORDER BY send_count DESC, last_sent DESC")) {
            statement.setString(1, sender.toString());
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    Stat stat = new Stat();
                    stat.recipient = UUID.fromString(result.getString(1));
                    stat.count = result.getInt(2);
                    stat.lastSent = result.getLong(3);
                    stats.add(stat);
                }
            }
        }
        return stats;
    }

    public static final class Stat {
        public UUID recipient;
        public int count;
        public long lastSent;
    }
}
