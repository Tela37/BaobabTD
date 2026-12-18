package td.teladoum.baobab.utils;

import android.content.Context;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

public final class DateUtils {

    private DateUtils() {
    }

    private static final String DB_DATE_FORMAT = "yyyy-MM-dd HH:mm:ss";

    public static String formatTrashDate(long timestamp) {
        if (timestamp <= 0) {
            return "-";
        }

        SimpleDateFormat sdf = new SimpleDateFormat(
                "dd/MM/yyyy à HH:mm",
                Locale.FRANCE
        );

        return sdf.format(new Date(timestamp));
    }

    public static String formatRelativeDate(long timestamp) {
        long now = System.currentTimeMillis();
        long diff = now - timestamp;

        long minutes = diff / (60 * 1000);
        long hours = diff / (60 * 60 * 1000);
        long days = diff / (24 * 60 * 60 * 1000);

        if (minutes < 1) {
            return "à l'instant";
        }

        if (minutes < 60) {
            return "il y a " + minutes + " min";
        }

        if (hours < 24) {
            return "il y a " + hours + " h";
        }

        if (days < 7) {
            return "il y a " + days + " jours";
        }

        return formatTrashDate(timestamp);
    }

    public static String formatStudyDate(String dateTime, Context context) {
        try {
            if (dateTime == null || dateTime.trim().isEmpty()) {
                return "À l'instant";
            }

            SimpleDateFormat input = new SimpleDateFormat(DB_DATE_FORMAT, Locale.getDefault());
            Date date = input.parse(dateTime);

            if (date == null) {
                return "À l'instant";
            }

            SimpleDateFormat output = new SimpleDateFormat("dd/MM/yyyy à HH:mm", Locale.getDefault());
            return output.format(date);

        } catch (Exception e) {
            return "À l'instant";
        }
    }

    public static String formatRelativeDate(String dateTime, Context context) {
        try {
            if (dateTime == null || dateTime.trim().isEmpty()) {
                return "À l'instant";
            }

            SimpleDateFormat input = new SimpleDateFormat(DB_DATE_FORMAT, Locale.getDefault());
            Date date = input.parse(dateTime);

            if (date == null) {
                return "À l'instant";
            }

            long diff = System.currentTimeMillis() - date.getTime();
            long minutes = TimeUnit.MILLISECONDS.toMinutes(diff);
            long hours = TimeUnit.MILLISECONDS.toHours(diff);
            long days = TimeUnit.MILLISECONDS.toDays(diff);

            if (minutes < 1) {
                return "À l'instant";
            }

            if (minutes < 60) {
                return "Il y a " + minutes + " min";
            }

            if (hours < 24) {
                return "Il y a " + hours + " h";
            }

            if (days == 1) {
                return "Hier";
            }

            if (days < 7) {
                return "Il y a " + days + " jours";
            }

            return formatStudyDate(dateTime, context);

        } catch (Exception e) {
            return "À l'instant";
        }
    }

    public static String formatRelativeDate(String dateTime) {
        return formatRelativeDate(dateTime, null);
    }

    public static String getRemainingPurgeDelay(long deletedAt, int retentionDays) {
        long purgeDate = deletedAt + TimeUnit.DAYS.toMillis(retentionDays);
        long remaining = purgeDate - System.currentTimeMillis();

        if (remaining <= 0) {
            return "Expiration imminente";
        }

        long days = TimeUnit.MILLISECONDS.toDays(remaining);
        long hours = TimeUnit.MILLISECONDS.toHours(remaining) % 24;

        if (days > 0) {
            return days + " jour" + (days > 1 ? "s" : "") + " restant" + (days > 1 ? "s" : "");
        }

        return hours + " h restantes";
    }

    public static String formatPurgeDate(long deletedAt, int retentionDays) {
        long purgeTimestamp = deletedAt + TimeUnit.DAYS.toMillis(retentionDays);
        return formatTrashDate(purgeTimestamp);
    }

    public static long getRemainingDays(long deletedAt, int retentionDays) {
        long purgeDate = deletedAt + TimeUnit.DAYS.toMillis(retentionDays);
        long remaining = purgeDate - System.currentTimeMillis();
        if (remaining <= 0) return 0;
        return TimeUnit.MILLISECONDS.toDays(remaining);
    }
}
