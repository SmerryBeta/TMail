package net.toiletmc.tmail.api;

import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public interface TMailApi {
    CompletableFuture<Integer> unreadCount(UUID player);

    CompletableFuture<List<MailView>> inbox(UUID player);

    CompletableFuture<List<MailView>> sent(UUID player);

    CompletableFuture<SendResult> send(UUID sender, UUID recipient, String title, String body, List<ItemStack> attachments);

    CompletableFuture<SendResult> sendSystem(UUID operator, String signature, UUID recipient, String title, String body, List<ItemStack> attachments);

    CompletableFuture<SendResult> broadcast(UUID operator, String signature, String title, String body, List<ItemStack> attachments);

    CompletableFuture<SendResult> sendTemplate(String template, String target, Map<String, String> variables);

    CompletableFuture<Long> schedule(UUID owner, long sendAt, UUID recipient, String title, String body, String signature, List<ItemStack> attachments);

    CompletableFuture<Boolean> markRead(UUID player, long mailId);

    CompletableFuture<Boolean> claim(UUID player, long mailId);

    CompletableFuture<Boolean> delete(UUID player, long mailId);
}
