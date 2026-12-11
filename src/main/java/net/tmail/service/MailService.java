package net.tmail.service;

import net.tmail.TMailPlugin;
import net.tmail.api.AttachmentView;
import net.tmail.api.MailView;
import net.tmail.api.SendResult;
import net.tmail.config.PluginSettings;
import net.tmail.event.MailBroadcastEvent;
import net.tmail.event.MailClaimEvent;
import net.tmail.event.MailDeleteEvent;
import net.tmail.event.MailExpireEvent;
import net.tmail.event.MailPreSendEvent;
import net.tmail.event.MailReadEvent;
import net.tmail.event.MailReceiveEvent;
import net.tmail.event.MailSendEvent;
import net.tmail.model.MailDraft;
import net.tmail.model.MailRecord;
import net.tmail.model.MailTemplate;
import net.tmail.model.PlayerRecord;
import net.tmail.model.ScheduledMail;
import net.tmail.model.SendRequest;
import net.tmail.storage.ItemCodec;
import net.tmail.storage.MailRepository;
import net.tmail.storage.PlayerRepository;
import net.tmail.storage.SendStatsRepository;
import net.tmail.util.Text;
import net.tmail.util.TimeFormat;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

public final class MailService {
    public static final UUID CONSOLE_ID = new UUID(0L, 0L);

    private final TMailPlugin plugin;
    private final PluginSettings settings;
    private final MailRepository mails;
    private final PlayerRepository players;
    private final SendStatsRepository stats;
    private final RecipientSearch search;
    private final DraftService drafts;
    private final TemplateService templates;
    private final ScheduleService schedules;
    private final Map<UUID, Long> cooldowns = new ConcurrentHashMap<>();

    public MailService(TMailPlugin plugin, PluginSettings settings, MailRepository mails, PlayerRepository players,
                       SendStatsRepository stats, RecipientSearch search, DraftService drafts, TemplateService templates,
                       ScheduleService schedules) {
        this.plugin = plugin;
        this.settings = settings;
        this.mails = mails;
        this.players = players;
        this.stats = stats;
        this.search = search;
        this.drafts = drafts;
        this.templates = templates;
        this.schedules = schedules;
    }

