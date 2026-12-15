package net.toiletmc.tmail.storage;

import net.toiletmc.tmail.model.MailRecord;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class MailRepository {
    private final Database database;

    public MailRepository(Database database) {
        this.database = database;
    }

    public long insert(MailRecord mail) throws Exception {
        try (PreparedStatement statement = database.connection().prepareStatement("""
                INSERT INTO mails(sender_uuid, sender_name, operator_uuid, operator_name, display_name, reply_uuid, allow_reply,
                  recipient_uuid, recipient_name, title, icon, body, created_at, read_flag, items, claimed, expire_at, expiry_done,
                  system_mail, hidden_sender)
                VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
                """, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, str(mail.senderUuid));
            statement.setString(2, mail.senderName);
            statement.setString(3, str(mail.operatorUuid));
            statement.setString(4, mail.operatorName);
            statement.setString(5, mail.displayName);
            statement.setString(6, str(mail.replyUuid));
            statement.setInt(7, mail.allowReply ? 1 : 0);
            statement.setString(8, mail.recipientUuid.toString());
            statement.setString(9, mail.recipientName);
            statement.setString(10, mail.title);
            statement.setString(11, mail.icon);
            statement.setString(12, mail.body);
            statement.setLong(13, mail.createdAt);
            statement.setInt(14, mail.read ? 1 : 0);
            statement.setBytes(15, mail.items == null ? new byte[0] : mail.items);
            statement.setInt(16, mail.claimed);
            statement.setLong(17, mail.expireAt);
            statement.setInt(18, mail.expiryDone ? 1 : 0);
            statement.setInt(19, mail.systemMail ? 1 : 0);
            statement.setInt(20, mail.hiddenSender ? 1 : 0);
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

    public MailRecord find(long id) throws Exception {
        try (PreparedStatement statement = database.connection().prepareStatement("SELECT * FROM mails WHERE id=?")) {
            statement.setLong(1, id);
            try (ResultSet result = statement.executeQuery()) {
                if (result.next()) {
                    return map(result);
                }
            }
        }
        return null;
    }

    public List<MailRecord> inbox(UUID recipient, boolean unreadOnly) throws Exception {
        return inbox(recipient, unreadOnly ? 1 : 0);
    }

    /** filterMode: 0=all, 1=unread, 2=read */
    public List<MailRecord> inbox(UUID recipient, int filterMode) throws Exception {
        String sql = switch (filterMode) {
            case 1 -> "SELECT * FROM mails WHERE recipient_uuid=? AND read_flag=0 ORDER BY created_at DESC";
            case 2 -> "SELECT * FROM mails WHERE recipient_uuid=? AND read_flag=1 ORDER BY created_at DESC";
            default -> "SELECT * FROM mails WHERE recipient_uuid=? ORDER BY created_at DESC";
        };
        return query(sql, recipient.toString());
    }

    public List<MailRecord> sent(UUID sender) throws Exception {
        return query("SELECT * FROM mails WHERE sender_uuid=? AND hidden_sender=0 ORDER BY created_at DESC", sender.toString());
    }

    public List<MailRecord> systemOutbox() throws Exception {
        List<MailRecord> mails = new ArrayList<>();
        try (PreparedStatement statement = database.connection().prepareStatement(
                "SELECT * FROM mails WHERE system_mail=1 ORDER BY created_at DESC");
             ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                mails.add(map(result));
            }
        }
        return mails;
    }

    public int countInbox(UUID recipient) throws Exception {
        try (PreparedStatement statement = database.connection().prepareStatement(
                "SELECT COUNT(*) FROM mails WHERE recipient_uuid=?")) {
            statement.setString(1, recipient.toString());
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? result.getInt(1) : 0;
            }
        }
    }

    public int unreadCount(UUID recipient) throws Exception {
        try (PreparedStatement statement = database.connection().prepareStatement(
                "SELECT COUNT(*) FROM mails WHERE recipient_uuid=? AND read_flag=0")) {
            statement.setString(1, recipient.toString());
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? result.getInt(1) : 0;
            }
        }
    }

    public void markRead(long id) throws Exception {
        try (PreparedStatement statement = database.connection().prepareStatement("UPDATE mails SET read_flag=1 WHERE id=?")) {
            statement.setLong(1, id);
            statement.executeUpdate();
        }
    }

    public void markAllRead(UUID recipient) throws Exception {
        try (PreparedStatement statement = database.connection().prepareStatement(
                "UPDATE mails SET read_flag=1 WHERE recipient_uuid=?")) {
            statement.setString(1, recipient.toString());
            statement.executeUpdate();
        }
    }

    public void updateItems(long id, byte[] items, int claimed) throws Exception {
        try (PreparedStatement statement = database.connection().prepareStatement(
                "UPDATE mails SET items=?, claimed=? WHERE id=?")) {
            statement.setBytes(1, items == null ? new byte[0] : items);
            statement.setInt(2, claimed);
            statement.setLong(3, id);
            statement.executeUpdate();
        }
    }

    public void delete(long id) throws Exception {
        try (PreparedStatement statement = database.connection().prepareStatement("DELETE FROM mails WHERE id=?")) {
            statement.setLong(1, id);
            statement.executeUpdate();
        }
    }

    public void hideSender(long id) throws Exception {
        try (PreparedStatement statement = database.connection().prepareStatement(
                "UPDATE mails SET hidden_sender=1 WHERE id=?")) {
            statement.setLong(1, id);
            statement.executeUpdate();
        }
    }

    public List<MailRecord> expiredCandidates(long now) throws Exception {
        List<MailRecord> mails = new ArrayList<>();
        try (PreparedStatement statement = database.connection().prepareStatement(
                "SELECT * FROM mails WHERE expire_at>0 AND expire_at<=? AND expiry_done=0 AND claimed=0")) {
            statement.setLong(1, now);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    mails.add(map(result));
                }
            }
        }
        return mails;
    }

    public void markExpired(long id) throws Exception {
        try (PreparedStatement statement = database.connection().prepareStatement(
                "UPDATE mails SET items=?, claimed=3, expiry_done=1 WHERE id=?")) {
            statement.setBytes(1, new byte[0]);
            statement.setLong(2, id);
            statement.executeUpdate();
        }
    }

    private List<MailRecord> query(String sql, String uuid) throws Exception {
        List<MailRecord> mails = new ArrayList<>();
        try (PreparedStatement statement = database.connection().prepareStatement(sql)) {
            statement.setString(1, uuid);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    mails.add(map(result));
                }
            }
        }
        return mails;
    }

    private MailRecord map(ResultSet result) throws Exception {
        MailRecord mail = new MailRecord();
        mail.id = result.getLong("id");
        mail.senderUuid = uuid(result.getString("sender_uuid"));
        mail.senderName = result.getString("sender_name");
        mail.operatorUuid = uuid(result.getString("operator_uuid"));
        mail.operatorName = result.getString("operator_name");
        mail.displayName = result.getString("display_name");
        mail.replyUuid = uuid(result.getString("reply_uuid"));
        mail.allowReply = result.getInt("allow_reply") == 1;
        mail.recipientUuid = uuid(result.getString("recipient_uuid"));
        mail.recipientName = result.getString("recipient_name");
        mail.title = result.getString("title");
        mail.icon = result.getString("icon");
        mail.body = result.getString("body");
        mail.createdAt = result.getLong("created_at");
        mail.read = result.getInt("read_flag") == 1;
        mail.items = result.getBytes("items");
        mail.claimed = result.getInt("claimed");
        mail.expireAt = result.getLong("expire_at");
        mail.expiryDone = result.getInt("expiry_done") == 1;
        mail.systemMail = result.getInt("system_mail") == 1;
        mail.hiddenSender = result.getInt("hidden_sender") == 1;
        return mail;
    }

    private static String str(UUID uuid) {
        return uuid == null ? null : uuid.toString();
    }

    private static UUID uuid(String value) {
        return value == null || value.isBlank() ? null : UUID.fromString(value);
    }
}
