package net.tmail.service;

import net.tmail.config.PluginSettings;
import net.tmail.model.MailDraft;
import net.tmail.storage.Database;
import net.tmail.storage.DraftRepository;
import net.tmail.storage.ItemCodec;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public final class DraftService {
    private final Database database;
    private final DraftRepository drafts;
    private final PluginSettings settings;

    public DraftService(Database database, DraftRepository drafts, PluginSettings settings) {
        this.database = database;
        this.drafts = drafts;
        this.settings = settings;
    }

    public MailDraft fresh(UUID player) {
        MailDraft draft = new MailDraft();
        draft.playerUuid = player;
        draft.title = settings.defaultTitle();
        draft.icon = settings.defaultIcon();
        draft.body = "";
        draft.items = emptySlots();
        draft.updatedAt = System.currentTimeMillis();
        return draft;
    }

    public CompletableFuture<DraftOpen> open(UUID player, boolean refresh, boolean bypassExpiry) {
        return database.supply(() -> {
            MailDraft draft = drafts.find(player);
            if (draft == null) {
                draft = fresh(player);
                drafts.save(draft);
                return new DraftOpen(draft, List.of(), false);
            }
            normalize(draft);
            boolean expired = !bypassExpiry && expired(draft);
            List<ItemStack> returned = new ArrayList<>();
            if (expired) {
                returned.addAll(attachments(draft));
                draft = fresh(player);
                drafts.save(draft);
                return new DraftOpen(draft, returned, true);
            }
            if (refresh) {
                draft.updatedAt = System.currentTimeMillis();
                drafts.save(draft);
            }
            return new DraftOpen(draft, List.of(), false);
        });
    }

    public CompletableFuture<MailDraft> load(UUID player) {
        return database.supply(() -> {
            MailDraft draft = drafts.find(player);
            if (draft == null) {
                draft = fresh(player);
                drafts.save(draft);
            }
            normalize(draft);
            return draft;
        });
    }

    public CompletableFuture<Void> save(MailDraft draft) {
        return database.run(() -> {
            draft.updatedAt = System.currentTimeMillis();
            normalize(draft);
            drafts.save(draft);
        });
    }

    public CompletableFuture<List<ItemStack>> reset(UUID player) {
        return database.supply(() -> {
            MailDraft draft = drafts.find(player);
            List<ItemStack> returned = draft == null ? new ArrayList<>() : attachments(draft);
            drafts.save(fresh(player));
            return returned;
        });
    }

    public CompletableFuture<MailDraft> expireIfNeeded(UUID player, boolean bypassExpiry) {
        return database.supply(() -> {
            MailDraft draft = drafts.find(player);
            if (draft == null || bypassExpiry || !expired(draft)) {
                return null;
            }
            return draft;
        });
    }

    public CompletableFuture<Void> storePending(UUID player, List<ItemStack> items) {
        return database.run(() -> drafts.addPendingReturn(player, ItemCodec.encode(items)));
    }

    public CompletableFuture<List<ItemStack>> takePending(UUID player) {
        return database.supply(() -> {
            List<ItemStack> items = new ArrayList<>();
            for (byte[] data : drafts.takePendingReturns(player)) {
                items.addAll(ItemCodec.decode(data));
            }
            return items;
        });
    }

    public boolean expired(MailDraft draft) {
        long limit = settings.draftHours() * 3_600_000L;
        return System.currentTimeMillis() - draft.updatedAt > limit;
    }

    public List<ItemStack> attachments(MailDraft draft) {
        List<ItemStack> items = new ArrayList<>();
        if (draft.items == null) {
            return items;
        }
        for (ItemStack item : draft.items) {
            if (item != null && !item.getType().isAir() && item.getAmount() > 0) {
                items.add(item.clone());
            }
        }
        return items;
    }

    private void normalize(MailDraft draft) {
        if (draft.items == null) {
            draft.items = emptySlots();
        }
        while (draft.items.size() < settings.attachmentSlots()) {
            draft.items.add(null);
        }
        if (draft.title == null || draft.title.isBlank()) {
            draft.title = settings.defaultTitle();
        }
        if (draft.icon == null || draft.icon.isBlank()) {
            draft.icon = settings.defaultIcon();
        }
        if (draft.body == null) {
            draft.body = "";
        }
    }

    private List<ItemStack> emptySlots() {
        List<ItemStack> items = new ArrayList<>();
        for (int i = 0; i < settings.attachmentSlots(); i++) {
            items.add(null);
        }
        return items;
    }

    public record DraftOpen(MailDraft draft, List<ItemStack> returned, boolean expired) {
    }
}
