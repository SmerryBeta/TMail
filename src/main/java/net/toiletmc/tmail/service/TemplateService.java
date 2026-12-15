package net.toiletmc.tmail.service;

import net.toiletmc.tmail.model.MailDraft;
import net.toiletmc.tmail.model.MailTemplate;
import net.toiletmc.tmail.storage.ItemCodec;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class TemplateService {
    private static final Pattern VARIABLE = Pattern.compile("\\$\\{([^}]+)}");
    private final JavaPlugin plugin;

    public TemplateService(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public void ensureDefaults() {
        File dir = directory();
        dir.mkdirs();
        File example = new File(dir, "example.yml");
        if (!example.exists()) {
            plugin.saveResource("templates/example.yml", false);
            File saved = new File(plugin.getDataFolder(), "templates/example.yml");
            if (saved.exists() && !example.exists()) {
                saved.renameTo(example);
            }
        }
    }

    public File directory() {
        return new File(plugin.getDataFolder(), "templates");
    }

    public void save(String name, MailDraft draft, String signature) throws Exception {
        File file = file(name);
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("sender", signature == null ? "" : signature);
        yaml.set("title", draft.title);
        yaml.set("icon", draft.icon);
        yaml.set("body", draft.body);
        yaml.set("expire-days", draft.expireDays == null ? -1 : draft.expireDays);
        List<String> attachments = new ArrayList<>();
        if (draft.items != null) {
            for (ItemStack item : draft.items) {
                if (item != null && !item.getType().isAir()) {
                    attachments.add(ItemCodec.toBase64(List.of(item)));
                }
            }
        }
        yaml.set("attachments", attachments);
        yaml.save(file);
    }

    public MailTemplate load(String name) {
        File file = file(name);
        if (!file.exists()) {
            return null;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        MailTemplate template = new MailTemplate();
        template.name = name;
        template.sender = yaml.getString("sender", "");
        template.title = yaml.getString("title", "未命名邮件");
        template.icon = yaml.getString("icon", "BOOK");
        template.body = yaml.getString("body", "");
        template.expireDays = yaml.getInt("expire-days", -1);
        ConfigurationSection variables = yaml.getConfigurationSection("variables");
        if (variables != null) {
            for (String key : variables.getKeys(false)) {
                template.defaults.put(key, scalarDefault(variables, key));
            }
        }
        for (String encoded : yaml.getStringList("attachments")) {
            template.attachments.addAll(ItemCodec.fromBase64(encoded));
        }
        return template;
    }

    public ApplyResult apply(MailTemplate template, Map<String, String> variables) {
        String title = replace(template.title, template, variables);
        if (title == null) {
            return ApplyResult.missing(missingName(template.title, template, variables));
        }
        String body = replace(template.body, template, variables);
        if (body == null) {
            return ApplyResult.missing(missingName(template.body, template, variables));
        }
        String sender = replace(template.sender == null ? "" : template.sender, template, variables);
        if (sender == null) {
            return ApplyResult.missing(missingName(template.sender, template, variables));
        }
        return ApplyResult.ok(title, body, sender);
    }

    private String replace(String input, MailTemplate template, Map<String, String> variables) {
        if (input == null) {
            return "";
        }
        Matcher matcher = VARIABLE.matcher(input);
        StringBuffer buffer = new StringBuffer();
        while (matcher.find()) {
            String key = matcher.group(1);
            String value = supplied(variables, key);
            if (value == null) {
                value = template.defaults.get(key);
            }
            if (value == null) {
                return null;
            }
            matcher.appendReplacement(buffer, Matcher.quoteReplacement(value));
        }
        matcher.appendTail(buffer);
        return buffer.toString();
    }

    private String missingName(String input, MailTemplate template, Map<String, String> variables) {
        if (input == null) {
            return "unknown";
        }
        Matcher matcher = VARIABLE.matcher(input);
        while (matcher.find()) {
            String key = matcher.group(1);
            String value = supplied(variables, key);
            if (value == null) {
                value = template.defaults.get(key);
            }
            if (value == null) {
                return key;
            }
        }
        return "unknown";
    }

    private String supplied(Map<String, String> variables, String key) {
        if (variables == null || !variables.containsKey(key)) {
            return null;
        }
        String value = variables.get(key);
        if (value == null || value.isBlank()) {
            return null;
        }
        return value;
    }

    private String scalarDefault(ConfigurationSection variables, String key) {
        Object raw = variables.get(key);
        if (raw instanceof ConfigurationSection section) {
            if (!section.contains("default")) {
                return null;
            }
            return scalar(section.get("default"));
        }
        return scalar(raw);
    }

    private String scalar(Object raw) {
        if (raw == null) {
            return null;
        }
        if (raw instanceof String text) {
            return text;
        }
        if (raw instanceof Number || raw instanceof Boolean) {
            return String.valueOf(raw);
        }
        return null;
    }

    private File file(String name) {
        String safe = name == null ? "unnamed" : name.replaceAll("[^a-zA-Z0-9_\\-]", "_").toLowerCase(Locale.ROOT);
        return new File(directory(), safe + ".yml");
    }

    public record ApplyResult(boolean success, String missing, String title, String body, String sender) {
        static ApplyResult ok(String title, String body, String sender) {
            return new ApplyResult(true, null, title, body, sender);
        }

        static ApplyResult missing(String name) {
            return new ApplyResult(false, name, null, null, null);
        }
    }
}