    public CompletableFuture<SendResult> send(SendRequest request, Player actor, boolean bypassCooldown, boolean bypassLimit,
                                              boolean checkOfflinePermission) {
        CompletableFuture<SendResult> future = new CompletableFuture<>();
        String validation = validateContent(request);
        if (validation != null) {
            future.complete(SendResult.fail(validation));
            return future;
        }
        if (actor != null && !bypassCooldown && onCooldown(actor.getUniqueId())) {
            future.complete(SendResult.fail("cooldown"));
            return future;
        }
        for (ItemStack item : request.attachments) {
            if (blocked(item)) {
                future.complete(SendResult.fail("blacklist"));
                return future;
            }
        }
        plugin.database().supply(() -> prepare(request, bypassLimit)).thenAccept(prepared -> plugin.sync(() -> {
            if (!prepared.success) {
                future.complete(SendResult.fail(prepared.error));
                return;
            }
            if (checkOfflinePermission && actor != null && !request.systemMail) {
                for (PlayerRecord recipient : prepared.recipients) {
                    if (Bukkit.getPlayer(recipient.uuid) == null && !actor.hasPermission("tmail.send.offline")) {
                        future.complete(SendResult.fail("offline"));
                        return;
                    }
                }
            }
            List<UUID> recipientIds = new ArrayList<>();
            for (PlayerRecord recipient : prepared.recipients) {
                recipientIds.add(recipient.uuid);
            }
            MailPreSendEvent pre = new MailPreSendEvent(request.senderUuid, recipientIds, request.title, request.body,
                    cloneItems(request.attachments), request.signature);
            Bukkit.getPluginManager().callEvent(pre);
            if (pre.isCancelled()) {
                future.complete(SendResult.fail("cancelled"));
                return;
            }
            request.title = pre.getTitle();
            request.body = pre.getBody();
            request.attachments = cloneItems(pre.getAttachments());
            request.signature = pre.getSignature();
            request.recipients = new ArrayList<>(pre.getRecipients());
            if (request.broadcast) {
                MailBroadcastEvent broadcast = new MailBroadcastEvent(request.signature, request.title, request.body);
                Bukkit.getPluginManager().callEvent(broadcast);
                if (broadcast.isCancelled()) {
                    future.complete(SendResult.fail("cancelled"));
                    return;
                }
                request.signature = broadcast.getSignature();
                request.title = broadcast.getTitle();
                request.body = broadcast.getContent();
            }
            String after = validateContent(request);
            if (after != null) {
                future.complete(SendResult.fail(after));
                return;
            }
            plugin.database().supply(() -> insertPrepared(request, bypassLimit)).thenAccept(inserted -> plugin.sync(() -> {
                if (!inserted.success) {
                    future.complete(SendResult.fail(inserted.error));
                    return;
                }
                if (actor != null) {
                    cooldowns.put(actor.getUniqueId(), System.currentTimeMillis());
                }
                for (InsertedMail mail : inserted.mails) {
                    Bukkit.getPluginManager().callEvent(new MailSendEvent(mail.id, request.senderUuid, mail.recipient));
                    Bukkit.getPluginManager().callEvent(new MailReceiveEvent(mail.id, mail.recipient));
                    Player online = Bukkit.getPlayer(mail.recipient);
                    if (online != null) {
                        plugin.notifyNewMail(online);
                    }
                }
                future.complete(SendResult.ok("sent", inserted.mails.size(), inserted.mails.isEmpty() ? -1 : inserted.mails.get(0).id));
            })).exceptionally(ex -> {
                future.complete(SendResult.fail(message(ex)));
                return null;
            });
        })).exceptionally(ex -> {
            future.complete(SendResult.fail(message(ex)));
            return null;
        });
        return future;
    }

    public CompletableFuture<List<MailRecord>> inbox(UUID player, boolean unreadOnly) {
        return plugin.database().supply(() -> mails.inbox(player, unreadOnly));
    }

    public CompletableFuture<List<MailRecord>> sent(UUID player) {
        return plugin.database().supply(() -> mails.sent(player));
    }

    public CompletableFuture<List<MailRecord>> systemOutbox() {
        return plugin.database().supply(mails::systemOutbox);
    }

    public CompletableFuture<MailRecord> find(long id) {
        return plugin.database().supply(() -> mails.find(id));
    }

    public CompletableFuture<Integer> unread(UUID player) {
        return plugin.database().supply(() -> mails.unreadCount(player));
    }

    public CompletableFuture<Void> markRead(long id, UUID reader) {
        return plugin.database().run(() -> mails.markRead(id)).thenRun(() -> plugin.sync(() ->
                Bukkit.getPluginManager().callEvent(new MailReadEvent(id, reader))));
    }

    public CompletableFuture<Void> markAllRead(UUID player) {
        return plugin.database().supply(() -> {
            List<MailRecord> unread = mails.inbox(player, true);
            mails.markAllRead(player);
            return unread;
        }).thenAccept(unread -> plugin.sync(() -> {
            for (MailRecord mail : unread) {
                Bukkit.getPluginManager().callEvent(new MailReadEvent(mail.id, player));
            }
        }));
    }

