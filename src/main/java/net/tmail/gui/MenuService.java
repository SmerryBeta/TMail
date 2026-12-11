package net.tmail.gui;

import net.tmail.TMailPlugin;
import net.tmail.model.MailDraft;
import net.tmail.model.MailRecord;
import net.tmail.model.PlayerRecord;
import net.tmail.model.ScheduledMail;
import net.tmail.model.SendRequest;
import net.tmail.service.MailService;
import net.tmail.storage.ItemCodec;
import net.tmail.util.Text;
import net.tmail.util.TimeFormat;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class MenuService {
    private final TMailPlugin plugin;
    private final MenuItems items;

    public MenuService(TMailPlugin plugin) {
        this.plugin = plugin;
        this.items = new MenuItems(plugin.menuSettings());
    }

    public MenuItems items() {
        return items;
    }

    public void openMain(Player player) {
        plugin.books().restoreIfAbandoned(player);
        if (!plugin.permissions().has(player, "tmail.use")) {
            deny(player);
            return;
        }
        MenuHolder holder = new MenuHolder();
        holder.type = "main";
        Inventory inventory = create(holder, plugin.menuSettings().size("main.size", 27), plugin.menuSettings().title("main.title", "&0邮箱"));
        if (plugin.permissions().has(player, "tmail.inbox")) {
            inventory.setItem(plugin.menuSettings().slot("main.slots.inbox", 10), items.item("inbox", "CHEST", "&e收件箱"));
        }
        if (plugin.permissions().has(player, "tmail.sent")) {
            inventory.setItem(plugin.menuSettings().slot("main.slots.sent", 12), items.item("sent", "CHEST", "&e已发送"));
        }
        if (plugin.permissions().has(player, "tmail.draft")) {
            inventory.setItem(plugin.menuSettings().slot("main.slots.draft", 14), items.item("draft", "BOOK", "&e草稿"));
            inventory.setItem(plugin.menuSettings().slot("main.slots.compose", 16), items.item("compose", "WRITABLE_BOOK", "&e写邮件"));
        }
        if (plugin.permissions().has(player, "tmail.search")) {
            inventory.setItem(plugin.menuSettings().slot("main.slots.search", 20), items.item("search", "COMPASS", "&e搜索"));
        }
        if (plugin.permissions().has(player, "tmail.admin.sendall")) {
            inventory.setItem(plugin.menuSettings().slot("main.slots.broadcast", 24), items.item("broadcast", "BELL", "&e全服发放"));
        }
        player.openInventory(inventory);
        plugin.sounds().play(player, "open");
    }

    public void openInbox(Player player, boolean unreadOnly, int page) {
        openInbox(player, player.getUniqueId(), player.getName(), unreadOnly, page, false);
    }

    public void openInbox(Player player, UUID target, String targetName, boolean unreadOnly, int page, boolean inspect) {
        if (!inspect && !plugin.permissions().has(player, "tmail.inbox")) {
            deny(player);
            return;
        }
        if (inspect && !plugin.permissions().has(player, "tmail.admin.inspect")) {
            deny(player);
            return;
        }
        plugin.mail().inbox(target, unreadOnly).thenAccept(mails -> plugin.sync(() -> {
            MenuHolder holder = new MenuHolder();
            holder.type = "inbox";
            holder.page = Math.max(1, page);
            holder.unreadOnly = unreadOnly;
            holder.target = target;
            holder.targetName = targetName;
            holder.inspect = inspect;
            String titleKey = inspect
                    ? (unreadOnly ? "inbox.title-unread-other" : "inbox.title-all-other")
                    : (unreadOnly ? "inbox.title-unread" : "inbox.title-all");
            List<Integer> mailSlots = mailSlots("inbox.slots.mails");
            int maxPage = maxPage(mails.size(), mailSlots.size());
            holder.page = Math.min(holder.page, maxPage);
            String title = Text.apply(plugin.menuSettings().title(titleKey, "&0收件箱"),
                    "%page%", String.valueOf(holder.page),
                    "%max_page%", String.valueOf(maxPage),
                    "%target%", targetName);
            Inventory inventory = create(holder, plugin.menuSettings().size("inbox.size", 54), title);
            inventory.setItem(plugin.menuSettings().slot("inbox.slots.all", 0), items.item("all", "ITEM_FRAME", "&e&l收件箱 全部邮件"));
            inventory.setItem(plugin.menuSettings().slot("inbox.slots.unread", 9), items.item("unread", "PAINTING", "&e&l收件箱 未读邮件"));
            inventory.setItem(plugin.menuSettings().slot("inbox.slots.sent", 18), items.item("outbox", "CHEST", "&e&l发件箱"));
            inventory.setItem(plugin.menuSettings().slot("inbox.slots.previous", 36), items.item("previous", "PAPER", "&e&l上一页"));
            inventory.setItem(plugin.menuSettings().slot("inbox.slots.next", 45), items.item("next", "PAPER", "&e&l下一页"));
            if (!inspect && plugin.permissions().has(player, "tmail.claim")) {
                inventory.setItem(plugin.menuSettings().slot("inbox.slots.claim-all", 53), items.item("claim-all", "CHEST", "&e&l领取附件"));
            }
            fillMails(holder, inventory, mails, mailSlots, false);
            player.openInventory(inventory);
            plugin.sounds().play(player, "open");
        }));
    }

    public void openSent(Player player, int page) {
        openSent(player, player.getUniqueId(), player.getName(), page, false, false);
    }

    public void openSent(Player player, UUID target, String targetName, int page, boolean inspect, boolean system) {
        if (!inspect && !system && !plugin.permissions().has(player, "tmail.sent")) {
            deny(player);
            return;
        }
        if ((inspect || system) && !plugin.permissions().has(player, "tmail.admin.inspect")) {
            deny(player);
            return;
        }
        var future = system ? plugin.mail().systemOutbox() : plugin.mail().sent(target);
        future.thenAccept(mails -> plugin.sync(() -> {
            MenuHolder holder = new MenuHolder();
            holder.type = "sent";
            holder.page = Math.max(1, page);
            holder.target = target;
            holder.targetName = targetName;
            holder.inspect = inspect || system;
            holder.systemOutbox = system;
            holder.sentView = true;
            List<Integer> mailSlots = mailSlots("sent.slots.mails");
            int maxPage = maxPage(mails.size(), mailSlots.size());
            holder.page = Math.min(holder.page, maxPage);
            String titleKey = system ? "sent.title-server" : (inspect ? "sent.title-other" : "sent.title");
            String title = Text.apply(plugin.menuSettings().title(titleKey, "&0发件箱"),
                    "%page%", String.valueOf(holder.page),
                    "%max_page%", String.valueOf(maxPage),
                    "%target%", targetName);
            Inventory inventory = create(holder, plugin.menuSettings().size("sent.size", 54), title);
            inventory.setItem(plugin.menuSettings().slot("sent.slots.all", 0), items.item("all", "ITEM_FRAME", "&e&l收件箱 全部邮件"));
            inventory.setItem(plugin.menuSettings().slot("sent.slots.unread", 9), items.item("unread", "PAINTING", "&e&l收件箱 未读邮件"));
            inventory.setItem(plugin.menuSettings().slot("sent.slots.sent", 18), items.item("outbox", "CHEST", "&e&l发件箱"));
            inventory.setItem(plugin.menuSettings().slot("sent.slots.previous", 36), items.item("previous", "PAPER", "&e&l上一页"));
            inventory.setItem(plugin.menuSettings().slot("sent.slots.next", 45), items.item("next", "PAPER", "&e&l下一页"));
            fillMails(holder, inventory, mails, mailSlots, true);
            player.openInventory(inventory);
            plugin.sounds().play(player, "open");
        }));
    }

    public void openDraft(Player player) {
        openDraft(player, player.getUniqueId(), false);
    }

    public void openDraft(Player player, UUID owner, boolean readonly) {
        plugin.books().restoreIfAbandoned(player);
        if (!readonly && !plugin.permissions().has(player, "tmail.draft")) {
            deny(player);
            return;
        }
        if (readonly && !plugin.permissions().has(player, "tmail.admin.inspect")) {
            deny(player);
            return;
        }
        boolean bypass = player.hasPermission("tmail.admin.bypass.outdate") && player.getUniqueId().equals(owner);
        plugin.drafts().open(owner, !readonly, bypass).thenAccept(opened -> plugin.sync(() -> {
            if (opened.expired()) {
                returnAttachments(player, owner, opened.returned());
                plugin.messages().send(player, "draft-expired");
            }
            renderDraft(player, owner, readonly, opened.draft());
        }));
    }

    public void openAdvance(Player player) {
        if (!canAdvance(player)) {
            deny(player);
            return;
        }
        plugin.drafts().load(player.getUniqueId()).thenAccept(draft -> plugin.sync(() -> {
            MenuHolder holder = new MenuHolder();
            holder.type = "advance";
            holder.draftOwner = player.getUniqueId();
            Inventory inventory = create(holder, plugin.menuSettings().size("advance.size", 27),
                    plugin.menuSettings().title("advance.title", "&0草稿 高级设置"));
            String signature = draft.signature == null || draft.signature.isBlank() ? plugin.settings().serverSignature() : draft.signature;
            inventory.setItem(plugin.menuSettings().slot("advance.slots.signature", 10),
                    items.item("signature", "NAME_TAG", "&e&l发件人显示名称", "%sender%", signature));
            inventory.setItem(plugin.menuSettings().slot("advance.slots.broadcast", 11),
                    items.item("broadcast-scope", "CHEST", "&e&l群发对象", "%receivers%",
                            draft.broadcastScope == null || draft.broadcastScope.isBlank() ? "未设置" : draft.broadcastScope));
            inventory.setItem(plugin.menuSettings().slot("advance.slots.schedule", 12),
                    items.item("schedule-button", "CLOCK", "&a&l定时发送"));
            String expiry = draft.expireDays == null ? "默认" : (draft.expireDays == 0 ? "不过期" : draft.expireDays + " 天");
            inventory.setItem(plugin.menuSettings().slot("advance.slots.expiry", 13),
                    items.item("expiry", "COMPASS", "&e&l附件过期时间", "%outdate%", expiry));
            inventory.setItem(plugin.menuSettings().slot("advance.slots.back", 16), items.item("back", "RED_DYE", "&e&l返回"));
            player.openInventory(inventory);
            plugin.sounds().play(player, "open");
        }));
    }

    public void openIcons(Player player) {
        MenuHolder holder = new MenuHolder();
        holder.type = "icons";
        Inventory inventory = create(holder, plugin.menuSettings().size("icons.size", 27),
                plugin.menuSettings().title("icons.title", "&0选择图标"));
        int slot = 10;
        for (var entry : plugin.settings().icons().entrySet()) {
            if (slot >= 17) {
                break;
            }
            holder.icons.add(entry.getValue().name());
            inventory.setItem(slot++, items.named(entry.getValue(), "&e" + entry.getKey(), "&7点击选择这个图标"));
        }
        inventory.setItem(22, items.item("back", "RED_DYE", "&e&l返回"));
        player.openInventory(inventory);
        plugin.sounds().play(player, "open");
    }

    public void openRecipients(Player player, int page, String query) {
        if (!plugin.permissions().has(player, "tmail.send") && !plugin.permissions().has(player, "tmail.search")) {
            deny(player);
            return;
        }
        var future = query == null || query.isBlank()
                ? plugin.search().history(player.getUniqueId(), plugin.settings().allowSelfSend())
                : plugin.search().search(player.getUniqueId(), query);
        future.thenAccept(records -> plugin.sync(() -> renderRecipients(player, records, page, query)));
    }

    public void openSearch(Player player) {
        if (!plugin.permissions().has(player, "tmail.search")) {
            deny(player);
            return;
        }
        MenuHolder holder = new MenuHolder();
        holder.type = "search";
        try {
            Inventory inventory = Bukkit.createInventory(holder, org.bukkit.event.inventory.InventoryType.ANVIL,
                    Text.color(plugin.menuSettings().title("search.title", "&0搜索玩家")));
            holder.inventory(inventory);
            inventory.setItem(0, items.named(Material.PAPER, "&e输入名称"));
            player.openInventory(inventory);
            plugin.sounds().play(player, "search");
        } catch (Exception ex) {
            player.closeInventory();
            plugin.chat().begin(player.getUniqueId(), ChatInput.Kind.SEARCH);
            plugin.messages().send(player, "receiver-prompt");
        }
    }

    public void openSignatures(Player player) {
        if (!plugin.permissions().has(player, "tmail.admin.signature")) {
            deny(player);
            return;
        }
        MenuHolder holder = new MenuHolder();
        holder.type = "signatures";
        Inventory inventory = create(holder, plugin.menuSettings().size("signatures.size", 27),
                plugin.menuSettings().title("signatures.title", "&0选择署名"));
        int slot = 10;
        for (String preset : plugin.settings().signaturePresets()) {
            if (slot >= 17) {
                break;
            }
            holder.icons.add(preset);
            inventory.setItem(slot++, items.named(Material.NAME_TAG, "&e" + preset, "&7使用这个署名"));
        }
        inventory.setItem(16, items.item("custom-signature", "WRITABLE_BOOK", "&e自定义署名"));
        inventory.setItem(22, items.item("back", "RED_DYE", "&e&l返回"));
        player.openInventory(inventory);
        plugin.sounds().play(player, "open");
    }

    public void openDetail(Player player, long mailId, boolean inspect, boolean sentView, String backType, int backPage, boolean backUnread) {
        plugin.mail().find(mailId).thenAccept(mail -> plugin.sync(() -> {
            if (mail == null) {
                plugin.messages().send(player, "not-your-mail");
                return;
            }
            MenuHolder holder = new MenuHolder();
            holder.type = "detail";
            holder.mailId = mailId;
            holder.inspect = inspect;
            holder.sentView = sentView;
            holder.backType = backType;
            holder.backPage = backPage;
            holder.backUnread = backUnread;
            holder.target = mail.recipientUuid;
            Inventory inventory = create(holder, plugin.menuSettings().size("detail.size", 27),
                    plugin.menuSettings().title("detail.title", "&0邮件详情"));
            List<String> lore = new ArrayList<>();
            lore.add("&7发件人: &e" + mail.displayName);
            lore.add("&7收件人: &e" + mail.recipientName);
            lore.add("&7时间: &e" + TimeFormat.absolute(mail.createdAt));
            lore.add("&7已读: &e" + (mail.read ? "是" : "否"));
            if (plugin.mail().hasAttachments(mail)) {
                lore.add("&7附件领取: &e" + claimLabel(mail));
            }
            if (!mail.allowReply) {
                lore.add("&c这封邮件不能回复");
            }
            inventory.setItem(4, items.named(plugin.settings().iconMaterial(mail.icon), "&e" + mail.title, lore));
            inventory.setItem(plugin.menuSettings().slot("detail.slots.body", 11), items.item("open-body", "WRITTEN_BOOK", "&e查看正文"));
            boolean attachments = plugin.mail().hasAttachments(mail);
            if (attachments && !inspect && !sentView && plugin.permissions().has(player, "tmail.claim")) {
                inventory.setItem(plugin.menuSettings().slot("detail.slots.claim", 13), items.item("claim", "CHEST", "&e领取附件"));
            }
            if (attachments) {
                inventory.setItem(plugin.menuSettings().slot("detail.slots.preview", 15), items.item("preview", "CHEST", "&e附件预览"));
            }
            if (!inspect && !sentView && plugin.permissions().has(player, "tmail.reply")) {
                inventory.setItem(plugin.menuSettings().slot("detail.slots.reply", 21), items.item("reply", "WRITABLE_BOOK", "&e回复"));
            }
            if (!inspect && plugin.permissions().has(player, "tmail.delete")) {
                inventory.setItem(plugin.menuSettings().slot("detail.slots.delete", 23), items.item("delete", "LAVA_BUCKET", "&c删除"));
            }
            inventory.setItem(plugin.menuSettings().slot("detail.slots.back", 26), items.item("back", "RED_DYE", "&e&l返回"));
            player.openInventory(inventory);
            plugin.sounds().play(player, "open-mail");
            if (!inspect && !sentView && !mail.read && player.getUniqueId().equals(mail.recipientUuid)) {
                plugin.mail().markRead(mail.id, player.getUniqueId());
            }
        }));
    }

    public void openAttachments(Player player, long mailId, String backType, int backPage, boolean backUnread, boolean inspect, boolean sentView) {
        plugin.mail().find(mailId).thenAccept(mail -> plugin.sync(() -> {
            if (mail == null || !plugin.mail().hasAttachments(mail)) {
                plugin.messages().send(player, "no-attachments");
                return;
            }
            MenuHolder holder = new MenuHolder();
            holder.type = "attachments";
            holder.mailId = mailId;
            holder.backType = backType;
            holder.backPage = backPage;
            holder.backUnread = backUnread;
            holder.inspect = inspect;
            holder.sentView = sentView;
            Inventory inventory = create(holder, plugin.menuSettings().size("attachments.size", 45),
                    plugin.menuSettings().title("attachments.title", "&0附件预览"));
            List<Integer> slots = plugin.menuSettings().slots("attachments.slots.items",
                    List.of(10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25));
            List<ItemStack> decoded = ItemCodec.decode(mail.items);
            for (int i = 0; i < slots.size() && i < decoded.size(); i++) {
                inventory.setItem(slots.get(i), decoded.get(i).clone());
            }
            inventory.setItem(plugin.menuSettings().slot("attachments.slots.back", 34), items.item("back", "RED_DYE", "&e&l返回"));
            player.openInventory(inventory);
            plugin.sounds().play(player, "open");
            plugin.messages().send(player, "attachment-preview");
        }));
    }

    public void openRecipientPreview(Player player, List<PlayerRecord> records, int page) {
        MenuHolder holder = new MenuHolder();
        holder.type = "preview-players";
        holder.page = Math.max(1, page);
        List<Integer> slots = plugin.menuSettings().slots("recipients.slots.heads", defaultHeads());
        int maxPage = maxPage(records.size(), slots.size());
        holder.page = Math.min(holder.page, maxPage);
        String title = Text.apply(plugin.menuSettings().title("preview-players.title", "&0收件人预览"),
                "%page%", String.valueOf(holder.page), "%max_page%", String.valueOf(maxPage));
        Inventory inventory = create(holder, plugin.menuSettings().size("preview-players.size", 54), title);
        int start = (holder.page - 1) * slots.size();
        for (int i = 0; i < slots.size(); i++) {
            int index = start + i;
            if (index >= records.size()) {
                break;
            }
            PlayerRecord record = records.get(index);
            holder.heads.add(record.uuid);
            inventory.setItem(slots.get(i), head(player, record));
        }
        inventory.setItem(45, items.item("previous", "PAPER", "&e&l上一页"));
        inventory.setItem(53, items.item("next", "PAPER", "&e&l下一页"));
        inventory.setItem(49, items.item("back", "RED_DYE", "&e&l返回"));
        player.openInventory(inventory);
        plugin.sounds().play(player, "open");
        plugin.messages().send(player, records.isEmpty() ? "players-empty" : "players-preview", "%count%", String.valueOf(records.size()));
    }

    public void openSchedules(Player player) {
        if (!plugin.permissions().has(player, "tmail.admin.schedule")) {
            deny(player);
            return;
        }
        plugin.schedules().pending().thenAccept(list -> plugin.sync(() -> {
            MenuHolder holder = new MenuHolder();
            holder.type = "schedule";
            Inventory inventory = create(holder, plugin.menuSettings().size("schedule.size", 27),
                    plugin.menuSettings().title("schedule.title", "&0定时发送"));
            int slot = 0;
            for (ScheduledMail mail : list) {
                if (slot >= 27) {
                    break;
                }
                holder.mailIds.add(mail.id);
                inventory.setItem(slot++, items.named(Material.CLOCK, "&e任务 " + mail.id,
                        "&7时间: " + TimeFormat.absolute(mail.sendAt),
                        "&7创建者: " + mail.ownerName,
                        "&c点击取消"));
            }
            player.openInventory(inventory);
            plugin.sounds().play(player, "open");
        }));
    }

    public void handleClick(Player player, MenuHolder holder, int slot, boolean right, boolean shift, boolean drop, int hotbar) {
        plugin.sounds().play(player, "click");
        switch (holder.type) {
            case "main" -> clickMain(player, slot);
            case "inbox" -> clickInbox(player, holder, slot, right, shift);
            case "sent" -> clickSent(player, holder, slot, right, drop);
            case "draft" -> clickDraft(player, holder, slot, right);
            case "advance" -> clickAdvance(player, holder, slot, right, shift, drop, hotbar);
            case "icons" -> clickIcons(player, holder, slot);
            case "recipients" -> clickRecipients(player, holder, slot);
            case "signatures" -> clickSignatures(player, holder, slot);
            case "detail" -> clickDetail(player, holder, slot);
            case "attachments" -> clickAttachmentBack(player, holder, slot);
            case "preview-players" -> clickPreview(player, holder, slot);
            case "schedule" -> clickSchedule(player, holder, slot);
            default -> {
            }
        }
    }

    public void sendDraft(Player player) {
        plugin.drafts().load(player.getUniqueId()).thenAccept(draft -> plugin.sync(() -> doSendDraft(player, draft)));
    }

    public void resetDraft(Player player) {
        plugin.drafts().reset(player.getUniqueId()).thenAccept(itemsBack -> plugin.sync(() -> {
            MailService.give(player, itemsBack);
            plugin.messages().send(player, "draft-reset");
            plugin.sounds().play(player, "delete");
            openDraft(player);
        }));
    }

    private void doSendDraft(Player player, MailDraft draft) {
        if (draft.body == null || draft.body.isBlank()) {
            plugin.messages().send(player, "body-empty");
            plugin.sounds().play(player, "send-fail");
            return;
        }
        boolean admin = canAdvance(player);
        boolean broadcast = admin && draft.broadcastScope != null && !draft.broadcastScope.isBlank();
        if (!broadcast && draft.receiverUuid == null) {
            plugin.messages().send(player, "receiver-missing");
            plugin.sounds().play(player, "send-fail");
            return;
        }
        if (draft.hasAttachments()) {
            String permission = admin && (broadcast || (draft.signature != null && !draft.signature.isBlank()))
                    ? "tmail.admin.attach" : "tmail.attach";
            if (!plugin.permissions().has(player, permission) && !plugin.permissions().has(player, "tmail.attach")) {
                deny(player);
                return;
            }
        }
        if (!plugin.permissions().has(player, "tmail.send") && !admin) {
            deny(player);
            return;
        }
        if (broadcast && !plugin.permissions().has(player, "tmail.admin.sendall")) {
            deny(player);
            return;
        }
        if (draft.scheduleAt != null && draft.scheduleAt > System.currentTimeMillis()) {
            if (!plugin.permissions().has(player, "tmail.admin.schedule")) {
                deny(player);
                return;
            }
            plugin.schedules().create(player.getUniqueId(), player.getName(), draft, draft.scheduleAt, admin)
                    .thenAccept(id -> plugin.sync(() -> {
                        plugin.drafts().reset(player.getUniqueId());
                        plugin.messages().send(player, "schedule-created", "%id%", String.valueOf(id));
                        plugin.sounds().play(player, "send-success");
                        player.closeInventory();
                    }));
            return;
        }
        SendRequest request = new SendRequest();
        request.senderUuid = player.getUniqueId();
        request.senderName = player.getName();
        request.operatorUuid = player.getUniqueId();
        request.operatorName = player.getName();
        request.title = draft.title;
        request.body = draft.body;
        request.icon = draft.icon;
        request.attachments = draft.attachmentCopies();
        request.expireDays = draft.expireDays;
        request.systemMail = admin && ((draft.signature != null && !draft.signature.isBlank()) || broadcast);
        if (request.systemMail) {
            if (plugin.permissions().has(player, "tmail.admin.signature") && draft.signature != null && !draft.signature.isBlank()) {
                request.signature = draft.signature;
            } else {
                request.signature = plugin.settings().serverSignature();
            }
        } else {
            request.signature = player.getName();
        }
        request.broadcast = broadcast;
        if (broadcast) {
            plugin.mail().resolveScope(draft.broadcastScope).thenAccept(recipients -> plugin.sync(() -> {
                for (PlayerRecord recipient : recipients) {
                    request.recipients.add(recipient.uuid);
                }
                finishSend(player, request);
            }));
            return;
        }
        request.recipients.add(draft.receiverUuid);
        plugin.identity().find(draft.receiverUuid).thenAccept(record -> plugin.sync(() -> {
            if (record == null) {
                plugin.messages().send(player, "not-found-player");
                plugin.sounds().play(player, "send-fail");
                return;
            }
            if (record.superseded()) {
                plugin.messages().send(player, "superseded");
                plugin.sounds().play(player, "send-fail");
                return;
            }
            finishSend(player, request);
        }));
    }

    private void finishSend(Player player, SendRequest request) {
        plugin.mail().send(request, player,
                player.hasPermission("tmail.admin.bypass.cooldown"),
                player.hasPermission("tmail.admin.bypass.limit"),
                !request.systemMail).thenAccept(result -> plugin.sync(() -> {
            if (!result.success()) {
                tellSendFailure(player, result.message());
                plugin.sounds().play(player, "send-fail");
                return;
            }
            plugin.drafts().reset(player.getUniqueId());
            if (request.broadcast) {
                plugin.messages().send(player, "broadcast-sent", "%count%", String.valueOf(result.count()));
            } else {
                plugin.messages().send(player, "sent");
            }
            plugin.sounds().play(player, "send-success");
            player.closeInventory();
        }));
    }

    public void tellSendFailure(Player player, String reason) {
        switch (reason == null ? "" : reason) {
            case "cooldown" -> plugin.messages().send(player, "cooldown");
            case "self" -> plugin.messages().send(player, "self-denied");
            case "offline" -> plugin.messages().send(player, "offline-denied");
            case "full" -> plugin.messages().send(player, "mailbox-full");
            case "superseded" -> plugin.messages().send(player, "superseded");
            case "missing-player" -> plugin.messages().send(player, "not-found-player");
            case "title" -> plugin.messages().send(player, "title-too-long");
            case "body" -> plugin.messages().send(player, "body-too-long");
            case "body-empty" -> plugin.messages().send(player, "body-empty");
            case "blacklist" -> plugin.messages().send(player, "blacklist-item");
            default -> plugin.messages().send(player, "send-failed", "%reason%", reason == null ? "" : reason);
        }
    }

    private void clickMain(Player player, int slot) {
        if (slot == plugin.menuSettings().slot("main.slots.inbox", 10)) {
            openInbox(player, true, 1);
        } else if (slot == plugin.menuSettings().slot("main.slots.sent", 12)) {
            openSent(player, 1);
        } else if (slot == plugin.menuSettings().slot("main.slots.draft", 14)
                || slot == plugin.menuSettings().slot("main.slots.compose", 16)) {
            openDraft(player);
        } else if (slot == plugin.menuSettings().slot("main.slots.search", 20)) {
            openSearch(player);
        } else if (slot == plugin.menuSettings().slot("main.slots.broadcast", 24)) {
            openDraft(player);
        }
    }

    private void clickInbox(Player player, MenuHolder holder, int slot, boolean right, boolean shift) {
        if (slot == plugin.menuSettings().slot("inbox.slots.all", 0)) {
            openInbox(player, holder.target, holder.targetName, false, 1, holder.inspect);
            plugin.sounds().play(player, "page");
            return;
        }
        if (slot == plugin.menuSettings().slot("inbox.slots.unread", 9)) {
            if (right && !holder.inspect && plugin.permissions().has(player, "tmail.read")) {
                plugin.mail().markAllRead(holder.target).thenRun(() -> plugin.sync(() -> {
                    plugin.messages().send(player, "marked-all-read");
                    openInbox(player, holder.target, holder.targetName, true, holder.page, holder.inspect);
                }));
                return;
            }
            openInbox(player, holder.target, holder.targetName, true, 1, holder.inspect);
            return;
        }
        if (slot == plugin.menuSettings().slot("inbox.slots.sent", 18)) {
            if (holder.inspect) {
                openSent(player, holder.target, holder.targetName, 1, true, false);
            } else {
                openSent(player, 1);
            }
            return;
        }
        if (slot == plugin.menuSettings().slot("inbox.slots.previous", 36)) {
            openInbox(player, holder.target, holder.targetName, holder.unreadOnly, Math.max(1, holder.page - 1), holder.inspect);
            plugin.sounds().play(player, "page");
            return;
        }
        if (slot == plugin.menuSettings().slot("inbox.slots.next", 45)) {
            openInbox(player, holder.target, holder.targetName, holder.unreadOnly, holder.page + 1, holder.inspect);
            plugin.sounds().play(player, "page");
            return;
        }
        if (slot == plugin.menuSettings().slot("inbox.slots.claim-all", 53) && !holder.inspect) {
            if (!plugin.permissions().has(player, "tmail.claim")) {
                deny(player);
                return;
            }
            plugin.mail().claimAll(player, result -> plugin.sync(() -> {
                tellClaim(player, result);
                openInbox(player, holder.unreadOnly, holder.page);
            }));
            return;
        }
        Long mailId = mailAt(holder, slot, mailSlots("inbox.slots.mails"));
        if (mailId == null) {
            return;
        }
        if (right) {
            plugin.mail().find(mailId).thenAccept(mail -> plugin.sync(() -> {
                if (mail != null && plugin.mail().hasAttachments(mail)) {
                    openAttachments(player, mailId, "inbox", holder.page, holder.unreadOnly, holder.inspect, false);
                } else {
                    openDetail(player, mailId, holder.inspect, false, "inbox", holder.page, holder.unreadOnly);
                }
            }));
            return;
        }
        if (shift && !holder.inspect) {
            plugin.mail().claim(player, mailId, false, result -> plugin.sync(() -> {
                tellClaim(player, result);
                openInbox(player, holder.target, holder.targetName, holder.unreadOnly, holder.page, holder.inspect);
            }));
            return;
        }
        openDetail(player, mailId, holder.inspect, false, "inbox", holder.page, holder.unreadOnly);
    }

    private void clickSent(Player player, MenuHolder holder, int slot, boolean right, boolean drop) {
        if (slot == plugin.menuSettings().slot("sent.slots.all", 0)) {
            if (holder.inspect) {
                openInbox(player, holder.target, holder.targetName, false, 1, true);
            } else {
                openInbox(player, false, 1);
            }
            return;
        }
        if (slot == plugin.menuSettings().slot("sent.slots.unread", 9)) {
            if (holder.inspect) {
                openInbox(player, holder.target, holder.targetName, true, 1, true);
            } else {
                openInbox(player, true, 1);
            }
            return;
        }
        if (slot == plugin.menuSettings().slot("sent.slots.previous", 36)) {
            openSent(player, holder.target, holder.targetName, Math.max(1, holder.page - 1), holder.inspect, holder.systemOutbox);
            plugin.sounds().play(player, "page");
            return;
        }
        if (slot == plugin.menuSettings().slot("sent.slots.next", 45)) {
            openSent(player, holder.target, holder.targetName, holder.page + 1, holder.inspect, holder.systemOutbox);
            plugin.sounds().play(player, "page");
            return;
        }
        Long mailId = mailAt(holder, slot, mailSlots("sent.slots.mails"));
        if (mailId == null) {
            return;
        }
        if (drop && !holder.inspect) {
            plugin.mail().delete(player, mailId, result -> plugin.sync(() -> {
                plugin.messages().send(player, "deleted".equals(result) ? "deleted" : "not-your-mail");
                plugin.sounds().play(player, "delete");
                openSent(player, holder.page);
            }));
            return;
        }
        if (right) {
            plugin.mail().find(mailId).thenAccept(mail -> plugin.sync(() -> {
                if (mail != null && plugin.mail().hasAttachments(mail)) {
                    openAttachments(player, mailId, "sent", holder.page, false, holder.inspect, true);
                } else {
                    openDetail(player, mailId, holder.inspect, true, "sent", holder.page, false);
                }
            }));
            return;
        }
        openDetail(player, mailId, holder.inspect, true, "sent", holder.page, false);
    }

    private void clickDraft(Player player, MenuHolder holder, int slot, boolean right) {
        if (holder.draftReadonly) {
            plugin.messages().send(player, "inspect-readonly");
            return;
        }
        if (slot == plugin.menuSettings().slot("draft.slots.receiver", 10)) {
            openRecipients(player, 1, "");
            return;
        }
        if (slot == plugin.menuSettings().slot("draft.slots.icon", 11)) {
            openIcons(player);
            return;
        }
        if (slot == plugin.menuSettings().slot("draft.slots.title", 12)) {
            player.closeInventory();
            plugin.chat().begin(player.getUniqueId(), ChatInput.Kind.TITLE);
            plugin.messages().send(player, "title-prompt");
            return;
        }
        if (slot == plugin.menuSettings().slot("draft.slots.body", 13)) {
            plugin.drafts().load(player.getUniqueId()).thenAccept(draft -> plugin.sync(() -> {
                if (right) {
                    plugin.books().openDraftPreview(player, draft.title, draft.body, player.getName());
                } else {
                    plugin.books().openEditor(player, draft.body);
                }
            }));
            return;
        }
        if (slot == plugin.menuSettings().slot("draft.slots.advanced", 14)) {
            if (!canAdvance(player)) {
                deny(player);
                return;
            }
            openAdvance(player);
            return;
        }
        if (slot == plugin.menuSettings().slot("draft.slots.reset", 15)) {
            resetDraft(player);
            return;
        }
        if (slot == plugin.menuSettings().slot("draft.slots.send", 16)) {
            sendDraft(player);
            return;
        }
        int index = attachmentIndex(slot);
        if (index >= 0) {
            takeAttachment(player, index);
        }
    }

    private void clickAdvance(Player player, MenuHolder holder, int slot, boolean right, boolean shift, boolean drop, int hotbar) {
        if (slot == plugin.menuSettings().slot("advance.slots.back", 16)) {
            openDraft(player);
            return;
        }
        if (slot == plugin.menuSettings().slot("advance.slots.signature", 10)) {
            if (!plugin.permissions().has(player, "tmail.admin.signature")) {
                deny(player);
                return;
            }
            if (right) {
                plugin.drafts().load(player.getUniqueId()).thenAccept(draft -> {
                    draft.signature = plugin.settings().serverSignature();
                    plugin.drafts().save(draft).thenRun(() -> plugin.sync(() -> openAdvance(player)));
                });
                return;
            }
            openSignatures(player);
            return;
        }
        if (slot == plugin.menuSettings().slot("advance.slots.broadcast", 11)) {
            if (!plugin.permissions().has(player, "tmail.admin.sendall")) {
                deny(player);
                return;
            }
            if (drop) {
                plugin.drafts().load(player.getUniqueId()).thenAccept(draft -> {
                    String scope = draft.broadcastScope == null || draft.broadcastScope.isBlank() ? "@all" : draft.broadcastScope;
                    plugin.mail().resolveScope(scope).thenAccept(records -> plugin.sync(() -> openRecipientPreview(player, records, 1)));
                });
                return;
            }
            if (right) {
                plugin.drafts().load(player.getUniqueId()).thenAccept(draft -> {
                    draft.broadcastScope = null;
                    plugin.drafts().save(draft).thenRun(() -> plugin.sync(() -> openAdvance(player)));
                });
                return;
            }
            if (hotbar == 0) {
                setScope(player, "@online");
            } else if (hotbar == 1) {
                setScope(player, "@all");
            } else if (hotbar == 2) {
                player.closeInventory();
                plugin.chat().begin(player.getUniqueId(), ChatInput.Kind.BROADCAST_SINCE);
                plugin.messages().sendRaw(player, "&b请输入最近上线天数，例如 7。输入 cancel 取消。");
            } else if (hotbar == 3) {
                player.closeInventory();
                plugin.chat().begin(player.getUniqueId(), ChatInput.Kind.BROADCAST_START);
                plugin.messages().sendRaw(player, "&b请输入起始时间，格式 yyyy-MM-dd HH:mm:ss。输入 cancel 取消。");
            } else if (hotbar == 4) {
                player.closeInventory();
                plugin.chat().begin(player.getUniqueId(), ChatInput.Kind.BROADCAST_NAMES);
                plugin.messages().sendRaw(player, "&b请输入玩家名称，使用逗号分隔。输入 cancel 取消。");
            }
            return;
        }
        if (slot == plugin.menuSettings().slot("advance.slots.schedule", 12)) {
            if (!plugin.permissions().has(player, "tmail.admin.schedule")) {
                deny(player);
                return;
            }
            player.closeInventory();
            plugin.chat().begin(player.getUniqueId(), ChatInput.Kind.SCHEDULE);
            plugin.messages().send(player, "schedule-prompt");
            return;
        }
        if (slot == plugin.menuSettings().slot("advance.slots.expiry", 13)) {
            if (shift) {
                setExpire(player, 0);
                return;
            }
            if (right) {
                setExpire(player, null);
                return;
            }
            player.closeInventory();
            plugin.chat().begin(player.getUniqueId(), ChatInput.Kind.EXPIRE);
            plugin.messages().send(player, "expire-prompt");
        }
    }

    private void clickIcons(Player player, MenuHolder holder, int slot) {
        if (slot == 22) {
            openDraft(player);
            return;
        }
        int index = slot - 10;
        if (index >= 0 && index < holder.icons.size()) {
            String icon = holder.icons.get(index);
            plugin.drafts().load(player.getUniqueId()).thenAccept(draft -> {
                draft.icon = icon;
                plugin.drafts().save(draft).thenRun(() -> plugin.sync(() -> {
                    plugin.messages().send(player, "icon-set");
                    plugin.sounds().play(player, "select");
                    openDraft(player);
                }));
            });
        }
    }

    private void clickRecipients(Player player, MenuHolder holder, int slot) {
        if (slot == plugin.menuSettings().slot("recipients.slots.previous", 45)) {
            openRecipients(player, Math.max(1, holder.page - 1), holder.search);
            plugin.sounds().play(player, "page");
            return;
        }
        if (slot == plugin.menuSettings().slot("recipients.slots.next", 53)) {
            openRecipients(player, holder.page + 1, holder.search);
            plugin.sounds().play(player, "page");
            return;
        }
        if (slot == plugin.menuSettings().slot("recipients.slots.search", 49)) {
            openSearch(player);
            return;
        }
        if (slot == plugin.menuSettings().slot("recipients.slots.back", 48)) {
            openDraft(player);
            return;
        }
        List<Integer> slots = plugin.menuSettings().slots("recipients.slots.heads", defaultHeads());
        int index = slots.indexOf(slot);
        if (index < 0 || index >= holder.heads.size()) {
            return;
        }
        UUID target = holder.heads.get(index);
        plugin.identity().find(target).thenAccept(record -> plugin.sync(() -> {
            if (record == null) {
                plugin.messages().send(player, "not-found-player");
                return;
            }
            if (record.superseded()) {
                plugin.messages().send(player, "superseded");
                plugin.sounds().play(player, "error");
                return;
            }
            plugin.drafts().load(player.getUniqueId()).thenAccept(draft -> {
                draft.receiverUuid = record.uuid;
                draft.receiverName = record.name;
                plugin.drafts().save(draft).thenRun(() -> plugin.sync(() -> {
                    plugin.messages().send(player, "receiver-set", "%name%", record.name);
                    plugin.sounds().play(player, "select");
                    openDraft(player);
                }));
            });
        }));
    }

    private void clickSignatures(Player player, MenuHolder holder, int slot) {
        if (slot == 22) {
            openAdvance(player);
            return;
        }
        if (slot == 16) {
            player.closeInventory();
            plugin.chat().begin(player.getUniqueId(), ChatInput.Kind.SIGNATURE);
            plugin.messages().send(player, "signature-prompt");
            return;
        }
        int index = slot - 10;
        if (index >= 0 && index < holder.icons.size()) {
            String signature = holder.icons.get(index);
            plugin.drafts().load(player.getUniqueId()).thenAccept(draft -> {
                draft.signature = signature;
                plugin.drafts().save(draft).thenRun(() -> plugin.sync(() -> {
                    plugin.messages().send(player, "signature-set");
                    openAdvance(player);
                }));
            });
        }
    }

    private void clickDetail(Player player, MenuHolder holder, int slot) {
        if (slot == plugin.menuSettings().slot("detail.slots.back", 26)) {
            goBack(player, holder);
            return;
        }
        if (slot == plugin.menuSettings().slot("detail.slots.body", 11)) {
            plugin.mail().find(holder.mailId).thenAccept(mail -> plugin.sync(() -> {
                if (mail != null) {
                    plugin.books().openPreview(player, mail);
                }
            }));
            return;
        }
        if (slot == plugin.menuSettings().slot("detail.slots.preview", 15)) {
            openAttachments(player, holder.mailId, holder.backType, holder.backPage, holder.backUnread, holder.inspect, holder.sentView);
            return;
        }
        if (slot == plugin.menuSettings().slot("detail.slots.claim", 13) && !holder.inspect && !holder.sentView) {
            plugin.mail().claim(player, holder.mailId, false, result -> plugin.sync(() -> {
                tellClaim(player, result);
                openDetail(player, holder.mailId, holder.inspect, holder.sentView, holder.backType, holder.backPage, holder.backUnread);
            }));
            return;
        }
        if (slot == plugin.menuSettings().slot("detail.slots.reply", 21) && !holder.inspect) {
            plugin.mail().find(holder.mailId).thenAccept(mail -> plugin.sync(() -> {
                if (mail == null || !mail.allowReply || mail.replyUuid == null) {
                    plugin.messages().send(player, "reply-denied");
                    plugin.sounds().play(player, "error");
                    return;
                }
                plugin.drafts().load(player.getUniqueId()).thenAccept(draft -> {
                    draft.receiverUuid = mail.replyUuid;
                    draft.receiverName = mail.displayName;
                    draft.title = "回复: " + mail.title;
                    plugin.drafts().save(draft).thenRun(() -> plugin.sync(() -> {
                        plugin.messages().send(player, "reply-opened");
                        plugin.sounds().play(player, "reply");
                        openDraft(player);
                    }));
                });
            }));
            return;
        }
        if (slot == plugin.menuSettings().slot("detail.slots.delete", 23) && !holder.inspect) {
            plugin.mail().delete(player, holder.mailId, result -> plugin.sync(() -> {
                if ("attachments".equals(result)) {
                    plugin.messages().send(player, "delete-attachments");
                    plugin.sounds().play(player, "error");
                    return;
                }
                plugin.messages().send(player, "deleted".equals(result) ? "deleted" : "not-your-mail");
                plugin.sounds().play(player, "delete");
                goBack(player, holder);
            }));
        }
    }

    private void clickAttachmentBack(Player player, MenuHolder holder, int slot) {
        if (slot == plugin.menuSettings().slot("attachments.slots.back", 34)) {
            openDetail(player, holder.mailId, holder.inspect, holder.sentView, holder.backType, holder.backPage, holder.backUnread);
        }
    }

    private void clickPreview(Player player, MenuHolder holder, int slot) {
        if (slot == 49) {
            openAdvance(player);
        } else if (slot == 45 || slot == 53) {
            plugin.drafts().load(player.getUniqueId()).thenAccept(draft -> {
                String scope = draft.broadcastScope == null || draft.broadcastScope.isBlank() ? "@all" : draft.broadcastScope;
                plugin.mail().resolveScope(scope).thenAccept(records -> plugin.sync(() ->
                        openRecipientPreview(player, records, slot == 45 ? Math.max(1, holder.page - 1) : holder.page + 1)));
            });
        }
    }

    private void clickSchedule(Player player, MenuHolder holder, int slot) {
        if (slot < 0 || slot >= holder.mailIds.size()) {
            return;
        }
        long id = holder.mailIds.get(slot);
        plugin.schedules().cancel(id).thenAccept(cancelled -> plugin.sync(() -> {
            plugin.messages().send(player, cancelled ? "schedule-cancelled" : "schedule-missing", "%id%", String.valueOf(id));
            openSchedules(player);
        }));
    }

    public void placeAttachment(Player player, MenuHolder holder, ItemStack source, int slot) {
        if (holder.draftReadonly) {
            return;
        }
        int index = attachmentIndex(slot);
        if (index < 0 || source == null || source.getType().isAir()) {
            return;
        }
        if (!plugin.permissions().has(player, "tmail.attach") && !plugin.permissions().has(player, "tmail.admin.attach")) {
            deny(player);
            return;
        }
        if (plugin.mail().blocked(source)) {
            plugin.messages().send(player, "blacklist-item");
            plugin.sounds().play(player, "error");
            return;
        }
        plugin.drafts().load(player.getUniqueId()).thenAccept(draft -> plugin.sync(() -> {
            if (index >= draft.items.size()) {
                return;
            }
            ItemStack existing = draft.items.get(index);
            if (existing != null && !existing.getType().isAir()) {
                MailService.give(player, List.of(existing));
            }
            draft.items.set(index, source.clone());
            plugin.drafts().save(draft).thenRun(() -> plugin.sync(() -> {
                plugin.messages().send(player, "attachment-added");
                openDraft(player);
            }));
        }));
    }

    public void takeAttachment(Player player, int index) {
        plugin.drafts().load(player.getUniqueId()).thenAccept(draft -> plugin.sync(() -> {
            if (index < 0 || index >= draft.items.size()) {
                return;
            }
            ItemStack existing = draft.items.get(index);
            if (existing == null || existing.getType().isAir()) {
                return;
            }
            draft.items.set(index, null);
            plugin.drafts().save(draft).thenRun(() -> plugin.sync(() -> {
                MailService.give(player, List.of(existing));
                openDraft(player);
            }));
        }));
    }

    public int attachmentIndex(int slot) {
        List<Integer> slots = plugin.menuSettings().slots("draft.slots.attachments", List.of(28, 29, 30, 31, 32, 33, 34));
        int index = slots.indexOf(slot);
        if (index < 0 || index >= plugin.settings().attachmentSlots()) {
            return -1;
        }
        return index;
    }

    public void applySearch(Player player, String query) {
        openRecipients(player, 1, query);
    }

    private void renderDraft(Player player, UUID owner, boolean readonly, MailDraft draft) {
        MenuHolder holder = new MenuHolder();
        holder.type = "draft";
        holder.draftOwner = owner;
        holder.draftReadonly = readonly;
        String title = Text.apply(plugin.menuSettings().title("draft.title", "&0草稿 %title%"), "%title%", draft.title);
        Inventory inventory = create(holder, plugin.menuSettings().size("draft.size", 45), title);
        inventory.setItem(plugin.menuSettings().slot("draft.slots.receiver", 10),
                items.item("receiver", "PLAYER_HEAD", "&e&l接收者", "%receiver%",
                        draft.receiverName == null || draft.receiverName.isBlank() ? "未设置" : draft.receiverName));
        ItemStack icon = items.item("icon", "BOOK", "&e&l图标", "%icon%", draft.icon);
        icon.setType(plugin.settings().iconMaterial(draft.icon));
        inventory.setItem(plugin.menuSettings().slot("draft.slots.icon", 11), icon);
        inventory.setItem(plugin.menuSettings().slot("draft.slots.title", 12),
                items.item("title", "NAME_TAG", "&e&l标题", "%title%", draft.title));
        inventory.setItem(plugin.menuSettings().slot("draft.slots.body", 13),
                items.item("body", "BOOK", "&e&l正文内容", "%content_size%", String.valueOf(plugin.mail().bodyLength(draft.body))));
        if (canAdvance(player) && !readonly) {
            inventory.setItem(plugin.menuSettings().slot("draft.slots.advanced", 14), items.item("advanced", "COMMAND_BLOCK", "&e&l高级设置"));
        }
        if (!readonly) {
            inventory.setItem(plugin.menuSettings().slot("draft.slots.reset", 15), items.item("reset", "LAVA_BUCKET", "&c&l重置草稿"));
            inventory.setItem(plugin.menuSettings().slot("draft.slots.send", 16), items.item("send", "ENDER_EYE", "&a&l发送邮件"));
        }
        List<Integer> slots = plugin.menuSettings().slots("draft.slots.attachments", List.of(28, 29, 30, 31, 32, 33, 34));
        for (int i = 0; i < slots.size() && i < plugin.settings().attachmentSlots(); i++) {
            ItemStack stored = draft.items != null && i < draft.items.size() ? draft.items.get(i) : null;
            if (stored != null && !stored.getType().isAir()) {
                inventory.setItem(slots.get(i), stored.clone());
            } else {
                inventory.setItem(slots.get(i), items.item("attachment-slot", "MINECART", "&e&l附件槽"));
            }
        }
        player.openInventory(inventory);
        plugin.sounds().play(player, "open");
        if (readonly) {
            plugin.messages().send(player, "inspect-readonly");
        } else {
            plugin.messages().send(player, "draft-opened");
        }
    }

    private void renderRecipients(Player player, List<PlayerRecord> records, int page, String query) {
        MenuHolder holder = new MenuHolder();
        holder.type = "recipients";
        holder.page = Math.max(1, page);
        holder.search = query == null ? "" : query;
        holder.searchMode = query != null && !query.isBlank();
        List<Integer> slots = plugin.menuSettings().slots("recipients.slots.heads", defaultHeads());
        int maxPage = maxPage(records.size(), slots.size());
        holder.page = Math.min(holder.page, maxPage);
        String title = Text.apply(plugin.menuSettings().title("recipients.title", "&0选择收件人"),
                "%page%", String.valueOf(holder.page), "%max_page%", String.valueOf(maxPage));
        Inventory inventory = create(holder, plugin.menuSettings().size("recipients.size", 54), title);
        int start = (holder.page - 1) * slots.size();
        for (int i = 0; i < slots.size(); i++) {
            int index = start + i;
            if (index >= records.size()) {
                break;
            }
            PlayerRecord record = records.get(index);
            holder.heads.add(record.uuid);
            inventory.setItem(slots.get(i), head(player, record));
        }
        inventory.setItem(plugin.menuSettings().slot("recipients.slots.previous", 45), items.item("previous", "PAPER", "&e&l上一页"));
        inventory.setItem(plugin.menuSettings().slot("recipients.slots.next", 53), items.item("next", "PAPER", "&e&l下一页"));
        inventory.setItem(plugin.menuSettings().slot("recipients.slots.search", 49), items.item("search-button", "ANVIL", "&e搜索玩家"));
        inventory.setItem(plugin.menuSettings().slot("recipients.slots.back", 48), items.item("back", "RED_DYE", "&e&l返回"));
        player.openInventory(inventory);
        plugin.sounds().play(player, "open");
    }

    private ItemStack head(Player viewer, PlayerRecord record) {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) head.getItemMeta();
        if (meta != null) {
            meta.setOwningPlayer(Bukkit.getOfflinePlayer(record.uuid));
            meta.displayName(Text.color("&e" + record.name));
            List<net.kyori.adventure.text.Component> lore = new ArrayList<>();
            boolean online = Bukkit.getPlayer(record.uuid) != null;
            lore.add(Text.color(online ? "&a当前在线" : "&7最近上线: &f" + TimeFormat.absolute(record.lastSeen) + " &8(" + TimeFormat.relative(record.lastSeen) + ")"));
            lore.add(Text.color(record.premium ? "&b正版" : "&7非正版"));
            lore.add(Text.color("&7历史发送: &f" + record.sendCount));
            if (record.superseded()) {
                lore.add(Text.color("&c已被正版身份取代"));
            }
            meta.lore(lore);
            head.setItemMeta(meta);
        }
        return head;
    }

    private void fillMails(MenuHolder holder, Inventory inventory, List<MailRecord> mails, List<Integer> slots, boolean sent) {
        int start = (holder.page - 1) * slots.size();
        for (int i = 0; i < slots.size(); i++) {
            int index = start + i;
            if (index >= mails.size()) {
                break;
            }
            MailRecord mail = mails.get(index);
            holder.mailIds.add(mail.id);
            inventory.setItem(slots.get(i), mailIcon(mail, sent));
        }
    }

    private ItemStack mailIcon(MailRecord mail, boolean sent) {
        List<String> lore = new ArrayList<>();
        if (!sent && !mail.read) {
            lore.add("&d未读");
        }
        lore.add("&7发件人: &e" + mail.displayName);
        lore.add("&7收件人: &e" + mail.recipientName);
        lore.add("&7时间: &e" + TimeFormat.absolute(mail.createdAt));
        lore.add("&7已读: &e" + (mail.read ? "是" : "否"));
        String body = mail.body == null ? "" : mail.body.replace('\f', ' ');
        if (body.length() > 64) {
            body = body.substring(0, 64) + "...";
        }
        lore.add("&7" + body);
        if (plugin.mail().hasAttachments(mail)) {
            lore.add("&7附件:");
            for (ItemStack item : ItemCodec.decode(mail.items)) {
                lore.add("&8- &e" + item.getType().name() + " x" + item.getAmount());
            }
            lore.add("&7领取状态: &e" + claimLabel(mail));
            if (mail.expireAt > 0) {
                lore.add("&7领取截止: &e" + TimeFormat.absolute(mail.expireAt));
            }
            lore.add("&b右键 &7查看附件");
        }
        lore.add("&a左键 &7查看邮件内容");
        if (sent) {
            lore.add("&eQ &7从已发送列表移除");
        }
        Material material = plugin.settings().iconMaterial(mail.icon);
        return items.named(material, "&e" + mail.title, lore);
    }

    private String claimLabel(MailRecord mail) {
        if (mail.claimed == 1) {
            return "已领取";
        }
        if (mail.claimed == 3 || plugin.mail().expired(mail)) {
            return "已过期";
        }
        return "未领取";
    }

    private void goBack(Player player, MenuHolder holder) {
        if ("sent".equals(holder.backType)) {
            openSent(player, Math.max(1, holder.backPage));
        } else {
            openInbox(player, holder.backUnread, Math.max(1, holder.backPage));
        }
    }

    private void setScope(Player player, String scope) {
        plugin.drafts().load(player.getUniqueId()).thenAccept(draft -> {
            draft.broadcastScope = scope;
            plugin.drafts().save(draft).thenRun(() -> plugin.sync(() -> openAdvance(player)));
        });
    }

    private void setExpire(Player player, Integer days) {
        plugin.drafts().load(player.getUniqueId()).thenAccept(draft -> {
            draft.expireDays = days;
            plugin.drafts().save(draft).thenRun(() -> plugin.sync(() -> openAdvance(player)));
        });
    }

    private void returnAttachments(Player viewer, UUID owner, List<ItemStack> returned) {
        if (returned == null || returned.isEmpty()) {
            return;
        }
        Player ownerPlayer = Bukkit.getPlayer(owner);
        if (ownerPlayer != null) {
            MailService.give(ownerPlayer, returned);
        } else {
            plugin.drafts().storePending(owner, returned);
        }
    }

    public void deliverPending(Player player) {
        plugin.drafts().takePending(player.getUniqueId()).thenAccept(itemsBack -> plugin.sync(() -> MailService.give(player, itemsBack)));
        boolean bypass = player.hasPermission("tmail.admin.bypass.outdate");
        plugin.drafts().open(player.getUniqueId(), false, bypass).thenAccept(opened -> plugin.sync(() -> {
            if (opened.expired()) {
                MailService.give(player, opened.returned());
                plugin.messages().send(player, "draft-expired");
            }
        }));
    }

    private boolean canAdvance(Player player) {
        return plugin.permissions().has(player, "tmail.admin.send")
                || plugin.permissions().has(player, "tmail.admin.sendall")
                || plugin.permissions().has(player, "tmail.admin.signature")
                || plugin.permissions().has(player, "tmail.admin.schedule");
    }

    private Inventory create(MenuHolder holder, int size, String title) {
        Inventory inventory = Bukkit.createInventory(holder, size, Text.color(title));
        holder.inventory(inventory);
        ItemStack filler = items.filler();
        for (int i = 0; i < size; i++) {
            inventory.setItem(i, filler);
        }
        return inventory;
    }

    private List<Integer> mailSlots(String path) {
        return plugin.menuSettings().slots(path, List.of(10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34, 37, 38, 39, 40, 41, 42, 43));
    }

    private List<Integer> defaultHeads() {
        return List.of(10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34, 37, 38, 39, 40, 41, 42, 43);
    }

    private int maxPage(int total, int pageSize) {
        if (pageSize <= 0) {
            return 1;
        }
        return Math.max(1, (int) Math.ceil(total / (double) pageSize));
    }

    private Long mailAt(MenuHolder holder, int slot, List<Integer> slots) {
        int index = slots.indexOf(slot);
        if (index < 0 || index >= holder.mailIds.size()) {
            return null;
        }
        return holder.mailIds.get(index);
    }

    private void tellClaim(Player player, String result) {
        switch (result) {
            case "claimed" -> {
                plugin.messages().send(player, "claimed");
                plugin.sounds().play(player, "claim");
            }
            case "claimed-all" -> {
                plugin.messages().send(player, "claimed-all");
                plugin.sounds().play(player, "claim");
            }
            case "partial" -> {
                plugin.messages().send(player, "claimed-partial");
                plugin.sounds().play(player, "claim");
            }
            case "expired" -> {
                plugin.messages().send(player, "expired-claim");
                plugin.sounds().play(player, "error");
            }
            case "inspect" -> plugin.messages().send(player, "inspect-readonly");
            default -> plugin.messages().send(player, "claimed-none");
        }
    }

    private void deny(Player player) {
        plugin.messages().send(player, "no-permission");
        plugin.sounds().play(player, "error");
    }
}
