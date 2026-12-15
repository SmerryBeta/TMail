package net.toiletmc.tmail.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

public final class Text {
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacyAmpersand();

    private Text() {
    }

    public static Component color(String input) {
        if (input == null) {
            return Component.empty();
        }
        return LEGACY.deserialize(input).decoration(TextDecoration.ITALIC, false);
    }

    public static String plain(Component component) {
        if (component == null) {
            return "";
        }
        return PlainTextComponentSerializer.plainText().serialize(component);
    }

    public static String apply(String template, String... pairs) {
        String result = template == null ? "" : template;
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            String value = pairs[i + 1] == null ? "" : pairs[i + 1];
            result = result.replace(pairs[i], value);
        }
        return result;
    }

    public static String strip(String input) {
        if (input == null) {
            return "";
        }
        return input.replace('&', ' ').trim();
    }
}
