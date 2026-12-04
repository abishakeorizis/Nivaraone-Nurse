package com.nivaraone.nurse.utils;

import com.google.firebase.Timestamp;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class DateTimeUtils {
    private static final SimpleDateFormat DATE_FORMAT =
            new SimpleDateFormat("dd MMM yyyy", Locale.getDefault());
    private static final SimpleDateFormat TIME_FORMAT =
            new SimpleDateFormat("hh:mm a", Locale.getDefault());
    private static final SimpleDateFormat DATETIME_FORMAT =
            new SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault());

    public static String formatDate(Timestamp timestamp) {
        if (timestamp == null) return "—";
        return DATE_FORMAT.format(timestamp.toDate());
    }

    public static String formatTime(Timestamp timestamp) {
        if (timestamp == null) return "—";
        return TIME_FORMAT.format(timestamp.toDate());
    }

    public static String formatDateTime(Timestamp timestamp) {
        if (timestamp == null) return "—";
        return DATETIME_FORMAT.format(timestamp.toDate());
    }

    public static String formatDateTime(Date date) {
        if (date == null) return "—";
        return DATETIME_FORMAT.format(date);
    }

    public static String getRelativeTime(Timestamp timestamp) {
        if (timestamp == null) return "—";
        long now = System.currentTimeMillis();
        long time = timestamp.toDate().getTime();
        long diff = now - time;

        if (diff < 60_000) return "Just now";
        if (diff < 3_600_000) return (diff / 60_000) + " min ago";
        if (diff < 86_400_000) return (diff / 3_600_000) + " hr ago";
        return formatDate(timestamp);
    }
}