    public void claim(Player player, long id, boolean inspect, Consumer<String> done) {
        if (inspect) {
            done.accept("inspect");
            return;
        }
        find(id).thenAccept(mail -> plugin.sync(() -> {
            if (mail == null || !player.getUniqueId().equals(mail.recipientUuid)) {
                done.accept("missing");
                return;
            }
            if (expired(mail)) {
                done.accept("expired");
                return;
            }
            List<ItemStack> items = ItemCodec.decode(mail.items);
            if (items.isEmpty() || mail.claimed != 0) {
                done.accept("none");
                return;
            }
            MailClaimEvent event = new MailClaimEvent(id, player.getUniqueId());
            Bukkit.getPluginManager().callEvent(event);
            if (event.isCancelled()) {
                done.accept("cancelled");
                return;
            }
            List<ItemStack> remaining = new ArrayList<>();
            boolean partial = false;
            for (ItemStack item : items) {
                int space = spaceFor(player.getInventory(), item);
                if (space <= 0) {
                    remaining.add(item);
                    partial = true;
                    continue;
                }
                int give = Math.min(space, item.getAmount());
                ItemStack portion = item.clone();
                portion.setAmount(give);
                player.getInventory().addItem(portion);
                if (give < item.getAmount()) {
                    ItemStack left = item.clone();
                    left.setAmount(item.getAmount() - give);
                    remaining.add(left);
                    partial = true;
                }
            }
            int claimed = remaining.isEmpty() ? 1 : 0;
            byte[] encoded = ItemCodec.encode(remaining);
            boolean incomplete = partial;
            plugin.database().run(() -> mails.updateItems(id, encoded, claimed)).thenRun(() -> plugin.sync(() ->
                    done.accept(incomplete ? "partial" : "claimed")));
        })).exceptionally(ex -> {
            plugin.sync(() -> done.accept("missing"));
            return null;
        });
    }

    public void claimAll(Player player, Consumer<String> done) {
        inbox(player.getUniqueId(), false).thenAccept(list -> plugin.sync(() -> {
            List<MailRecord> claimable = new ArrayList<>();
            for (MailRecord mail : list) {
                if (mail.claimed == 0 && mail.hasItems() && !expired(mail)) {
                    claimable.add(mail);
                }
            }
            claimNext(player, claimable, 0, false, done);
        }));
    }

    public void delete(Player player, long id, Consumer<String> done) {
        find(id).thenAccept(mail -> plugin.sync(() -> {
            if (mail == null) {
                done.accept("missing");
                return;
            }
            boolean recipient = player.getUniqueId().equals(mail.recipientUuid);
            boolean sender = player.getUniqueId().equals(mail.senderUuid) || player.getUniqueId().equals(mail.operatorUuid);
            if (!recipient && !sender) {
                done.accept("missing");
                return;
            }
            if (recipient && mail.claimed == 0 && mail.hasItems() && !expired(mail)) {
                done.accept("attachments");
                return;
            }
            MailDeleteEvent event = new MailDeleteEvent(id, player.getUniqueId());
            Bukkit.getPluginManager().callEvent(event);
            if (event.isCancelled()) {
                done.accept("cancelled");
                return;
            }
            if (recipient) {
                plugin.database().run(() -> mails.delete(id)).thenRun(() -> plugin.sync(() -> done.accept("deleted")));
            } else {
                plugin.database().run(() -> mails.hideSender(id)).thenRun(() -> plugin.sync(() -> done.accept("deleted")));
            }
        }));
    }

    public CompletableFuture<SendResult> reply(Player player, long id, String content) {
        CompletableFuture<SendResult> future = new CompletableFuture<>();
        find(id).thenAccept(mail -> plugin.sync(() -> {
            if (mail == null || !player.getUniqueId().equals(mail.recipientUuid)) {
                future.complete(SendResult.fail("missing"));
                return;
            }
            if (!mail.allowReply || mail.replyUuid == null) {
                future.complete(SendResult.fail("reply-denied"));
                return;
            }
            SendRequest request = new SendRequest();
            request.senderUuid = player.getUniqueId();
            request.senderName = player.getName();
            request.operatorUuid = player.getUniqueId();
            request.operatorName = player.getName();
            request.signature = player.getName();
            request.recipients.add(mail.replyUuid);
            request.title = "回复: " + mail.title;
            request.body = content;
            request.icon = settings.defaultIcon();
            request.allowReply = true;
            request.replyUuid = player.getUniqueId();
            send(request, player, player.hasPermission("tmail.admin.bypass.cooldown"),
                    player.hasPermission("tmail.admin.bypass.limit"), true).thenAccept(future::complete);
        }));
        return future;
    }

