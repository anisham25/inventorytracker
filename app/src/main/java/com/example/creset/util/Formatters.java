package com.example.creset.util;

import androidx.annotation.Nullable;

import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

public final class Formatters {

    private Formatters() {
    }

    public static String count(int value) {
        return NumberFormat.getIntegerInstance(Locale.US).format(value);
    }

    public static String signed(int delta) {
        return (delta > 0 ? "+" : "−") + count(Math.abs(delta));
    }

    public static String time(long millis, boolean use24h) {
        return new SimpleDateFormat(use24h ? "HH:mm" : "h:mm a", Locale.US).format(new Date(millis));
    }

    public static String updatedLabel(@Nullable Long lastChange, long now, boolean use24h) {
        if (lastChange == null) return "No stock logged yet";
        int days = daysBetween(lastChange, now);
        if (days == 0) return "Updated today, " + time(lastChange, use24h);
        if (days == 1) return "Updated yesterday";
        return "Updated " + shortDate(lastChange, now);
    }

    public static String dayHeader(long millis, long now) {
        int days = daysBetween(millis, now);
        String date = shortDate(millis, now);
        if (days == 0) return "Today · " + date;
        if (days == 1) return "Yesterday · " + date;
        if (days > 1 && days < 7) {
            String weekday = new SimpleDateFormat("EEE", Locale.US).format(new Date(millis));
            return weekday + " · " + date;
        }
        return date;
    }

    public static String shortDate(long millis, long now) {
        Calendar a = Calendar.getInstance();
        a.setTimeInMillis(millis);
        Calendar b = Calendar.getInstance();
        b.setTimeInMillis(now);
        String pattern = a.get(Calendar.YEAR) == b.get(Calendar.YEAR) ? "MMM d" : "MMM d, yyyy";
        return new SimpleDateFormat(pattern, Locale.US).format(new Date(millis));
    }

    public static int daysBetween(long earlier, long later) {
        return (int) Math.round((startOfDay(later) - startOfDay(earlier)) / (24.0 * 60 * 60 * 1000));
    }

    public static long startOfDay(long millis) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(millis);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }
}
