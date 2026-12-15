package net.toiletmc.tmail.api;

import net.toiletmc.tmail.TMailPlugin;
import net.toiletmc.tmail.model.MailRecord;
import net.toiletmc.tmail.model.PlayerRecord;
import net.toiletmc.tmail.model.SendRequest;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public final class TMailApiImpl implements TMailApi {
    private final TMailPlugin plugin;

    public TMailApiImpl(TMailPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public CompletableFuture<Integer> unreadCount(UUID player) {
        return plugin.mail().unread(player);
    }

    @Override
    public CompletableFuture<List<MailView>> inbox(UUID player) {
        return plugin.mail().inbox(player, false).thenApply(this::views);
    }

    @Override
    public CompletableFuture<List<MailView>> sent(UUID player) {
        return plugin.mail().sent(player).thenApply(this::views);
    }

    @Override
    public CompletableFuture<SendResult> send(UUID sender, UUID recipient, String title, String body, List<ItemStack> attachments) {
        CompletableFuture<SendResult> future = new CompletableFuture<>();
        plugin.identity().find(sender).thenAccept(senderRecord -> plugin.sync(() -> {
            if (senderRecord == null) {
                future.complete(SendResult.fail("missing-player"));
                return;
            }
            SendRequest request = base(sender, senderRecord.name, title, body, attachments, false);
            request.signature = senderRecord.name;
            request.recipients.add(recipient);
            plugin.mail().send(request, null, true, false, false).thenAccept(future::complete);
        }));
        return future;
    }

    @Override
    public CompletableFuture<SendResult> sendSystem(UUID operator, String signature, UUID recipient, String title, String body, List<ItemStack> attachments) {
        SendRequest request = base(operator == null ? net.toiletmc.tmail.service.MailService.CONSOLE_ID : operator,
                signature == null ? plugin.settings().serverSignature() : signature, title, body, attachments, true);
        request.signature = signature == null || signature.isBlank() ? plugin.settings().serverSignature() : signature;
        request.recipients.add(recipient);
        request.apiCall = true;
        return plugin.mail().send(request, null, true, false, false);
    }

    @Override
    public CompletableFuture<SendResult> broadcast(UUID operator, String signature, String title, String body, List<ItemStack> attachments) {
        CompletableFuture<SendResult> future = new CompletableFuture<>();
        plugin.mail().resolveScope("@all").thenAccept(recipients -> plugin.sync(() -> {
            SendRequest request = base(operator == null ? net.toiletmc.tmail.service.MailService.CONSOLE_ID : operator,
                    signature == null ? plugin.settings().serverSignature() : signature, title, body, attachments, true);
            request.signature = signature == null || signature.isBlank() ? plugin.settings().serverSignature() : signature;
            request.broadcast = true;
            for (PlayerRecord recipient : recipients) {
                request.recipients.add(recipient.uuid);
            }
            plugin.mail().send(request, null, true, true, false).thenAccept(future::complete);
        }));
        return future;
    }

    @Override
    public CompletableFuture<SendResult> sendTemplate(String template, String target, Map<String, String> variables) {
        return plugin.mail().sendTemplate(template, target, variables, null, plugin.settings().serverSignature());
    }

    @Override
    public CompletableFuture<Long> schedule(UUID owner, long sendAt, UUID recipient, String title, String body, String signature, List<ItemStack> attachments) {
        net.toiletmc.tmail.model.MailDraft draft = plugin.drafts().fresh(owner == null ? net.toiletmc.tmail.service.MailService.CONSOLE_ID : owner);
        draft.receiverUuid = recipient;
        draft.title = title;
        draft.body = body;
        draft.signature = signature;
        draft.items = attachments == null ? new ArrayList<>() : new ArrayList<>(attachments);
        return plugin.schedules().create(draft.playerUuid, "api", draft, sendAt, signature != null);
    }

    @Override
    public CompletableFuture<Boolean> markRead(UUID player, long mailId) {
        CompletableFuture<Boolean> future = new CompletableFuture<>();
        plugin.mail().find(mailId).thenAccept(mail -> {
            if (mail == null || !player.equals(mail.recipientUuid)) {
                future.complete(false);
                return;
            }
            plugin.mail().markRead(mailId, player).thenAccept(ignored -> future.complete(true));
        });
        return future;
    }

    @Override
    public CompletableFuture<Boolean> claim(UUID player, long mailId) {
        CompletableFuture<Boolean> future = new CompletableFuture<>();
        plugin.sync(() -> {
            Player online = Bukkit.getPlayer(player);
            if (online == null) {
                future.complete(false);
                return;
            }
            plugin.mail().claim(online, mailId, false, result -> future.complete("claimed".equals(result) || "partial".equals(result)));
        });
        return future;
    }

    @Override
    public CompletableFuture<Boolean> delete(UUID player, long mailId) {
        CompletableFuture<Boolean> future = new CompletableFuture<>();
        plugin.sync(() -> {
            Player online = Bukkit.getPlayer(player);
            if (online == null) {
                future.complete(false);
                return;
            }
            plugin.mail().delete(online, mailId, result -> future.complete("deleted".equals(result)));
        });
        return future;
    }

    private SendRequest base(UUID sender, String senderName, String title, String body, List<ItemStack> attachments, boolean system) {
        SendRequest request = new SendRequest();
        request.senderUuid = sender;
        request.senderName = senderName;
        request.operatorUuid = sender;
        request.operatorName = senderName;
        request.title = title;
        request.body = body;
        request.icon = plugin.settings().defaultIcon();
        if (attachments != null) {
            request.attachments.addAll(attachments);
        }
        request.systemMail = system;
        request.apiCall = true;
        request.skipPermission = true;
        return request;
    }

    private List<MailView> views(List<MailRecord> mails) {
        List<MailView> views = new ArrayList<>();
        for (MailRecord mail : mails) {
            views.add(plugin.mail().toView(mail));
        }
        return views;
    }
}
