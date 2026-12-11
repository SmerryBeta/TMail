package net.tmail;

import net.tmail.api.TMailApi;
import net.tmail.api.TMailApiImpl;
import net.tmail.command.CommandAccess;
import net.tmail.command.TMailCommand;
import net.tmail.config.MenuSettings;
import net.tmail.config.MessageCatalog;
import net.tmail.config.PluginSettings;
import net.tmail.config.SoundSettings;
import net.tmail.gui.BookEditor;
import net.tmail.gui.ChatInput;
import net.tmail.gui.MenuService;
import net.tmail.listener.BookEditListener;
import net.tmail.listener.ChatInputListener;
import net.tmail.listener.DraftExpiryListener;
import net.tmail.listener.MailNotifyListener;
import net.tmail.listener.MenuListener;
import net.tmail.listener.PlayerIdentityListener;
import net.tmail.service.DraftService;
import net.tmail.service.IdentityService;
import net.tmail.service.MailService;
import net.tmail.service.PermissionService;
import net.tmail.service.RecipientSearch;
import net.tmail.service.ScheduleService;
import net.tmail.service.SoundService;
import net.tmail.service.TemplateService;
import net.tmail.storage.Database;
import net.tmail.storage.DraftRepository;
import net.tmail.storage.MailRepository;
import net.tmail.storage.PlayerRepository;
import net.tmail.storage.ScheduleRepository;
import net.tmail.storage.SendStatsRepository;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

public final class TMailPlugin extends JavaPlugin {
    private PluginSettings settings;
    private MenuSettings menuSettings;
    private MessageCatalog messages;
    private SoundService sounds;
    private Database database;
    private IdentityService identity;
    private RecipientSearch search;
    private DraftService drafts;
    private TemplateService templates;
    private ScheduleService schedules;
    private MailService mail;
    private PermissionService permissions;
    private CommandAccess access;
    private MenuService menusGui;
    private ChatInput chat;
    private BookEditor books;
    private DraftExpiryListener draftExpiry;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        settings = new PluginSettings(this);
        settings.reload();
        menuSettings = new MenuSettings(this, settings);
        messages = new MessageCatalog(settings);
        SoundSettings soundSettings = new SoundSettings(settings);
        sounds = new SoundService(soundSettings);
        permissions = new PermissionService();
        access = new CommandAccess(permissions);
        database = new Database(this);
        try {
            database.start();
        } catch (Exception ex) {
            getLogger().severe("Failed to start TMail database: " + ex.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        PlayerRepository players = new PlayerRepository(database);
        MailRepository mails = new MailRepository(database);
        SendStatsRepository stats = new SendStatsRepository(database);
        DraftRepository draftRepository = new DraftRepository(database, settings.attachmentSlots());
        ScheduleRepository scheduleRepository = new ScheduleRepository(database);
        identity = new IdentityService(database, players, stats);
        search = new RecipientSearch(database, players, stats);
        drafts = new DraftService(database, draftRepository, settings);
        templates = new TemplateService(this);
        templates.ensureDefaults();
        schedules = new ScheduleService(database, scheduleRepository);
        mail = new MailService(this, settings, mails, players, stats, search, drafts, templates, schedules);
        chat = new ChatInput();
        books = new BookEditor(this);
        menusGui = new MenuService(this);
        reloadMenus();
        identity.markOfflineAll();
        for (Player player : Bukkit.getOnlinePlayers()) {
            identity.join(player.getUniqueId(), player.getName());
        }
        if (settings.testSeed()) {
            identity.seedTestData().thenRun(() -> {
                Player online = Bukkit.getPlayerExact("SmerryBeta");
                if (online != null) {
                    identity.markSeededSuperseded(online.getUniqueId(), online.getName());
                }
            });
        }
        TMailCommand command = new TMailCommand(this);
        if (getCommand("tmail") != null) {
            getCommand("tmail").setExecutor(command);
            getCommand("tmail").setTabCompleter(command);
        }
        getServer().getPluginManager().registerEvents(new PlayerIdentityListener(this), this);
        getServer().getPluginManager().registerEvents(new MenuListener(this), this);
        getServer().getPluginManager().registerEvents(new ChatInputListener(this), this);
        getServer().getPluginManager().registerEvents(new BookEditListener(this), this);
        getServer().getPluginManager().registerEvents(new MailNotifyListener(this), this);
        draftExpiry = new DraftExpiryListener(this);
        getServer().getPluginManager().registerEvents(draftExpiry, this);
        getServer().getServicesManager().register(TMailApi.class, new TMailApiImpl(this), this, ServicePriority.Normal);
        getServer().getScheduler().runTaskTimer(this, () -> mail.processExpiry(), 20L * 30, 20L * 60);
        getServer().getScheduler().runTaskTimer(this, () -> mail.dispatchDueSchedules(), 20L * 5, 20L * 10);
        getServer().getScheduler().runTaskTimer(this, () -> draftExpiry.checkOnline(), 20L * 20, 20L * 20);
        getLogger().info("TMail enabled");
    }

    @Override
    public void onDisable() {
        if (books != null) {
            books.restoreAll();
        }
        if (database != null) {
            database.close();
        }
        getServer().getServicesManager().unregisterAll(this);
    }

    public void reloadAll() {
        settings.reload();
        reloadMenus();
    }

    private void reloadMenus() {
        menuSettings.reload();
        messages.reload();
    }

    public void sync(Runnable task) {
        if (Bukkit.isPrimaryThread()) {
            task.run();
        } else {
            Bukkit.getScheduler().runTask(this, task);
        }
    }

    public void notifyUnread(Player player) {
        if (player == null || !player.isOnline() || !player.hasPermission("tmail.notice")) {
            return;
        }
        mail.unread(player.getUniqueId()).thenAccept(count -> sync(() -> {
            if (count != null && count > 0 && player.isOnline()) {
                messages.sendClickable(player, "unread-notice", "/tmail inbox unread", "%count%", String.valueOf(count));
                sounds.play(player, "notify");
            }
        }));
    }

    public void notifyNewMail(Player player) {
        if (player == null || !player.isOnline() || !player.hasPermission("tmail.notice")) {
            return;
        }
        messages.sendClickable(player, "new-mail", "/tmail inbox unread");
        sounds.play(player, "notify");
    }

    public PluginSettings settings() {
        return settings;
    }

    public MenuSettings menuSettings() {
        return menuSettings;
    }

    public MessageCatalog messages() {
        return messages;
    }

    public SoundService sounds() {
        return sounds;
    }

    public Database database() {
        return database;
    }

    public IdentityService identity() {
        return identity;
    }

    public RecipientSearch search() {
        return search;
    }

    public DraftService drafts() {
        return drafts;
    }

    public TemplateService templates() {
        return templates;
    }

    public ScheduleService schedules() {
        return schedules;
    }

    public MailService mail() {
        return mail;
    }

    public PermissionService permissions() {
        return permissions;
    }

    public CommandAccess access() {
        return access;
    }

    public MenuService menusGui() {
        return menusGui;
    }

    public ChatInput chat() {
        return chat;
    }

    public BookEditor books() {
        return books;
    }
}
