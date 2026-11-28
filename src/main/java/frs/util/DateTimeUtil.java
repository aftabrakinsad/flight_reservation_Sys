package frs.util;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public final class DateTimeUtil {
    private DateTimeUtil() {}

    private static final DateTimeFormatter DB_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    public static final DateTimeFormatter DISPLAY_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    public static String toDb(LocalDateTime dateTime) {
        return dateTime == null ? null : dateTime.format(DB_FORMAT);
    }

    public static LocalDateTime fromDb(String value) {
        if (value == null) return null;
        return LocalDateTime.parse(value.replace("T", " "), DB_FORMAT);
    }

    public static String currentYearMonth() {
        LocalDateTime now = LocalDateTime.now();
        return String.format("%04d-%02d", now.getYear(), now.getMonthValue());
    }
}
