package net.toiletmc.tmail.gui;

import net.toiletmc.tmail.TMailPlugin;
import net.toiletmc.tmail.model.MailRecord;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BookMeta;
import org.bukkit.inventory.meta.WritableBookMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class BookEditor {
    private final TMailPlugin plugin;
    private final NamespacedKey key;
    private final Map<UUID, ItemStack> previous = new ConcurrentHashMap<>();
    private final Map<UUID, Integer> slots = new ConcurrentHashMap<>();
    private final Map<UUID, Boolean> editing = new ConcurrentHashMap<>();
    private final Map<UUID, Long> openedAt = new ConcurrentHashMap<>();
    /** True after the player actually opens the writable-book UI (right-click). */
    private final Map<UUID, Boolean> bookUiOpened = new ConcurrentHashMap<>();

    public BookEditor(TMailPlugin plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "editor_book");
    }

    public void openEditor(Player player, String body) {
        ItemStack held = player.getInventory().getItemInMainHand();
        ItemStack kept = isEditorBook(held) ? previous.get(player.getUniqueId()) : held;
        int heldSlot = player.getInventory().getHeldItemSlot();
        restore(player);
        previous.put(player.getUniqueId(), cloneOrAir(kept));
        slots.put(player.getUniqueId(), heldSlot);
        editing.put(player.getUniqueId(), true);
        bookUiOpened.remove(player.getUniqueId());
        openedAt.put(player.getUniqueId(), System.currentTimeMillis());
        ItemStack book = new ItemStack(Material.WRITABLE_BOOK);
        WritableBookMeta meta = (WritableBookMeta) book.getItemMeta();
        if (meta != null) {
            writePages(meta, split(body));
            meta.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);
            book.setItemMeta(meta);
        }
        player.closeInventory();
        player.getInventory().setItem(heldSlot, book);
        player.getInventory().setHeldItemSlot(heldSlot);
        player.updateInventory();
        plugin.messages().send(player, "book-editing");
    }

    public void openPreview(Player player, MailRecord mail) {
        ItemStack book = new ItemStack(Material.WRITTEN_BOOK);
        BookMeta meta = (BookMeta) book.getItemMeta();
        if (meta != null) {
            String title = mail.title == null || mail.title.isBlank() ? "邮件" : mail.title;
            if (title.length() > 32) {
                title = title.substring(0, 32);
            }
            meta.setTitle(title);
            meta.setAuthor(mail.displayName == null ? "邮件" : mail.displayName);
            writePages(meta, split(mail.body));
            book.setItemMeta(meta);
        }
        player.closeInventory();
        player.openBook(book);
    }

    public void openDraftPreview(Player player, String title, String body, String author) {
        MailRecord mail = new MailRecord();
        mail.title = title;
        mail.body = body;
        mail.displayName = author;
        openPreview(player, mail);
    }

    public boolean editing(Player player) {
        return editing.containsKey(player.getUniqueId());
    }

    public void markBookUiOpened(Player player) {
        if (player != null && editing(player)) {
            bookUiOpened.put(player.getUniqueId(), true);
        }
    }

    public boolean bookUiOpened(Player player) {
        return player != null && Boolean.TRUE.equals(bookUiOpened.get(player.getUniqueId()));
    }

    public boolean isEditorBook(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return false;
        }
        return item.getItemMeta().getPersistentDataContainer().has(key, PersistentDataType.BYTE);
    }

    public void savePages(Player player, List<String> pages) {
        if (!editing(player)) {
            return;
        }
        String body = join(pages);
        plugin.drafts().load(player.getUniqueId()).thenAccept(draft -> {
            if (plugin.mail().bodyLength(body) > plugin.settings().bodyMaxLength()
                    || pages.size() > plugin.settings().bodyMaxPages()) {
                plugin.sync(() -> {
                    plugin.messages().send(player, "body-too-long");
                    plugin.sounds().play(player, "error");
                    restore(player);
                    plugin.menusGui().openDraft(player, player.getUniqueId(), false);
                });
                return;
            }
            draft.body = body;
            plugin.drafts().save(draft).thenRun(() -> plugin.sync(() -> {
                restore(player);
                plugin.menusGui().openDraft(player, player.getUniqueId(), false);
            }));
        });
    }

    public void restore(Player player) {
        if (player == null) {
            return;
        }
        UUID id = player.getUniqueId();
        openedAt.remove(id);
        bookUiOpened.remove(id);
        Integer slot = slots.remove(id);
        ItemStack item = previous.remove(id);
        editing.remove(id);
        if (slot != null) {
            player.getInventory().setItem(slot, item == null ? new ItemStack(Material.AIR) : item);
        }
        for (int i = 0; i < player.getInventory().getSize(); i++) {
            if (isEditorBook(player.getInventory().getItem(i))) {
                player.getInventory().setItem(i, null);
            }
        }
        if (isEditorBook(player.getItemOnCursor())) {
            player.setItemOnCursor(null);
        }
        player.updateInventory();
    }

    public void restoreIfAbandoned(Player player) {
        restoreIfAbandoned(player, false);
    }

    /**
     * @param afterBookUi only reclaim when the book UI was opened and then abandoned
     *                    (ESC sends no packet; movement/look after close is the signal)
     */
    public void restoreIfAbandoned(Player player, boolean afterBookUi) {
        if (player == null) {
            return;
        }
        Long opened = openedAt.get(player.getUniqueId());
        if (opened != null && System.currentTimeMillis() - opened < 1500L) {
            return;
        }
        if (afterBookUi && !bookUiOpened(player)) {
            return;
        }
        if (editing(player) || hasEditorBook(player)) {
            restore(player);
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                if (player.isOnline()) {
                    plugin.menusGui().openDraft(player);
                }
            });
        }
    }

    public void restoreAll() {
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            if (editing(player) || hasEditorBook(player)) {
                restore(player);
            }
        }
    }

    public boolean hasEditorBook(Player player) {
        if (isEditorBook(player.getInventory().getItemInMainHand()) || isEditorBook(player.getItemOnCursor())) {
            return true;
        }
        for (ItemStack item : player.getInventory().getContents()) {
            if (isEditorBook(item)) {
                return true;
            }
        }
        return false;
    }

    private void writePages(Object meta, List<String> pages) {
        if (pages.isEmpty()) {
            pages = List.of("");
        }
        try {
            meta.getClass().getMethod("setPages", List.class).invoke(meta, pages);
        } catch (Exception ex) {
            try {
                meta.getClass().getMethod("setPages", String[].class).invoke(meta, (Object) pages.toArray(String[]::new));
            } catch (Exception ignored) {
            }
        }
    }

    public List<String> split(String body) {
        List<String> pages = new ArrayList<>();
        if (body == null || body.isEmpty()) {
            pages.add("");
            return pages;
        }
        for (String page : body.split("\f", -1)) {
            pages.add(page);
        }
        return pages;
    }

    public String join(List<String> pages) {
        if (pages == null || pages.isEmpty()) {
            return "";
        }
        return String.join("\f", pages);
    }

    private ItemStack cloneOrAir(ItemStack item) {
        if (item == null) {
            return new ItemStack(Material.AIR);
        }
        return item.clone();
    }
}
