package net.tmail.probe;

import net.tmail.api.SendResult;
import net.tmail.api.TMailApi;
import net.tmail.api.TMailProvider;
import net.tmail.event.MailClaimEvent;
import net.tmail.event.MailDeleteEvent;
import net.tmail.event.MailReceiveEvent;
import net.tmail.event.MailSendEvent;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class ApiProbePlugin extends JavaPlugin implements Listener, CommandExecutor {
    private final List<String> events = new ArrayList<>();

    @Override
    public void onEnable() {
        getServer().getPluginManager().registerEvents(this, this);
        if (getCommand("tmailprobe") != null) {
            getCommand("tmailprobe").setExecutor(this);
        }
        getDataFolder().mkdirs();
    }

    @EventHandler
    public void onSend(MailSendEvent event) {
        record("send:" + event.getMailId());
    }

    @EventHandler
    public void onReceive(MailReceiveEvent event) {
        record("receive:" + event.getMailId());
    }

    @EventHandler
    public void onClaim(MailClaimEvent event) {
        record("claim:" + event.getMailId());
    }

    @EventHandler
    public void onDelete(MailDeleteEvent event) {
        record("delete:" + event.getMailId());
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length > 0 && args[0].equalsIgnoreCase("events")) {
            write("events.txt", String.join("\n", events));
            sender.sendMessage("events " + events.size());
            return true;
        }
        TMailApi api = TMailProvider.get();
        if (api == null) {
            sender.sendMessage("api-missing");
            write("result.txt", "api-missing");
            return true;
        }
        Player player = sender instanceof Player online ? online : Bukkit.getPlayerExact("SmerryBeta");
        if (player == null) {
            sender.sendMessage("player-missing");
            write("result.txt", "player-missing");
            return true;
        }
        UUID id = player.getUniqueId();
        api.sendSystem(id, "服务器", id, "API探测", "来自接口的邮件", List.of(new ItemStack(Material.DIAMOND))).thenAccept(result ->
                Bukkit.getScheduler().runTask(this, () -> finishSend(player, api, result)));
        sender.sendMessage("probe-started");
        return true;
    }

    private void finishSend(Player player, TMailApi api, SendResult result) {
        StringBuilder report = new StringBuilder();
        report.append("send=").append(result.success()).append('\n');
        report.append("mailId=").append(result.mailId()).append('\n');
        report.append("message=").append(result.message()).append('\n');
        if (!result.success()) {
            write("result.txt", report.toString());
            return;
        }
        long mailId = result.mailId();
        api.claim(player.getUniqueId(), mailId).thenAccept(claimed ->
                Bukkit.getScheduler().runTask(this, () -> {
                    report.append("claim=").append(claimed).append('\n');
                    api.delete(player.getUniqueId(), mailId).thenAccept(deleted ->
                            Bukkit.getScheduler().runTask(this, () -> {
                                report.append("delete=").append(deleted).append('\n');
                                report.append("events=").append(String.join(",", events)).append('\n');
                                boolean sawSend = events.stream().anyMatch(line -> line.startsWith("send:"));
                                boolean sawClaim = events.stream().anyMatch(line -> line.startsWith("claim:"));
                                boolean sawDelete = events.stream().anyMatch(line -> line.startsWith("delete:"));
                                report.append("sawSend=").append(sawSend).append('\n');
                                report.append("sawClaim=").append(sawClaim).append('\n');
                                report.append("sawDelete=").append(sawDelete).append('\n');
                                write("result.txt", report.toString());
                            }));
                }));
    }

    private void record(String line) {
        events.add(line);
        write("events.txt", String.join("\n", events));
    }

    private void write(String name, String content) {
        try {
            getDataFolder().mkdirs();
            Files.writeString(new File(getDataFolder(), name).toPath(), content, StandardCharsets.UTF_8);
        } catch (Exception ex) {
            getLogger().warning(ex.getMessage());
        }
    }
}
