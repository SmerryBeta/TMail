package net.toiletmc.tmail.config;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.toiletmc.tmail.util.Text;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

public final class MessageCatalog {
    private final PluginSettings settings;
    private YamlConfiguration messages;

    public MessageCatalog(PluginSettings settings) {
        this.settings = settings;
    }

    public void reload() {
        messages = settings.loadYaml("messages.yml", "messages.yml");
    }

    public String raw(String key) {
        return messages.getString(key, key);
    }

    public String prefix() {
        return messages.getString("prefix", "");
    }

    public void send(CommandSender sender, String key, String... pairs) {
        if (sender == null) {
            return;
        }
        String text = Text.apply(raw(key), pairs);
        sender.sendMessage(Text.color(prefix() + text));
    }

    public void sendRaw(CommandSender sender, String text) {
        if (sender != null) {
            sender.sendMessage(Text.color(text));
        }
    }

    public Component component(String key, String... pairs) {
        return Text.color(prefix() + Text.apply(raw(key), pairs));
    }

    public void sendClickable(Player player, String key, String command, String... pairs) {
        Component message = component(key, pairs)
                .clickEvent(ClickEvent.runCommand(command))
                .hoverEvent(HoverEvent.showText(Text.color("&a点击打开未读收件箱")));
        player.sendMessage(message);
    }

    public String text(String key, String... pairs) {
        return Text.apply(raw(key), pairs);
    }
}
