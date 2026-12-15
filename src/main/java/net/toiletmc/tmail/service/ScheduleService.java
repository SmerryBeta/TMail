package net.toiletmc.tmail.service;

import net.toiletmc.tmail.model.MailDraft;
import net.toiletmc.tmail.model.ScheduledMail;
import net.toiletmc.tmail.storage.Database;
import net.toiletmc.tmail.storage.ItemCodec;
import net.toiletmc.tmail.storage.ScheduleRepository;
import org.bukkit.inventory.ItemStack;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public final class ScheduleService {
    private final Database database;
    private final ScheduleRepository schedules;

    public ScheduleService(Database database, ScheduleRepository schedules) {
        this.database = database;
        this.schedules = schedules;
    }

    public CompletableFuture<Long> create(UUID owner, String ownerName, MailDraft draft, long sendAt, boolean system) {
        return database.supply(() -> {
            ScheduledMail mail = new ScheduledMail();
            mail.ownerUuid = owner;
            mail.ownerName = ownerName;
            mail.snapshot = encode(draft, system);
            mail.sendAt = sendAt;
            mail.status = "pending";
            return schedules.insert(mail);
        });
    }

    public CompletableFuture<Long> createSnapshot(UUID owner, String ownerName, String snapshot, long sendAt) {
        return database.supply(() -> {
            ScheduledMail mail = new ScheduledMail();
            mail.ownerUuid = owner;
            mail.ownerName = ownerName;
            mail.snapshot = snapshot;
            mail.sendAt = sendAt;
            mail.status = "pending";
            return schedules.insert(mail);
        });
    }

    public CompletableFuture<List<ScheduledMail>> pending() {
        return database.supply(schedules::pending);
    }

    public CompletableFuture<List<ScheduledMail>> due(long now) {
        return database.supply(() -> schedules.due(now));
    }

    public CompletableFuture<Boolean> cancel(long id) {
        return database.supply(() -> schedules.cancel(id));
    }

    public CompletableFuture<Void> mark(long id, String status) {
        return database.run(() -> schedules.mark(id, status));
    }

    public String encode(MailDraft draft, boolean system) {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("owner", draft.playerUuid == null ? "" : draft.playerUuid.toString());
        values.put("receiver", draft.receiverUuid == null ? "" : draft.receiverUuid.toString());
        values.put("receiverName", nullToEmpty(draft.receiverName));
        values.put("title", nullToEmpty(draft.title));
        values.put("icon", nullToEmpty(draft.icon));
        values.put("body", nullToEmpty(draft.body));
        values.put("signature", nullToEmpty(draft.signature));
        values.put("expireDays", draft.expireDays == null ? "" : String.valueOf(draft.expireDays));
        values.put("scope", nullToEmpty(draft.broadcastScope));
        values.put("system", system ? "1" : "0");
        List<ItemStack> items = new ArrayList<>();
        if (draft.items != null) {
            for (ItemStack item : draft.items) {
                if (item != null && !item.getType().isAir()) {
                    items.add(item);
                }
            }
        }
        values.put("items", ItemCodec.toBase64(items));
        StringBuilder builder = new StringBuilder();
        for (Map.Entry<String, String> entry : values.entrySet()) {
            builder.append(entry.getKey()).append('=')
                    .append(Base64.getEncoder().encodeToString(entry.getValue().getBytes(StandardCharsets.UTF_8)))
                    .append('\n');
        }
        return builder.toString();
    }

    public Map<String, String> decode(String snapshot) {
        Map<String, String> values = new LinkedHashMap<>();
        if (snapshot == null) {
            return values;
        }
        for (String line : snapshot.split("\n")) {
            int index = line.indexOf('=');
            if (index <= 0) {
                continue;
            }
            String key = line.substring(0, index);
            String raw = line.substring(index + 1);
            values.put(key, new String(Base64.getDecoder().decode(raw), StandardCharsets.UTF_8));
        }
        return values;
    }

    public MailDraft draftFrom(Map<String, String> values) {
        MailDraft draft = new MailDraft();
        if (!values.getOrDefault("owner", "").isBlank()) {
            draft.playerUuid = UUID.fromString(values.get("owner"));
        }
        if (!values.getOrDefault("receiver", "").isBlank()) {
            draft.receiverUuid = UUID.fromString(values.get("receiver"));
        }
        draft.receiverName = values.getOrDefault("receiverName", "");
        draft.title = values.getOrDefault("title", "");
        draft.icon = values.getOrDefault("icon", "BOOK");
        draft.body = values.getOrDefault("body", "");
        draft.signature = values.getOrDefault("signature", "");
        String expire = values.getOrDefault("expireDays", "");
        draft.expireDays = expire.isBlank() ? null : Integer.parseInt(expire);
        draft.broadcastScope = values.getOrDefault("scope", "");
        draft.items = ItemCodec.fromBase64(values.getOrDefault("items", ""));
        return draft;
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
