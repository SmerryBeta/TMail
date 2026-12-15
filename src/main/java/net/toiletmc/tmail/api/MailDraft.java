package net.toiletmc.tmail.api;

import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class MailDraft {
    private UUID receiver;
    private String receiverName;
    private String title;
    private String icon;
    private String body;
    private String signature;
    private Integer expireDays;
    private String broadcastScope;
    private List<ItemStack> attachments = new ArrayList<>();

    public UUID receiver() {
        return receiver;
    }

    public void receiver(UUID receiver) {
        this.receiver = receiver;
    }

    public String receiverName() {
        return receiverName;
    }

    public void receiverName(String receiverName) {
        this.receiverName = receiverName;
    }

    public String title() {
        return title;
    }

    public void title(String title) {
        this.title = title;
    }

    public String icon() {
        return icon;
    }

    public void icon(String icon) {
        this.icon = icon;
    }

    public String body() {
        return body;
    }

    public void body(String body) {
        this.body = body;
    }

    public String signature() {
        return signature;
    }

    public void signature(String signature) {
        this.signature = signature;
    }

    public Integer expireDays() {
        return expireDays;
    }

    public void expireDays(Integer expireDays) {
        this.expireDays = expireDays;
    }

    public String broadcastScope() {
        return broadcastScope;
    }

    public void broadcastScope(String broadcastScope) {
        this.broadcastScope = broadcastScope;
    }

    public List<ItemStack> attachments() {
        return attachments;
    }

    public void attachments(List<ItemStack> attachments) {
        this.attachments = attachments == null ? new ArrayList<>() : new ArrayList<>(attachments);
    }
}