    public CompletableFuture<List<PlayerRecord>> resolveScope(String scope) {
        CompletableFuture<List<PlayerRecord>> future = new CompletableFuture<>();
        plugin.database().supply(() -> loadScope(scope)).thenAccept(records -> plugin.sync(() -> {
            if (scope != null && scope.equalsIgnoreCase("@online")) {
                records.removeIf(record -> Bukkit.getPlayer(record.uuid) == null);
            }
            records.removeIf(record -> record.superseded() || settings.blacklistedName(record.name));
            future.complete(records);
        })).exceptionally(ex -> {
            future.completeExceptionally(ex);
            return null;
        });
        return future;
    }

    public CompletableFuture<SendResult> sendTemplate(String name, String target, Map<String, String> variables, UUID operator, String operatorName) {
        CompletableFuture<SendResult> future = new CompletableFuture<>();
        MailTemplate template = templates.load(name);
        if (template == null) {
            future.complete(SendResult.fail("template-missing"));
            return future;
        }
        TemplateService.ApplyResult applied = templates.apply(template, variables);
        if (!applied.success()) {
            future.complete(SendResult.fail("variable:" + applied.missing()));
            return future;
        }
        if (target != null && (target.startsWith("@") || target.contains(","))) {
            resolveScope(target).thenAccept(recipients -> {
                SendRequest request = templateRequest(applied, template, operator, operatorName);
                for (PlayerRecord recipient : recipients) {
                    request.recipients.add(recipient.uuid);
                }
                request.broadcast = true;
                if (request.recipients.isEmpty()) {
                    future.complete(SendResult.fail("no-target"));
                    return;
                }
                send(request, null, true, true, false).thenAccept(future::complete);
            });
            return future;
        }
        search.resolve(target).thenAccept(record -> plugin.sync(() -> {
            if (record == null) {
                future.complete(SendResult.fail("missing-player"));
                return;
            }
            if (record.superseded()) {
                future.complete(SendResult.fail("superseded"));
                return;
            }
            SendRequest request = templateRequest(applied, template, operator, operatorName);
            request.recipients.add(record.uuid);
            send(request, null, true, true, false).thenAccept(future::complete);
        }));
        return future;
    }

    public void dispatchDueSchedules() {
        schedules.due(System.currentTimeMillis()).thenAccept(list -> plugin.sync(() -> {
            for (ScheduledMail scheduled : list) {
                dispatchSchedule(scheduled);
            }
        }));
    }

    public void processExpiry() {
        plugin.database().supply(() -> mails.expiredCandidates(System.currentTimeMillis())).thenAccept(list -> {
            for (MailRecord mail : list) {
                expireOne(mail);
            }
        });
    }

    public MailView toView(MailRecord mail) {
        List<AttachmentView> attachments = new ArrayList<>();
        for (ItemStack item : ItemCodec.decode(mail.items)) {
            String display = item.getType().name();
            if (item.hasItemMeta() && item.getItemMeta().hasDisplayName()) {
                display = Text.plain(item.getItemMeta().displayName());
            }
            attachments.add(new AttachmentView(item.getType().name(), item.getAmount(), display));
        }
        return new MailView(mail.id, mail.senderUuid, mail.displayName, mail.recipientUuid, mail.recipientName, mail.title,
                mail.body, mail.icon, mail.createdAt, mail.read, mail.claimed != 0, mail.systemMail, mail.allowReply, attachments);
    }

