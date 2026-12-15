package net.toiletmc.tmail.util;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

public final class TimeFormat {
    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
            .withZone(ZoneId.systemDefault());

    private TimeFormat() {
    }

    public static String absolute(long millis) {
        if (millis <= 0) {
            return "未知";
        }
        return FORMAT.format(Instant.ofEpochMilli(millis));
    }

    public static String relative(long millis) {
        if (millis <= 0) {
            return "未知";
        }
        long diff = Math.max(0L, System.currentTimeMillis() - millis);
        long seconds = diff / 1000L;
        if (seconds < 60L) {
            return seconds + " 秒前";
        }
        long minutes = seconds / 60L;
        if (minutes < 60L) {
            return minutes + " 分钟前";
        }
        long hours = minutes / 60L;
        if (hours < 24L) {
            return hours + " 小时前";
        }
        long days = hours / 24L;
        return days + " 天前";
    }

    public static Long parseDateTime(String input) {
        if (input == null || input.isBlank()) {
            return null;
        }
        String text = input.trim();
        try {
            if (text.length() == 10) {
                text = text + " 00:00:00";
            }
            return java.time.LocalDateTime.parse(text, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
                    .atZone(ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli();
        } catch (Exception ex) {
            return null;
        }
    }

    public static Long parseDateStart(String input) {
        return parseDateTime(input);
    }
}
