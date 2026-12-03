package com.studyhub.studyhub.util;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

public final class TimeFormatUtil {

    private static final DateTimeFormatter TIME_12H =
            DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);
    private static final DateTimeFormatter FULL_12H =
            DateTimeFormatter.ofPattern("MMMM d, yyyy 'at' h:mm a", Locale.ENGLISH);

    private TimeFormatUtil() {}

    public static String formatRelative(LocalDateTime dateTime) {
        return formatRelative(dateTime, LocalDateTime.now());
    }

    public static String formatRelative(LocalDateTime dateTime, LocalDateTime now) {
        if (dateTime == null) {
            return "";
        }
        LocalDate targetDate = dateTime.toLocalDate();
        LocalDate today = now.toLocalDate();
        long days = ChronoUnit.DAYS.between(targetDate, today);
        String time12 = dateTime.format(TIME_12H);

        if (days < 0) {
            return dateTime.format(FULL_12H);
        }
        if (days == 0) {
            return "Today at " + time12;
        }
        if (days == 1) {
            return "Yesterday at " + time12;
        }
        if (days < 7) {
            return days + " days ago at " + time12;
        }
        if (days < 14) {
            return "A week ago at " + time12;
        }
        if (days < 30) {
            return (days / 7) + " weeks ago at " + time12;
        }
        if (days < 60) {
            return "A month ago at " + time12;
        }
        if (days < 365) {
            return (days / 30) + " months ago at " + time12;
        }
        return dateTime.format(FULL_12H);
    }

    public static String formatExact(LocalDateTime dateTime) {
        if (dateTime == null) {
            return "";
        }
        return dateTime.format(FULL_12H);
    }
}
