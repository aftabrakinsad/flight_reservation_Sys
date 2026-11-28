package frs.util;

import java.time.LocalDate;
import java.util.regex.Pattern;

/** Small, reusable field-level validators shared by every data-entry form in the app. */
public final class Validation {
    private Validation() {}

    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final Pattern PHONE_PATTERN = Pattern.compile("^[0-9+()\\-\\s]{7,20}$");

    public static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    public static boolean isValidEmail(String value) {
        return value != null && EMAIL_PATTERN.matcher(value.trim()).matches();
    }

    public static boolean isValidPhone(String value) {
        return value != null && PHONE_PATTERN.matcher(value.trim()).matches();
    }

    public static boolean isPastOrToday(LocalDate date) {
        return date != null && !date.isAfter(LocalDate.now());
    }
}
