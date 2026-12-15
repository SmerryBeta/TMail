package net.toiletmc.tmail.storage;

import net.toiletmc.tmail.TMailPlugin;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URL;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.Enumeration;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

public final class Database {
    private final TMailPlugin plugin;
    private final ExecutorService executor = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "tmail-db");
        thread.setDaemon(true);
        return thread;
    });
    private Connection connection;

    public Database(TMailPlugin plugin) {
        this.plugin = plugin;
    }

    public void start() throws Exception {
        supply(() -> {
            open();
            createSchema();
            return null;
        }).get(30, TimeUnit.SECONDS);
    }

    public <T> CompletableFuture<T> supply(Callable<T> task) {
        CompletableFuture<T> future = new CompletableFuture<>();
        executor.execute(() -> {
            try {
                future.complete(task.call());
            } catch (Exception ex) {
                future.completeExceptionally(ex);
            }
        });
        return future;
    }

    public CompletableFuture<Void> run(SqlTask task) {
        return supply(() -> {
            task.run();
            return null;
        });
    }

    public Connection connection() {
        return connection;
    }

    public void close() {
        try {
            supply(() -> {
                if (connection != null) {
                    connection.close();
                    connection = null;
                }
                return null;
            }).get(10, TimeUnit.SECONDS);
        } catch (Exception ex) {
            plugin.getLogger().warning("Failed to close database: " + ex.getMessage());
        }
        executor.shutdownNow();
    }

    private void open() throws Exception {
        plugin.getDataFolder().mkdirs();
        extractNatives();
        Class.forName("org.sqlite.JDBC");
        File file = new File(plugin.getDataFolder(), "tmail.db");
        connection = DriverManager.getConnection("jdbc:sqlite:" + file.getAbsolutePath());
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA journal_mode=WAL");
            statement.execute("PRAGMA foreign_keys=ON");
        }
    }

    private void createSchema() throws Exception {
        try (Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS players (
                      uuid TEXT PRIMARY KEY,
                      name TEXT NOT NULL,
                      premium INTEGER NOT NULL,
                      first_join INTEGER NOT NULL,
                      last_seen INTEGER NOT NULL,
                      online INTEGER NOT NULL DEFAULT 0,
                      superseded_by TEXT
                    )
                    """);
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS player_names (
                      uuid TEXT NOT NULL,
                      name TEXT NOT NULL,
                      PRIMARY KEY (uuid, name)
                    )
                    """);
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS mails (
                      id INTEGER PRIMARY KEY AUTOINCREMENT,
                      sender_uuid TEXT,
                      sender_name TEXT,
                      operator_uuid TEXT,
                      operator_name TEXT,
                      display_name TEXT,
                      reply_uuid TEXT,
                      allow_reply INTEGER NOT NULL,
                      recipient_uuid TEXT NOT NULL,
                      recipient_name TEXT NOT NULL,
                      title TEXT NOT NULL,
                      icon TEXT NOT NULL,
                      body TEXT NOT NULL,
                      created_at INTEGER NOT NULL,
                      read_flag INTEGER NOT NULL DEFAULT 0,
                      items BLOB,
                      claimed INTEGER NOT NULL,
                      expire_at INTEGER NOT NULL DEFAULT 0,
                      expiry_done INTEGER NOT NULL DEFAULT 0,
                      system_mail INTEGER NOT NULL DEFAULT 0,
                      hidden_sender INTEGER NOT NULL DEFAULT 0
                    )
                    """);
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS drafts (
                      player_uuid TEXT PRIMARY KEY,
                      receiver_uuid TEXT,
                      receiver_name TEXT,
                      title TEXT,
                      icon TEXT,
                      body TEXT,
                      items BLOB,
                      signature TEXT,
                      expire_days INTEGER,
                      broadcast_scope TEXT,
                      schedule_at INTEGER,
                      updated_at INTEGER NOT NULL
                    )
                    """);
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS scheduled_mails (
                      id INTEGER PRIMARY KEY AUTOINCREMENT,
                      owner_uuid TEXT,
                      owner_name TEXT,
                      snapshot TEXT NOT NULL,
                      send_at INTEGER NOT NULL,
                      status TEXT NOT NULL
                    )
                    """);
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS send_stats (
                      sender_uuid TEXT NOT NULL,
                      recipient_uuid TEXT NOT NULL,
                      send_count INTEGER NOT NULL,
                      last_sent INTEGER NOT NULL,
                      PRIMARY KEY (sender_uuid, recipient_uuid)
                    )
                    """);
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS pending_returns (
                      id INTEGER PRIMARY KEY AUTOINCREMENT,
                      player_uuid TEXT NOT NULL,
                      items BLOB NOT NULL
                    )
                    """);
            statement.execute("CREATE INDEX IF NOT EXISTS idx_mails_recipient ON mails(recipient_uuid)");
            statement.execute("CREATE INDEX IF NOT EXISTS idx_mails_sender ON mails(sender_uuid)");
            statement.execute("CREATE INDEX IF NOT EXISTS idx_players_name ON players(name)");
        }
    }

    private void extractNatives() {
        try {
            File dir = new File(plugin.getDataFolder(), "natives");
            dir.mkdirs();
            URL location = plugin.getClass().getProtectionDomain().getCodeSource().getLocation();
            File jar = new File(location.toURI());
            if (!jar.isFile()) {
                return;
            }
            String resource = nativeResource();
            if (resource == null) {
                return;
            }
            String fileName = resource.substring(resource.lastIndexOf('/') + 1);
            File out = new File(dir, fileName);
            try (JarFile jarFile = new JarFile(jar)) {
                JarEntry entry = jarFile.getJarEntry(resource);
                if (entry == null) {
                    Enumeration<JarEntry> entries = jarFile.entries();
                    while (entries.hasMoreElements()) {
                        JarEntry candidate = entries.nextElement();
                        if (candidate.getName().endsWith(resource.substring(resource.indexOf("/native/")))) {
                            entry = candidate;
                            break;
                        }
                    }
                }
                if (entry == null) {
                    plugin.getLogger().warning("SQLite native library missing: " + resource);
                    return;
                }
                try (InputStream in = jarFile.getInputStream(entry); OutputStream os = new FileOutputStream(out)) {
                    in.transferTo(os);
                }
            }
            System.setProperty("org.sqlite.lib.path", dir.getAbsolutePath());
            System.setProperty("org.sqlite.lib.name", fileName);
        } catch (Exception ex) {
            plugin.getLogger().warning("SQLite native extraction skipped: " + ex.getMessage());
        }
    }

    private String nativeResource() {
        String os = System.getProperty("os.name", "").toLowerCase();
        String arch = System.getProperty("os.arch", "").toLowerCase();
        String folder;
        String file;
        if (os.contains("win")) {
            folder = "Windows";
            file = "sqlitejdbc.dll";
        } else if (os.contains("mac") || os.contains("darwin")) {
            folder = "Mac";
            file = "libsqlitejdbc.dylib";
        } else if (os.contains("freebsd")) {
            folder = "FreeBSD";
            file = "libsqlitejdbc.so";
        } else {
            folder = "Linux";
            file = "libsqlitejdbc.so";
        }
        String mapped;
        if (arch.equals("amd64") || arch.equals("x86_64")) {
            mapped = "x86_64";
        } else if (arch.equals("aarch64") || arch.equals("arm64")) {
            mapped = "aarch64";
        } else if (arch.equals("x86") || arch.equals("i386") || arch.equals("i686")) {
            mapped = "x86";
        } else if (arch.contains("arm")) {
            mapped = folder.equals("Windows") ? "armv7" : "arm";
        } else {
            mapped = arch;
        }
        return "org/sqlite/native/" + folder + "/" + mapped + "/" + file;
    }

    @FunctionalInterface
    public interface SqlTask {
        void run() throws Exception;
    }
}