    public boolean blocked(ItemStack item) {
        if (item == null || item.getType().isAir()) {
            return false;
        }
        if (settings.materialBlacklisted(item.getType().name())) {
            return true;
        }
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return false;
        }
        if (meta.hasDisplayName() && settings.containsBlacklisted(Text.plain(meta.displayName()), settings.blacklistNames())) {
            return true;
        }
        if (meta.hasLore() && meta.lore() != null) {
            for (var line : meta.lore()) {
                if (settings.containsBlacklisted(Text.plain(line), settings.blacklistLore())) {
                    return true;
                }
            }
        }
        return false;
    }

    public boolean expired(MailRecord mail) {
        return mail.expireAt > 0 && System.currentTimeMillis() >= mail.expireAt;
    }

    public boolean hasAttachments(MailRecord mail) {
        return mail != null && mail.hasItems() && !ItemCodec.decode(mail.items).isEmpty();
    }

    public static void give(Player player, List<ItemStack> items) {
        if (player == null || items == null) {
            return;
        }
        for (ItemStack item : items) {
            if (item == null || item.getType().isAir()) {
                continue;
            }
            Map<Integer, ItemStack> leftover = player.getInventory().addItem(item.clone());
            for (ItemStack drop : leftover.values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), drop);
            }
        }
    }

    public int bodyLength(String body) {
        return body == null ? 0 : body.replace("\f", "").replace("\n", "").length();
    }

    private void dispatchSchedule(ScheduledMail scheduled) {
        schedules.mark(scheduled.id, "sending");
        Map<String, String> values = schedules.decode(scheduled.snapshot);
        MailDraft draft = schedules.draftFrom(values);
        boolean system = "1".equals(values.get("system"));
        Runnable sendNow = () -> {
            SendRequest request = new SendRequest();
            request.senderUuid = scheduled.ownerUuid == null ? CONSOLE_ID : scheduled.ownerUuid;
            request.senderName = scheduled.ownerName;
            request.operatorUuid = request.senderUuid;
            request.operatorName = scheduled.ownerName;
            request.signature = draft.signature == null || draft.signature.isBlank()
                    ? (system ? settings.serverSignature() : scheduled.ownerName)
                    : draft.signature;
            request.title = draft.title;
            request.body = draft.body;
            request.icon = draft.icon;
            request.attachments = draft.attachmentCopies();
            request.systemMail = system;
            request.expireDays = draft.expireDays;
            request.broadcast = draft.broadcastScope != null && !draft.broadcastScope.isBlank();
            if (request.broadcast) {
                resolveScope(draft.broadcastScope).thenAccept(recipients -> {
                    for (PlayerRecord recipient : recipients) {
                        request.recipients.add(recipient.uuid);
                    }
                    send(request, null, true, true, false).thenAccept(result ->
                            schedules.mark(scheduled.id, result.success() ? "sent" : "failed"));
                });
            } else if (draft.receiverUuid != null) {
                request.recipients.add(draft.receiverUuid);
                send(request, null, true, true, false).thenAccept(result ->
                        schedules.mark(scheduled.id, result.success() ? "sent" : "failed"));
            } else {
                schedules.mark(scheduled.id, "failed");
            }
        };
        sendNow.run();
    }

    private void expireOne(MailRecord mail) {
        List<ItemStack> items = ItemCodec.decode(mail.items);
        plugin.sync(() -> Bukkit.getPluginManager().callEvent(new MailExpireEvent(mail.id, mail.recipientUuid, mail.senderUuid, items)));
        plugin.database().run(() -> {
            if (!mail.systemMail && mail.senderUuid != null && !CONSOLE_ID.equals(mail.senderUuid) && !items.isEmpty()) {
                PlayerRecord sender = players.find(mail.senderUuid);
                if (sender != null) {
                    MailRecord back = new MailRecord();
                    back.senderUuid = CONSOLE_ID;
                    back.senderName = settings.serverSignature();
                    back.operatorUuid = CONSOLE_ID;
                    back.operatorName = settings.serverSignature();
                    back.displayName = settings.serverSignature();
                    back.allowReply = false;
                    back.recipientUuid = sender.uuid;
                    back.recipientName = sender.name;
                    back.title = "附件已退回";
                    back.icon = "CHEST";
                    back.body = "邮件《" + mail.title + "》的附件已过期并退回。";
                    back.createdAt = System.currentTimeMillis();
                    back.items = ItemCodec.encode(items);
                    back.claimed = 0;
                    back.expireAt = 0;
                    back.systemMail = true;
                    long id = mails.insert(back);
                    plugin.sync(() -> {
                        Bukkit.getPluginManager().callEvent(new MailReceiveEvent(id, sender.uuid));
                        Player onlineSender = Bukkit.getPlayer(sender.uuid);
                        if (onlineSender != null) {
                            plugin.messages().send(onlineSender, "returned-attachments");
                            plugin.notifyNewMail(onlineSender);
                        }
                        Player onlineRecipient = Bukkit.getPlayer(mail.recipientUuid);
                        if (onlineRecipient != null) {
                            plugin.messages().send(onlineRecipient, "expired-claim");
                        }
                    });
                }
            } else if (!items.isEmpty()) {
                plugin.getLogger().info("Expired server mail " + mail.id + " dropped unclaimed attachments for " + mail.recipientName);
            }
            mails.markExpired(mail.id);
        });
    }

    private SendRequest templateRequest(TemplateService.ApplyResult applied, MailTemplate template, UUID operator, String operatorName) {
        SendRequest request = new SendRequest();
        request.senderUuid = operator == null ? CONSOLE_ID : operator;
        request.senderName = operatorName == null ? settings.serverSignature() : operatorName;
        request.operatorUuid = request.senderUuid;
        request.operatorName = request.senderName;
        request.signature = applied.sender() == null || applied.sender().isBlank() ? settings.serverSignature() : applied.sender();
        request.title = applied.title();
        request.body = applied.body();
        request.icon = template.icon;
        request.attachments = cloneItems(template.attachments);
        request.systemMail = true;
        request.expireDays = template.expireDays < 0 ? null : template.expireDays;
        request.apiCall = true;
        return request;
    }

    private Prepared prepare(SendRequest request, boolean bypassLimit) throws Exception {
        Prepared prepared = new Prepared();
        List<PlayerRecord> recipients = new ArrayList<>();
        for (UUID id : request.recipients) {
            PlayerRecord record = players.find(id);
            if (record == null) {
                prepared.success = false;
                prepared.error = "missing-player";
                return prepared;
            }
            recipients.add(record);
        }
        if (recipients.isEmpty()) {
            prepared.success = false;
            prepared.error = "no-target";
            return prepared;
        }
        for (PlayerRecord recipient : recipients) {
            if (recipient.superseded() && BukkitSafeOffline(recipient)) {
                if (!request.broadcast && recipients.size() == 1) {
                    prepared.success = false;
                    prepared.error = "superseded";
                    return prepared;
                }
            }
            if (!settings.allowSelfSend() && request.senderUuid != null && request.senderUuid.equals(recipient.uuid) && !request.systemMail) {
                prepared.success = false;
                prepared.error = "self";
                return prepared;
            }
            if (!bypassLimit && mails.countInbox(recipient.uuid) >= settings.mailboxCapacity() && recipients.size() == 1) {
                prepared.success = false;
                prepared.error = "full";
                return prepared;
            }
        }
        prepared.success = true;
        prepared.recipients = recipients;
        return prepared;
    }

    private boolean BukkitSafeOffline(PlayerRecord recipient) {
        return true;
    }

    private Inserted insertPrepared(SendRequest request, boolean bypassLimit) throws Exception {
        Inserted inserted = new Inserted();
        List<PlayerRecord> recipients = new ArrayList<>();
        for (UUID id : request.recipients) {
            PlayerRecord record = players.find(id);
            if (record == null) {
                continue;
            }
            if (record.superseded()) {
                if (request.recipients.size() == 1 && !request.broadcast) {
                    inserted.success = false;
                    inserted.error = "superseded";
                    return inserted;
                }
                continue;
            }
            if (request.broadcast && settings.blacklistedName(record.name)) {
                continue;
            }
            if (!bypassLimit && mails.countInbox(record.uuid) >= settings.mailboxCapacity()) {
                if (request.recipients.size() == 1 && !request.broadcast) {
                    inserted.success = false;
                    inserted.error = "full";
                    return inserted;
                }
                continue;
            }
            recipients.add(record);
        }
        if (recipients.isEmpty()) {
            inserted.success = false;
            inserted.error = "no-target";
            return inserted;
        }
        String signature = request.signature;
        if (signature == null || signature.isBlank()) {
            signature = request.systemMail ? settings.serverSignature() : request.senderName;
        }
        boolean allowReply = !request.systemMail;
        UUID replyUuid = request.systemMail ? null : request.senderUuid;
        if (request.systemMail) {
            PlayerRecord signed = search.resolveSync(signature);
            if (signed != null && signed.name.equalsIgnoreCase(signature) && !signed.superseded()) {
                allowReply = true;
                replyUuid = signed.uuid;
            } else if (signature.equalsIgnoreCase(request.senderName) && request.senderUuid != null && !CONSOLE_ID.equals(request.senderUuid)) {
                PlayerRecord self = players.find(request.senderUuid);
                if (self != null && signature.equalsIgnoreCase(self.name)) {
                    allowReply = true;
                    replyUuid = self.uuid;
                }
            }
            if (signature.equalsIgnoreCase(settings.serverSignature()) || isPresetVirtual(signature)) {
                if (signed == null || !signed.name.equalsIgnoreCase(signature)) {
                    allowReply = false;
                    replyUuid = null;
                }
            }
        }
        if (request.replyUuid != null && !request.systemMail) {
            replyUuid = request.replyUuid;
            allowReply = request.allowReply;
        }
        int expireDays = request.expireDays == null ? settings.attachmentExpireDays() : request.expireDays;
        long expireAt = expireDays <= 0 ? 0 : System.currentTimeMillis() + expireDays * 86_400_000L;
        byte[] items = ItemCodec.encode(request.attachments);
        boolean hasItems = items.length > 0;
        long now = System.currentTimeMillis();
        for (PlayerRecord recipient : recipients) {
            MailRecord mail = new MailRecord();
            mail.senderUuid = request.senderUuid;
            mail.senderName = request.senderName;
            mail.operatorUuid = request.operatorUuid;
            mail.operatorName = request.operatorName;
            mail.displayName = signature;
            mail.replyUuid = replyUuid;
            mail.allowReply = allowReply;
            mail.recipientUuid = recipient.uuid;
            mail.recipientName = recipient.name;
            mail.title = request.title == null || request.title.isBlank() ? settings.defaultTitle() : request.title;
            mail.icon = request.icon == null ? settings.defaultIcon() : request.icon;
            mail.body = request.body;
            mail.createdAt = now;
            mail.items = hasItems ? items : new byte[0];
            mail.claimed = hasItems ? 0 : 2;
            mail.expireAt = hasItems ? expireAt : 0;
            mail.systemMail = request.systemMail;
            long id = mails.insert(mail);
            inserted.mails.add(new InsertedMail(id, recipient.uuid));
            if (request.senderUuid != null) {
                stats.increment(request.senderUuid, recipient.uuid, now);
            }
        }
        inserted.success = true;
        return inserted;
    }

    private boolean isPresetVirtual(String signature) {
        for (String preset : settings.signaturePresets()) {
            if (preset != null && preset.equalsIgnoreCase(signature)) {
                return true;
            }
        }
        return false;
    }

    private List<PlayerRecord> loadScope(String scope) throws Exception {
        List<PlayerRecord> result = new ArrayList<>();
        if (scope == null || scope.isBlank()) {
            return result;
        }
        String value = scope.trim();
        if (value.equalsIgnoreCase("@all") || value.equalsIgnoreCase("@online")) {
            result.addAll(players.all());
            return result;
        }
        if (value.toLowerCase(Locale.ROOT).startsWith("@recent:")) {
            int days = 7;
            try {
                days = Integer.parseInt(value.substring("@recent:".length()).trim());
            } catch (NumberFormatException ignored) {
            }
            long since = System.currentTimeMillis() - days * 86_400_000L;
            for (PlayerRecord record : players.all()) {
                if (record.lastSeen >= since) {
                    result.add(record);
                }
            }
            return result;
        }
        if (value.toLowerCase(Locale.ROOT).startsWith("@since:")) {
            long since = Long.parseLong(value.substring("@since:".length()).trim());
            for (PlayerRecord record : players.all()) {
                if (record.lastSeen >= since) {
                    result.add(record);
                }
            }
            return result;
        }
        if (value.toLowerCase(Locale.ROOT).startsWith("@between:")) {
            String[] parts = value.substring("@between:".length()).split(":");
            if (parts.length >= 2) {
                long start = parseTime(parts[0]);
                long end = parseTime(parts[1]);
                for (PlayerRecord record : players.all()) {
                    if (record.lastSeen >= start && record.lastSeen <= end) {
                        result.add(record);
                    }
                }
            }
            return result;
        }
        for (String name : value.split("[,，]")) {
            PlayerRecord record = search.resolveSync(name.trim());
            if (record != null) {
                result.add(record);
            }
        }
        return result;
    }

    private long parseTime(String raw) {
        try {
            return Long.parseLong(raw.trim());
        } catch (NumberFormatException ex) {
            Long parsed = TimeFormat.parseDateTime(raw.trim().replace('_', ' '));
            return parsed == null ? 0L : parsed;
        }
    }

    private String validateContent(SendRequest request) {
        if (request.title != null && request.title.length() > settings.titleMaxLength()) {
            return "title";
        }
        if (request.body == null || request.body.isBlank()) {
            return "body-empty";
        }
        if (bodyLength(request.body) > settings.bodyMaxLength()) {
            return "body";
        }
        if (request.body.split("\f", -1).length > settings.bodyMaxPages()) {
            return "body";
        }
        if (request.icon != null) {
            Material material = Material.matchMaterial(request.icon);
            if (material == null) {
                request.icon = settings.defaultIcon();
            }
        }
        return null;
    }

    private boolean onCooldown(UUID player) {
        Long last = cooldowns.get(player);
        if (last == null) {
            return false;
        }
        return System.currentTimeMillis() - last < settings.sendCooldownSeconds() * 1000L;
    }

    private void claimNext(Player player, List<MailRecord> mailsToClaim, int index, boolean anyPartial, Consumer<String> done) {
        if (index >= mailsToClaim.size()) {
            done.accept(anyPartial ? "partial" : (mailsToClaim.isEmpty() ? "none" : "claimed-all"));
            return;
        }
        claim(player, mailsToClaim.get(index).id, false, result ->
                claimNext(player, mailsToClaim, index + 1, anyPartial || "partial".equals(result), done));
    }

    private int spaceFor(PlayerInventory inventory, ItemStack stack) {
        int space = 0;
        for (ItemStack current : inventory.getStorageContents()) {
            if (current == null || current.getType().isAir()) {
                space += stack.getMaxStackSize();
            } else if (current.isSimilar(stack)) {
                space += Math.max(0, current.getMaxStackSize() - current.getAmount());
            }
        }
        return space;
    }

    private List<ItemStack> cloneItems(List<ItemStack> items) {
        List<ItemStack> copies = new ArrayList<>();
        if (items == null) {
            return copies;
        }
        for (ItemStack item : items) {
            if (item != null && !item.getType().isAir() && item.getAmount() > 0) {
                copies.add(item.clone());
            }
        }
        return copies;
    }

    private String message(Throwable ex) {
        Throwable cause = ex.getCause() == null ? ex : ex.getCause();
        plugin.getLogger().warning("Mail operation failed: " + cause.getMessage());
        return cause.getMessage() == null ? "error" : cause.getMessage();
    }

    private static final class Prepared {
        boolean success;
        String error;
        List<PlayerRecord> recipients = new ArrayList<>();
    }

    private static final class Inserted {
        boolean success;
        String error;
        List<InsertedMail> mails = new ArrayList<>();
    }

    private record InsertedMail(long id, UUID recipient) {
    }
}
