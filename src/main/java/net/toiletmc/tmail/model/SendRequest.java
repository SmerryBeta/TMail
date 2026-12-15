package net.toiletmc.tmail.model;

import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class SendRequest {
    public UUID senderUuid;
    public String senderName;
    public UUID operatorUuid;
    public String operatorName;
    public String signature;
    public List<UUID> recipients = new ArrayList<>();
    public String title;
    public String body;
    public String icon;
    public List<ItemStack> attachments = new ArrayList<>();
    public boolean systemMail;
    public boolean allowReply = true;
    public UUID replyUuid;
    public Integer expireDays;
    public boolean broadcast;
    public boolean skipPermission;
    public boolean apiCall;
}
