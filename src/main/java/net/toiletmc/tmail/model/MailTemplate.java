package net.toiletmc.tmail.model;

import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class MailTemplate {
    public String name;
    public String sender;
    public String title;
    public String icon;
    public String body;
    public int expireDays;
    public Map<String, String> defaults = new LinkedHashMap<>();
    public List<ItemStack> attachments = new ArrayList<>();
}
