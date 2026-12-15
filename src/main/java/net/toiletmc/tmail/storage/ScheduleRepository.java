package net.toiletmc.tmail.storage;

import net.toiletmc.tmail.model.ScheduledMail;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class ScheduleRepository {
    private final Database database;

    public ScheduleRepository(Database database) {
        this.database = database;
    }

    public long insert(ScheduledMail mail) throws Exception {
        try (PreparedStatement statement = database.connection().prepareStatement(
                "INSERT INTO scheduled_mails(owner_uuid, owner_name, snapshot, send_at, status) VALUES(?,?,?,?,?)",
                Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, mail.ownerUuid == null ? null : mail.ownerUuid.toString());
            statement.setString(2, mail.ownerName);
            statement.setString(3, mail.snapshot);
            statement.setLong(4, mail.sendAt);
            statement.setString(5, mail.status);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getLong(1);
                }
            }
        }
        try (PreparedStatement statement = database.connection().prepareStatement("SELECT last_insert_rowid()");
             ResultSet result = statement.executeQuery()) {
            if (result.next()) {
                return result.getLong(1);
            }
        }
        return -1;
    }

    public List<ScheduledMail> pending() throws Exception {
        return list("SELECT * FROM scheduled_mails WHERE status='pending' ORDER BY send_at ASC");
    }

    public List<ScheduledMail> due(long now) throws Exception {
        List<ScheduledMail> mails = new ArrayList<>();
        try (PreparedStatement statement = database.connection().prepareStatement(
                "SELECT * FROM scheduled_mails WHERE status='pending' AND send_at<=? ORDER BY send_at ASC")) {
            statement.setLong(1, now);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    mails.add(map(result));
                }
            }
        }
        return mails;
    }

    public ScheduledMail find(long id) throws Exception {
        try (PreparedStatement statement = database.connection().prepareStatement("SELECT * FROM scheduled_mails WHERE id=?")) {
            statement.setLong(1, id);
            try (ResultSet result = statement.executeQuery()) {
                if (result.next()) {
                    return map(result);
                }
            }
        }
        return null;
    }

    public boolean cancel(long id) throws Exception {
        try (PreparedStatement statement = database.connection().prepareStatement(
                "UPDATE scheduled_mails SET status='cancelled' WHERE id=? AND status='pending'")) {
            statement.setLong(1, id);
            return statement.executeUpdate() > 0;
        }
    }

    public void mark(long id, String status) throws Exception {
        try (PreparedStatement statement = database.connection().prepareStatement(
                "UPDATE scheduled_mails SET status=? WHERE id=?")) {
            statement.setString(1, status);
            statement.setLong(2, id);
            statement.executeUpdate();
        }
    }

    private List<ScheduledMail> list(String sql) throws Exception {
        List<ScheduledMail> mails = new ArrayList<>();
        try (PreparedStatement statement = database.connection().prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                mails.add(map(result));
            }
        }
        return mails;
    }

    private ScheduledMail map(ResultSet result) throws Exception {
        ScheduledMail mail = new ScheduledMail();
        mail.id = result.getLong("id");
        String owner = result.getString("owner_uuid");
        mail.ownerUuid = owner == null || owner.isBlank() ? null : UUID.fromString(owner);
        mail.ownerName = result.getString("owner_name");
        mail.snapshot = result.getString("snapshot");
        mail.sendAt = result.getLong("send_at");
        mail.status = result.getString("status");
        return mail;
    }
}
