package frs.util;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.regex.Pattern;

/** Small, reusable field-level validators shared by every data-entry form in the app. */
public final class Validation {
    private Validation() {}

    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final Pattern PHONE_PATTERN = Pattern.compile("^[0-9+()\\-\\s]{7,20}$");
    private static final Pattern AIRPORT_CODE_PATTERN = Pattern.compile("^[A-Z]{3}$");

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

    /** 13-19 digits (spaces/dashes allowed) passing a Luhn checksum. */
    public static boolean isValidCardNumber(String raw) {
        if (raw == null) return false;
        String digits = raw.replaceAll("[\\s-]", "");
        return digits.matches("\\d{13,19}") && passesLuhn(digits);
    }

    private static boolean passesLuhn(String digits) {
        int sum = 0;
        boolean doubleDigit = false;
        for (int i = digits.length() - 1; i >= 0; i--) {
            int n = digits.charAt(i) - '0';
            if (doubleDigit) {
                n *= 2;
                if (n > 9) n -= 9;
            }
            sum += n;
            doubleDigit = !doubleDigit;
        }
        return sum % 10 == 0;
    }

    public static boolean isValidExpiry(int month, int year) {
        if (month < 1 || month > 12) return false;
        return !YearMonth.of(year, month).isBefore(YearMonth.now());
    }

    public static boolean isValidCvv(String cvv) {
        return cvv != null && cvv.matches("\\d{3,4}");
    }

    public static boolean isValidAirportCode(String code) {
        return code != null && AIRPORT_CODE_PATTERN.matcher(code.trim().toUpperCase()).matches();
    }
}
