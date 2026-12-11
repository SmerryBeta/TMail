package net.tmail.command;

import net.tmail.TMailPlugin;
import net.tmail.model.PlayerRecord;
import net.tmail.model.ScheduledMail;
import net.tmail.model.SendRequest;
import net.tmail.service.MailService;
import net.tmail.util.Text;
import net.tmail.util.TimeFormat;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class TMailCommand implements CommandExecutor, TabCompleter {
    private final TMailPlugin plugin;
    private final HelpCatalog help = new HelpCatalog();

    public TMailCommand(TMailPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            if (!(sender instanceof Player player)) {
                plugin.messages().send(sender, "player-only");
                return true;
            }
            if (!require(sender, "tmail.use")) {
                return true;
            }
            plugin.menusGui().openMain(player);
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "help" -> showHelp(sender, args);
            case "draft" -> playerOnly(sender, "tmail.draft", player -> plugin.menusGui().openDraft(player));
            case "inbox" -> inbox(sender, args);
            case "sent" -> sent(sender, args);
            case "send" -> send(sender, args);
            case "read" -> read(sender, args);
            case "claim" -> claim(sender, args);
            case "claimall" -> playerOnly(sender, "tmail.claim", player -> plugin.mail().claimAll(player, result -> plugin.sync(() -> {
                if ("claimed-all".equals(result)) {
                    plugin.messages().send(player, "claimed-all");
                } else if ("partial".equals(result)) {
                    plugin.messages().send(player, "claimed-partial");
                } else {
                    plugin.messages().send(player, "claimed-none");
                }
                plugin.sounds().play(player, "claim");
            })));
            case "readall" -> playerOnly(sender, "tmail.read", player -> plugin.mail().markAllRead(player.getUniqueId())
                    .thenRun(() -> plugin.sync(() -> plugin.messages().send(player, "marked-all-read"))));
            case "delete" -> delete(sender, args);
            case "reply" -> reply(sender, args);
            case "search" -> search(sender, args);
            case "unread" -> unread(sender);
            case "admin" -> admin(sender, args);
            case "reload" -> {
                if (require(sender, "tmail.admin.reload")) {
                    plugin.reloadAll();
                    plugin.messages().send(sender, "reloaded");
                }
            }
            default -> plugin.messages().send(sender, "unknown-command");
        }
        return true;
    }

    private void showHelp(CommandSender sender, String[] args) {
        if (!require(sender, "tmail.help")) {
            return;
        }
        List<HelpCatalog.Entry> visible = new ArrayList<>();
        for (HelpCatalog.Entry entry : help.entries()) {
            if (plugin.access().allows(sender, entry.permission())) {
                visible.add(entry);
            }
        }
        int pageSize = 8;
        int pages = Math.max(1, (int) Math.ceil(visible.size() / (double) pageSize));
        int page = 1;
        if (args.length >= 2) {
            try {
                page = Integer.parseInt(args[1]);
            } catch (NumberFormatException ex) {
                plugin.messages().send(sender, "page-invalid");
                return;
            }
        }
        page = Math.min(Math.max(1, page), pages);
        if (visible.isEmpty()) {
            plugin.messages().send(sender, "help-empty");
            return;
        }
        plugin.messages().sendRaw(sender, Text.apply(plugin.messages().raw("help-header"),
                "%page%", String.valueOf(page), "%pages%", String.valueOf(pages)));
        int start = (page - 1) * pageSize;
        for (int i = start; i < Math.min(visible.size(), start + pageSize); i++) {
            HelpCatalog.Entry entry = visible.get(i);
            plugin.messages().sendRaw(sender, Text.apply(plugin.messages().raw("help-line"),
                    "%usage%", entry.usage(), "%description%", entry.description()));
        }
    }

    private void inbox(CommandSender sender, String[] args) {
        playerOnly(sender, "tmail.inbox", player -> {
            boolean unread = true;
            int page = 1;
            for (int i = 1; i < args.length; i++) {
                if (args[i].equalsIgnoreCase("all")) {
                    unread = false;
                } else if (args[i].equalsIgnoreCase("unread")) {
                    unread = true;
                } else {
                    try {
                        page = Integer.parseInt(args[i]);
                    } catch (NumberFormatException ex) {
                        plugin.messages().send(player, "page-invalid");
                        return;
                    }
                }
            }
            plugin.menusGui().openInbox(player, unread, page);
        });
    }

    private void sent(CommandSender sender, String[] args) {
        playerOnly(sender, "tmail.sent", player -> {
            int page = 1;
            if (args.length >= 2) {
                try {
                    page = Integer.parseInt(args[1]);
                } catch (NumberFormatException ex) {
                    plugin.messages().send(player, "page-invalid");
                    return;
                }
            }
            plugin.menusGui().openSent(player, page);
        });
    }

    private void send(CommandSender sender, String[] args) {
        playerOnly(sender, "tmail.send", player -> {
            if (args.length < 3) {
                plugin.messages().send(player, "usage", "%usage%", "/tmail send <玩家> <内容>");
                return;
            }
            String target = args[1];
            String content = join(args, 2);
            plugin.search().resolve(target).thenAccept(record -> plugin.sync(() -> {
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
                SendRequest request = new SendRequest();
                request.senderUuid = player.getUniqueId();
                request.senderName = player.getName();
                request.operatorUuid = player.getUniqueId();
                request.operatorName = player.getName();
                request.signature = player.getName();
                request.recipients.add(record.uuid);
                request.title = plugin.settings().defaultTitle();
                request.body = content;
                request.icon = plugin.settings().defaultIcon();
                plugin.mail().send(request, player,
                        player.hasPermission("tmail.admin.bypass.cooldown"),
                        player.hasPermission("tmail.admin.bypass.limit"),
                        true).thenAccept(result -> plugin.sync(() -> {
                    if (result.success()) {
                        plugin.messages().send(player, "sent");
                        plugin.sounds().play(player, "send-success");
                    } else {
                        plugin.menusGui().tellSendFailure(player, result.message());
                        plugin.sounds().play(player, "send-fail");
                    }
                }));
            }));
        });
    }

    private void read(CommandSender sender, String[] args) {
        playerOnly(sender, "tmail.read", player -> {
            Long id = parseId(player, args, 1);
            if (id == null) {
                return;
            }
            plugin.mail().find(id).thenAccept(mail -> plugin.sync(() -> {
                if (mail == null || (!player.getUniqueId().equals(mail.recipientUuid) && !player.getUniqueId().equals(mail.senderUuid))) {
                    plugin.messages().send(player, "not-your-mail");
                    return;
                }
                boolean inspect = !player.getUniqueId().equals(mail.recipientUuid);
                plugin.menusGui().openDetail(player, id, inspect, inspect, "inbox", 1, false);
                plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                    if (player.isOnline()) {
                        plugin.books().openPreview(player, mail);
                    }
                }, 4L);
                plugin.messages().send(player, "read");
            }));
        });
    }

    private void claim(CommandSender sender, String[] args) {
        playerOnly(sender, "tmail.claim", player -> {
            Long id = parseId(player, args, 1);
            if (id == null) {
                return;
            }
            plugin.mail().claim(player, id, false, result -> plugin.sync(() -> {
                switch (result) {
                    case "claimed" -> plugin.messages().send(player, "claimed");
                    case "partial" -> plugin.messages().send(player, "claimed-partial");
                    case "expired" -> plugin.messages().send(player, "expired-claim");
                    default -> plugin.messages().send(player, "claimed-none");
                }
                plugin.sounds().play(player, "claim");
            }));
        });
    }

    private void delete(CommandSender sender, String[] args) {
        playerOnly(sender, "tmail.delete", player -> {
            Long id = parseId(player, args, 1);
            if (id == null) {
                return;
            }
            plugin.mail().delete(player, id, result -> plugin.sync(() -> {
                if ("attachments".equals(result)) {
                    plugin.messages().send(player, "delete-attachments");
                } else if ("deleted".equals(result)) {
                    plugin.messages().send(player, "deleted");
                    plugin.sounds().play(player, "delete");
                } else {
                    plugin.messages().send(player, "not-your-mail");
                }
            }));
        });
    }

    private void reply(CommandSender sender, String[] args) {
        playerOnly(sender, "tmail.reply", player -> {
            if (args.length < 3) {
                plugin.messages().send(player, "usage", "%usage%", "/tmail reply <编号> <内容>");
                return;
            }
            Long id = parseId(player, args, 1);
            if (id == null) {
                return;
            }
            plugin.mail().reply(player, id, join(args, 2)).thenAccept(result -> plugin.sync(() -> {
                if (result.success()) {
                    plugin.messages().send(player, "sent");
                    plugin.sounds().play(player, "reply");
                } else if ("reply-denied".equals(result.message())) {
                    plugin.messages().send(player, "reply-denied");
                } else if ("missing".equals(result.message())) {
                    plugin.messages().send(player, "not-your-mail");
                } else {
                    plugin.menusGui().tellSendFailure(player, result.message());
                }
            }));
        });
    }

    private void search(CommandSender sender, String[] args) {
        if (!require(sender, "tmail.search")) {
            return;
        }
        if (args.length < 2) {
            plugin.messages().send(sender, "usage", "%usage%", "/tmail search <名称>");
            return;
        }
        String query = join(args, 1);
        Player player = sender instanceof Player online ? online : null;
        plugin.search().search(player == null ? null : player.getUniqueId(), query).thenAccept(records -> plugin.sync(() -> {
            if (records.isEmpty()) {
                plugin.messages().send(sender, "search-empty");
                return;
            }
            plugin.messages().send(sender, "search-result", "%count%", String.valueOf(records.size()));
            for (PlayerRecord record : records) {
                boolean onlineNow = Bukkit.getPlayer(record.uuid) != null;
                String status = onlineNow ? "当前在线" : TimeFormat.absolute(record.lastSeen) + " (" + TimeFormat.relative(record.lastSeen) + ")";
                String kind = record.premium ? "正版" : "非正版";
                String extra = record.superseded() ? " 已被正版身份取代" : "";
                plugin.messages().sendRaw(sender, "&e" + record.name + " &7" + status + " &7" + kind + " &7发送 " + record.sendCount + extra);
            }
            if (player != null) {
                plugin.menusGui().openRecipients(player, 1, query);
                plugin.sounds().play(player, "search");
            }
        }));
    }

    private void unread(CommandSender sender) {
        if (!require(sender, "tmail.unread")) {
            return;
        }
        if (!(sender instanceof Player player)) {
            plugin.messages().send(sender, "player-only");
            return;
        }
        plugin.mail().unread(player.getUniqueId()).thenAccept(count -> plugin.sync(() ->
                plugin.messages().send(player, "unread-count", "%count%", String.valueOf(count))));
    }

    private void admin(CommandSender sender, String[] args) {
        if (args.length < 2) {
            plugin.messages().send(sender, "usage", "%usage%", "/tmail admin <子命令>");
            return;
        }
        String sub = args[1].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "send" -> adminSend(sender, args, false);
            case "sendall" -> adminSend(sender, args, true);
            case "inbox" -> adminInbox(sender, args);
            case "outbox" -> adminOutbox(sender, args);
            case "draft" -> adminDraft(sender, args);
            case "check" -> adminCheck(sender, args);
            case "save" -> adminSave(sender, args);
            case "template" -> adminTemplate(sender, args);
            case "players" -> adminPlayers(sender, args);
            case "timed" -> adminTimed(sender);
            case "cancel" -> adminCancel(sender, args);
            case "reload" -> {
                if (require(sender, "tmail.admin.reload")) {
                    plugin.reloadAll();
                    plugin.messages().send(sender, "reloaded");
                }
            }
            default -> plugin.messages().send(sender, "unknown-command");
        }
    }

    private void adminSend(CommandSender sender, String[] args, boolean all) {
        if (!require(sender, all ? "tmail.admin.sendall" : "tmail.admin.send")) {
            return;
        }
        int index = 2;
        String signature = plugin.settings().serverSignature();
        if (args.length > index + 1 && args[index].equalsIgnoreCase("--from")) {
            signature = signatureArg(sender, args[index + 1]);
            index += 2;
        }
        if ((!all && args.length <= index + 1) || (all && args.length <= index)) {
            plugin.messages().send(sender, "usage", "%usage%", all
                    ? "/tmail admin sendall [--from <署名>] <内容>"
                    : "/tmail admin send <玩家> [--from <署名>] <内容>");
            return;
        }
        String resolvedTarget = null;
        if (!all) {
            resolvedTarget = args[index++];
            if (args.length > index + 1 && args[index].equalsIgnoreCase("--from")) {
                signature = signatureArg(sender, args[index + 1]);
                index += 2;
            }
            if (args.length <= index) {
                plugin.messages().send(sender, "usage", "%usage%", "/tmail admin send <玩家> [--from <署名>] <内容>");
                return;
            }
        }
        String target = resolvedTarget;
        String content = join(args, index);
        String finalSignature = signature;
        SendRequest request = new SendRequest();
        if (sender instanceof Player player) {
            request.senderUuid = player.getUniqueId();
            request.senderName = player.getName();
            request.operatorUuid = player.getUniqueId();
            request.operatorName = player.getName();
        } else {
            request.senderUuid = MailService.CONSOLE_ID;
            request.senderName = finalSignature;
            request.operatorUuid = MailService.CONSOLE_ID;
            request.operatorName = "Console";
        }
        request.signature = finalSignature;
        request.title = plugin.settings().defaultTitle();
        request.body = content;
        request.icon = plugin.settings().defaultIcon();
        request.systemMail = true;
        request.broadcast = all;
        if (sender instanceof Player player && player.hasPermission("tmail.admin.attach")) {
            plugin.drafts().load(player.getUniqueId()).thenAccept(draft -> plugin.sync(() -> {
                request.attachments = draft.attachmentCopies();
                request.expireDays = draft.expireDays;
                dispatchAdmin(sender, request, target, all);
            }));
            return;
        }
        dispatchAdmin(sender, request, target, all);
    }

    private String signatureArg(CommandSender sender, String requested) {
        if (!plugin.access().allows(sender, "tmail.admin.signature")) {
            return plugin.settings().serverSignature();
        }
        return requested;
    }

    private void dispatchAdmin(CommandSender sender, SendRequest request, String target, boolean all) {
        if (all) {
            plugin.mail().resolveScope("@all").thenAccept(recipients -> plugin.sync(() -> {
                for (PlayerRecord recipient : recipients) {
                    request.recipients.add(recipient.uuid);
                }
                plugin.mail().send(request, sender instanceof Player player ? player : null, true,
                        !(sender instanceof Player player) || player.hasPermission("tmail.admin.bypass.limit"), false)
                        .thenAccept(result -> plugin.sync(() -> {
                            if (result.success()) {
                                plugin.messages().send(sender, "broadcast-sent", "%count%", String.valueOf(result.count()));
                                if (sender instanceof Player player) {
                                    plugin.sounds().play(player, "send-success");
                                }
                            } else {
                                plugin.messages().send(sender, "send-failed", "%reason%", result.message());
                            }
                        }));
            }));
            return;
        }
        plugin.search().resolve(target).thenAccept(record -> plugin.sync(() -> {
            if (record == null) {
                plugin.messages().send(sender, "not-found-player");
                return;
            }
            if (record.superseded()) {
                plugin.messages().send(sender, "superseded");
                return;
            }
            request.recipients.add(record.uuid);
            plugin.mail().send(request, sender instanceof Player player ? player : null, true,
                    !(sender instanceof Player online) || online.hasPermission("tmail.admin.bypass.limit"), false)
                    .thenAccept(result -> plugin.sync(() -> {
                        if (result.success()) {
                            plugin.messages().send(sender, "sent");
                        } else {
                            plugin.messages().send(sender, "send-failed", "%reason%", result.message());
                        }
                    }));
        }));
    }

    private void adminInbox(CommandSender sender, String[] args) {
        if (!require(sender, "tmail.admin.inspect")) {
            return;
        }
        if (!(sender instanceof Player player)) {
            plugin.messages().send(sender, "player-only");
            return;
        }
        if (args.length < 3) {
            plugin.messages().send(sender, "usage", "%usage%", "/tmail admin inbox <玩家> [all|unread]");
            return;
        }
        boolean unread = args.length >= 4 && args[3].equalsIgnoreCase("unread");
        plugin.search().resolve(args[2]).thenAccept(record -> plugin.sync(() -> {
            if (record == null) {
                plugin.messages().send(player, "not-found-player");
                return;
            }
            plugin.menusGui().openInbox(player, record.uuid, record.name, unread, 1, true);
            plugin.messages().send(player, "inspect-readonly");
        }));
    }

    private void adminOutbox(CommandSender sender, String[] args) {
        if (!require(sender, "tmail.admin.inspect")) {
            return;
        }
        if (!(sender instanceof Player player)) {
            plugin.messages().send(sender, "player-only");
            return;
        }
        if (args.length < 3) {
            plugin.messages().send(sender, "usage", "%usage%", "/tmail admin outbox <玩家|server>");
            return;
        }
        if (args[2].equalsIgnoreCase("server")) {
            plugin.menusGui().openSent(player, player.getUniqueId(), "server", 1, true, true);
            return;
        }
        plugin.search().resolve(args[2]).thenAccept(record -> plugin.sync(() -> {
            if (record == null) {
                plugin.messages().send(player, "not-found-player");
                return;
            }
            plugin.menusGui().openSent(player, record.uuid, record.name, 1, true, false);
            plugin.messages().send(player, "inspect-readonly");
        }));
    }

    private void adminDraft(CommandSender sender, String[] args) {
        if (!require(sender, "tmail.admin.inspect")) {
            return;
        }
        if (!(sender instanceof Player player)) {
            plugin.messages().send(sender, "player-only");
            return;
        }
        if (args.length < 3) {
            plugin.messages().send(sender, "usage", "%usage%", "/tmail admin draft <玩家>");
            return;
        }
        Player target = Bukkit.getPlayerExact(args[2]);
        if (target == null) {
            plugin.messages().send(player, "check-offline");
            return;
        }
        plugin.menusGui().openDraft(player, target.getUniqueId(), true);
    }

    private void adminCheck(CommandSender sender, String[] args) {
        if (!require(sender, "tmail.admin.check")) {
            return;
        }
        if (args.length < 3) {
            plugin.messages().send(sender, "usage", "%usage%", "/tmail admin check <玩家>");
            return;
        }
        Player target = Bukkit.getPlayerExact(args[2]);
        if (target == null) {
            plugin.messages().send(sender, "check-offline");
            return;
        }
        plugin.notifyUnread(target);
        plugin.mail().unread(target.getUniqueId()).thenAccept(count -> plugin.sync(() -> {
            plugin.messages().send(sender, "check-done", "%name%", target.getName());
            plugin.messages().send(sender, "unread-count", "%count%", String.valueOf(count));
        }));
    }

    private void adminSave(CommandSender sender, String[] args) {
        if (!require(sender, "tmail.admin.template")) {
            return;
        }
        if (!(sender instanceof Player player)) {
            plugin.messages().send(sender, "player-only");
            return;
        }
        if (args.length < 3) {
            plugin.messages().send(sender, "usage", "%usage%", "/tmail admin save <模板名>");
            return;
        }
        plugin.drafts().load(player.getUniqueId()).thenAccept(draft -> {
            try {
                plugin.templates().save(args[2], draft, draft.signature);
                plugin.sync(() -> plugin.messages().send(player, "template-saved"));
            } catch (Exception ex) {
                plugin.sync(() -> plugin.messages().send(player, "send-failed", "%reason%", ex.getMessage()));
            }
        });
    }

    private void adminTemplate(CommandSender sender, String[] args) {
        if (!require(sender, "tmail.admin.template")) {
            return;
        }
        if (args.length < 4) {
            plugin.messages().send(sender, "usage", "%usage%", "/tmail admin template <模板名> <对象> [变量=值...]");
            return;
        }
        Map<String, String> variables = new LinkedHashMap<>();
        for (int i = 4; i < args.length; i++) {
            int split = args[i].indexOf('=');
            if (split > 0) {
                variables.put(args[i].substring(0, split), args[i].substring(split + 1));
            }
        }
        var operator = sender instanceof Player player ? player.getUniqueId() : MailService.CONSOLE_ID;
        plugin.mail().sendTemplate(args[2], args[3], variables, operator, sender.getName()).thenAccept(result -> plugin.sync(() -> {
            if (result.success()) {
                plugin.messages().send(sender, "template-sent", "%count%", String.valueOf(result.count()));
            } else if (result.message() != null && result.message().startsWith("variable:")) {
                plugin.messages().send(sender, "template-variable", "%name%", result.message().substring("variable:".length()));
            } else if ("template-missing".equals(result.message())) {
                plugin.messages().send(sender, "template-missing");
            } else {
                plugin.messages().send(sender, "send-failed", "%reason%", result.message());
            }
        }));
    }

    private void adminPlayers(CommandSender sender, String[] args) {
        if (!require(sender, "tmail.admin.sendall")) {
            return;
        }
        if (args.length < 3) {
            plugin.messages().send(sender, "usage", "%usage%", "/tmail admin players <对象>");
            return;
        }
        String scope = join(args, 2);
        plugin.mail().resolveScope(scope).thenAccept(records -> plugin.sync(() -> {
            plugin.messages().send(sender, records.isEmpty() ? "players-empty" : "players-preview", "%count%", String.valueOf(records.size()));
            for (PlayerRecord record : records) {
                plugin.messages().sendRaw(sender, "&e" + record.name);
            }
            if (sender instanceof Player player) {
                plugin.menusGui().openRecipientPreview(player, records, 1);
            }
        }));
    }

    private void adminTimed(CommandSender sender) {
        if (!require(sender, "tmail.admin.schedule")) {
            return;
        }
        plugin.schedules().pending().thenAccept(list -> plugin.sync(() -> {
            if (list.isEmpty()) {
                plugin.messages().send(sender, "schedule-empty");
            }
            for (ScheduledMail mail : list) {
                plugin.messages().send(sender, "schedule-list", "%id%", String.valueOf(mail.id), "%time%", TimeFormat.absolute(mail.sendAt));
            }
            if (sender instanceof Player player) {
                plugin.menusGui().openSchedules(player);
            }
        }));
    }

    private void adminCancel(CommandSender sender, String[] args) {
        if (!require(sender, "tmail.admin.schedule")) {
            return;
        }
        if (args.length < 3) {
            plugin.messages().send(sender, "usage", "%usage%", "/tmail admin cancel <任务编号>");
            return;
        }
        try {
            long id = Long.parseLong(args[2]);
            plugin.schedules().cancel(id).thenAccept(cancelled -> plugin.sync(() ->
                    plugin.messages().send(sender, cancelled ? "schedule-cancelled" : "schedule-missing", "%id%", String.valueOf(id))));
        } catch (NumberFormatException ex) {
            plugin.messages().send(sender, "mail-id-invalid");
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> result = new ArrayList<>();
        if (args.length == 1) {
            add(result, sender, args[0], "help", "tmail.help");
            add(result, sender, args[0], "draft", "tmail.draft");
            add(result, sender, args[0], "inbox", "tmail.inbox");
            add(result, sender, args[0], "sent", "tmail.sent");
            add(result, sender, args[0], "send", "tmail.send");
            add(result, sender, args[0], "read", "tmail.read");
            add(result, sender, args[0], "claim", "tmail.claim");
            add(result, sender, args[0], "claimall", "tmail.claim");
            add(result, sender, args[0], "readall", "tmail.read");
            add(result, sender, args[0], "delete", "tmail.delete");
            add(result, sender, args[0], "reply", "tmail.reply");
            add(result, sender, args[0], "search", "tmail.search");
            add(result, sender, args[0], "unread", "tmail.unread");
            if (plugin.permissions().anyAdmin(sender) || plugin.access().allows(sender, "tmail.admin.send")) {
                if (hasAnyAdmin(sender)) {
                    addRaw(result, args[0], "admin");
                }
            }
            return result;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("admin")) {
            add(result, sender, args[1], "send", "tmail.admin.send");
            add(result, sender, args[1], "sendall", "tmail.admin.sendall");
            add(result, sender, args[1], "inbox", "tmail.admin.inspect");
            add(result, sender, args[1], "outbox", "tmail.admin.inspect");
            add(result, sender, args[1], "draft", "tmail.admin.inspect");
            add(result, sender, args[1], "check", "tmail.admin.check");
            add(result, sender, args[1], "save", "tmail.admin.template");
            add(result, sender, args[1], "template", "tmail.admin.template");
            add(result, sender, args[1], "players", "tmail.admin.sendall");
            add(result, sender, args[1], "timed", "tmail.admin.schedule");
            add(result, sender, args[1], "cancel", "tmail.admin.schedule");
            add(result, sender, args[1], "reload", "tmail.admin.reload");
            return result;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("inbox") && plugin.access().allows(sender, "tmail.inbox")) {
            addRaw(result, args[1], "all");
            addRaw(result, args[1], "unread");
            return result;
        }
        if (args.length >= 2 && needsPlayerName(args)) {
            String prefix = args[args.length - 1].toLowerCase(Locale.ROOT);
            for (Player player : Bukkit.getOnlinePlayers()) {
                if (player.getName().toLowerCase(Locale.ROOT).startsWith(prefix)) {
                    result.add(player.getName());
                }
            }
        }
        return result;
    }

    private boolean needsPlayerName(String[] args) {
        String sub = args[0].toLowerCase(Locale.ROOT);
        if (List.of("send", "search").contains(sub) && args.length == 2) {
            return true;
        }
        if (sub.equals("admin") && args.length == 3) {
            return List.of("send", "inbox", "outbox", "draft", "check").contains(args[1].toLowerCase(Locale.ROOT));
        }
        return false;
    }

    private boolean hasAnyAdmin(CommandSender sender) {
        return plugin.access().allows(sender, "tmail.admin.send")
                || plugin.access().allows(sender, "tmail.admin.sendall")
                || plugin.access().allows(sender, "tmail.admin.inspect")
                || plugin.access().allows(sender, "tmail.admin.template")
                || plugin.access().allows(sender, "tmail.admin.schedule")
                || plugin.access().allows(sender, "tmail.admin.check")
                || plugin.access().allows(sender, "tmail.admin.reload");
    }

    private void add(List<String> result, CommandSender sender, String prefix, String value, String permission) {
        if (plugin.access().allows(sender, permission)) {
            addRaw(result, prefix, value);
        }
    }

    private void addRaw(List<String> result, String prefix, String value) {
        if (value.startsWith(prefix.toLowerCase(Locale.ROOT))) {
            result.add(value);
        }
    }

    private boolean require(CommandSender sender, String permission) {
        if (plugin.access().allows(sender, permission)) {
            return true;
        }
        plugin.messages().send(sender, "no-permission");
        if (sender instanceof Player player) {
            plugin.sounds().play(player, "error");
        }
        return false;
    }

    private void playerOnly(CommandSender sender, String permission, java.util.function.Consumer<Player> action) {
        if (!(sender instanceof Player player)) {
            plugin.messages().send(sender, "player-only");
            return;
        }
        if (!require(player, permission)) {
            return;
        }
        action.accept(player);
    }

    private Long parseId(Player player, String[] args, int index) {
        if (args.length <= index) {
            plugin.messages().send(player, "mail-id-invalid");
            return null;
        }
        try {
            return Long.parseLong(args[index]);
        } catch (NumberFormatException ex) {
            plugin.messages().send(player, "mail-id-invalid");
            return null;
        }
    }

    private String join(String[] args, int start) {
        StringBuilder builder = new StringBuilder();
        for (int i = start; i < args.length; i++) {
            if (i > start) {
                builder.append(' ');
            }
            builder.append(args[i]);
        }
        return builder.toString();
    }
}
