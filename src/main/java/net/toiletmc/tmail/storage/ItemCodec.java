package net.toiletmc.tmail.storage;

import org.bukkit.inventory.ItemStack;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.util.ArrayList;
import java.util.List;

public final class ItemCodec {
    private ItemCodec() {
    }

    public static byte[] encode(List<ItemStack> items) {
        List<ItemStack> present = new ArrayList<>();
        if (items != null) {
            for (ItemStack item : items) {
                if (item != null && !item.getType().isAir() && item.getAmount() > 0) {
                    present.add(item);
                }
            }
        }
        if (present.isEmpty()) {
            return new byte[0];
        }
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(bytes);
            out.writeInt(present.size());
            for (ItemStack item : present) {
                byte[] data = item.serializeAsBytes();
                out.writeInt(data.length);
                out.write(data);
            }
            out.flush();
            return bytes.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to encode items", ex);
        }
    }

    public static List<ItemStack> decode(byte[] data) {
        List<ItemStack> items = new ArrayList<>();
        if (data == null || data.length == 0) {
            return items;
        }
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(data))) {
            int count = in.readInt();
            for (int i = 0; i < count; i++) {
                int length = in.readInt();
                byte[] raw = in.readNBytes(length);
                ItemStack item = ItemStack.deserializeBytes(raw);
                if (item != null && !item.getType().isAir()) {
                    items.add(item);
                }
            }
        } catch (Exception ignored) {
            return items;
        }
        return items;
    }

    public static byte[] encodeSlots(List<ItemStack> slots) {
        if (slots == null || slots.isEmpty()) {
            return new byte[0];
        }
        boolean any = false;
        for (ItemStack item : slots) {
            if (item != null && !item.getType().isAir() && item.getAmount() > 0) {
                any = true;
                break;
            }
        }
        if (!any) {
            return new byte[0];
        }
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(bytes);
            out.writeInt(slots.size());
            for (ItemStack item : slots) {
                if (item == null || item.getType().isAir() || item.getAmount() <= 0) {
                    out.writeInt(-1);
                    continue;
                }
                byte[] data = item.serializeAsBytes();
                out.writeInt(data.length);
                out.write(data);
            }
            out.flush();
            return bytes.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to encode draft items", ex);
        }
    }

    public static List<ItemStack> decodeSlots(byte[] data, int size) {
        List<ItemStack> slots = new ArrayList<>();
        for (int i = 0; i < size; i++) {
            slots.add(null);
        }
        if (data == null || data.length == 0) {
            return slots;
        }
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(data))) {
            int count = in.readInt();
            for (int i = 0; i < count; i++) {
                int length = in.readInt();
                if (length < 0) {
                    continue;
                }
                byte[] raw = in.readNBytes(length);
                if (i < slots.size()) {
                    slots.set(i, ItemStack.deserializeBytes(raw));
                }
            }
        } catch (Exception ignored) {
            return decode(data);
        }
        return slots;
    }

    public static String toBase64(List<ItemStack> items) {
        return java.util.Base64.getEncoder().encodeToString(encode(items));
    }

    public static List<ItemStack> fromBase64(String value) {
        if (value == null || value.isBlank()) {
            return new ArrayList<>();
        }
        return decode(java.util.Base64.getDecoder().decode(value));
    }
}
