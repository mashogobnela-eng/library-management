package com.example.library.logging;

/** Makes user-supplied text safe to write to a log file. */
public final class LogSafe {

    private static final int MAX_LENGTH = 100;

    private LogSafe() {
    }

    /** Replaces line breaks and other control characters, so input cannot forge extra log lines. */
    public static String clean(String value) {
        if (value == null) {
            return "-";
        }
        String cleaned = value.replaceAll("[\\p{Cc}\\u2028\\u2029]", "_");
        return cleaned.length() <= MAX_LENGTH ? cleaned : cleaned.substring(0, MAX_LENGTH) + "...";
    }

    /** Shows only the first two characters: people sometimes type their password into the username field. */
    public static String mask(String value) {
        if (value == null || value.length() <= 2) {
            return "***";
        }
        return clean(value.substring(0, 2)) + "***";
    }
}
