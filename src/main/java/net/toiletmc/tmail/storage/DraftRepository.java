package net.toiletmc.tmail.storage;

import net.toiletmc.tmail.model.MailDraft;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Types;
import java.util.ArrayList;
import java.util.UUID;

public final class DraftRepository {
    private final Database database;
    private final int slotCount;

    public DraftRepository(Database database, int slotCount) {
        this.database = database;
        this.slotCount = Math.max(1, slotCount);
    }

    public MailDraft find(UUID player) throws Exception {
        try (PreparedStatement statement = database.connection().prepareStatement("SELECT * FROM drafts WHERE player_uuid=?")) {
            statement.setString(1, player.toString());
            try (ResultSet result = statement.executeQuery()) {
                if (result.next()) {
                    return map(result);
                }
            }
        }
        return null;
    }

    public void save(MailDraft draft) throws Exception {
        try (PreparedStatement statement = database.connection().prepareStatement("""
                INSERT INTO drafts(player_uuid, receiver_uuid, receiver_name, title, icon, body, items, signature, expire_days, broadcast_scope, schedule_at, updated_at)
                VALUES(?,?,?,?,?,?,?,?,?,?,?,?)
                ON CONFLICT(player_uuid) DO UPDATE SET
                  receiver_uuid=excluded.receiver_uuid,
                  receiver_name=excluded.receiver_name,
                  title=excluded.title,
                  icon=excluded.icon,
                  body=excluded.body,
                  items=excluded.items,
                  signature=excluded.signature,
                  expire_days=excluded.expire_days,
                  broadcast_scope=excluded.broadcast_scope,
                  schedule_at=excluded.schedule_at,
                  updated_at=excluded.updated_at
                """)) {
            statement.setString(1, draft.playerUuid.toString());
            statement.setString(2, draft.receiverUuid == null ? null : draft.receiverUuid.toString());
            statement.setString(3, draft.receiverName);
            statement.setString(4, draft.title);
            statement.setString(5, draft.icon);
            statement.setString(6, draft.body);
            statement.setBytes(7, ItemCodec.encodeSlots(draft.items));
            statement.setString(8, draft.signature);
            if (draft.expireDays == null) {
                statement.setNull(9, Types.INTEGER);
            } else {
                statement.setInt(9, draft.expireDays);
            }
            statement.setString(10, draft.broadcastScope);
            if (draft.scheduleAt == null) {
                statement.setNull(11, Types.INTEGER);
            } else {
                statement.setLong(11, draft.scheduleAt);
            }
            statement.setLong(12, draft.updatedAt);
            statement.executeUpdate();
        }
    }

    public void delete(UUID player) throws Exception {
        try (PreparedStatement statement = database.connection().prepareStatement("DELETE FROM drafts WHERE player_uuid=?")) {
            statement.setString(1, player.toString());
            statement.executeUpdate();
        }
    }

    public void addPendingReturn(UUID player, byte[] items) throws Exception {
        if (items == null || items.length == 0) {
            return;
        }
        try (PreparedStatement statement = database.connection().prepareStatement(
                "INSERT INTO pending_returns(player_uuid, items) VALUES(?,?)")) {
            statement.setString(1, player.toString());
            statement.setBytes(2, items);
            statement.executeUpdate();
        }
    }

    public java.util.List<byte[]> takePendingReturns(UUID player) throws Exception {
        java.util.List<byte[]> items = new ArrayList<>();
        try (PreparedStatement statement = database.connection().prepareStatement(
                "SELECT id, items FROM pending_returns WHERE player_uuid=?")) {
            statement.setString(1, player.toString());
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    items.add(result.getBytes("items"));
                }
            }
        }
        try (PreparedStatement statement = database.connection().prepareStatement(
                "DELETE FROM pending_returns WHERE player_uuid=?")) {
            statement.setString(1, player.toString());
            statement.executeUpdate();
        }
        return items;
    }

    private MailDraft map(ResultSet result) throws Exception {
        MailDraft draft = new MailDraft();
        draft.playerUuid = UUID.fromString(result.getString("player_uuid"));
        String receiver = result.getString("receiver_uuid");
        draft.receiverUuid = receiver == null || receiver.isBlank() ? null : UUID.fromString(receiver);
        draft.receiverName = result.getString("receiver_name");
        draft.title = result.getString("title");
        draft.icon = result.getString("icon");
        draft.body = result.getString("body");
        draft.items = ItemCodec.decodeSlots(result.getBytes("items"), slotCount);
        draft.signature = result.getString("signature");
        int expire = result.getInt("expire_days");
        draft.expireDays = result.wasNull() ? null : expire;
        draft.broadcastScope = result.getString("broadcast_scope");
        long schedule = result.getLong("schedule_at");
        draft.scheduleAt = result.wasNull() ? null : schedule;
        draft.updatedAt = result.getLong("updated_at");
        return draft;
    }
}
