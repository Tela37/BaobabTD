package td.teladoum.baobab.utils;

import android.content.Context;
import java.text.SimpleDateFormat;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Period;
import java.time.ZoneId;
import java.util.Date;
import java.util.Locale;
import td.teladoum.baobab.R;

/**
 * Utilitaire de formatage et de comparaison d'horodatages.
 * Permet de vérifier si une date se situe dans une fenêtre temporelle (ex: stories éphémères de 24h).
 */
public class TimeUtils {

    public static boolean isWithinHours(String dateTimeStr, long hoursLimit) {
        if (dateTimeStr == null || dateTimeStr.trim().isEmpty()) {
            return true;
        }
        try {
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault());
            Date date = sdf.parse(dateTimeStr);
            if (date == null) return true;

            long diffMillis = System.currentTimeMillis() - date.getTime();
            long limitMillis = hoursLimit * 3600 * 1000L;

            return diffMillis <= limitMillis;
        } catch (Exception e) {
            return true;
        }
    }

    public static String getCurrentLocalDateTime() {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault());
        sdf.setTimeZone(java.util.TimeZone.getDefault());
        return sdf.format(new Date());
    }

    public static String getRemainingTimeText(String dateTimeStr) {
        return getRemainingTimeText(null, dateTimeStr);
    }

    public static String getRemainingTimeText(Context context, String dateTimeStr) {
        if (dateTimeStr == null || dateTimeStr.trim().isEmpty()) {
            return "";
        }
        try {
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault());
            Date date = sdf.parse(dateTimeStr);
            if (date == null) return "";

            long diffMillis = System.currentTimeMillis() - date.getTime();
            long total24hMillis = 24 * 3600 * 1000L;
            long remainingMillis = total24hMillis - diffMillis;

            if (remainingMillis <= 0) {
                return context != null ? context.getString(R.string.time_expired) : "Expirée";
            }

            long hours = remainingMillis / (3600 * 1000L);
            long minutes = (remainingMillis % (3600 * 1000L)) / (60 * 1000L);

            if (hours > 0) {
                return context != null ? context.getString(R.string.time_hours_remaining_format, hours) : (hours + "h restantes");
            } else {
                return context != null ? context.getString(R.string.time_minutes_remaining_format, minutes) : (minutes + "m restantes");
            }
        } catch (Exception e) {
            return "";
        }
    }

    public static String getRelativeTimeText(String dateTimeStr) {
        if (dateTimeStr == null || dateTimeStr.trim().isEmpty()) {
            return "";
        }
        try {
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault());
            Date date = sdf.parse(dateTimeStr);
            if (date == null) return dateTimeStr;
            return getViewedAgoShort(date.getTime());
        } catch (Exception e) {
            return dateTimeStr;
        }
    }

    public static String getViewedAgo(long viewedAt) {
        return getViewedAgo(null, viewedAt);
    }

    public static String getViewedAgo(Context context, long viewedAt) {
        long nowMillis = System.currentTimeMillis();

        if (viewedAt <= 0) {
            return context != null ? context.getString(R.string.time_now) : "À l'instant";
        }

        // Cas futur incorrect (ex: téléphone mal réglé ou 2035)
        if (viewedAt > nowMillis + 60000) {
            return context != null ? context.getString(R.string.time_now) : "À l'instant";
        }

        if (viewedAt > nowMillis) {
            long futureDiff = viewedAt - nowMillis;
            long minutes = futureDiff / (60 * 1000);
            long hours = futureDiff / (60 * 60 * 1000);
            long days = futureDiff / (24 * 60 * 60 * 1000);

            if (minutes < 1) {
                return context != null ? context.getString(R.string.time_now) : "À l'instant";
            }

            if (minutes < 60) {
                return context != null
                        ? context.getResources().getQuantityString(R.plurals.time_in_minutes, (int) minutes, (int) minutes)
                        : (minutes == 1 ? "dans 1 minute" : "dans " + minutes + " minutes");
            }

            if (hours < 24) {
                return context != null
                        ? context.getResources().getQuantityString(R.plurals.time_in_hours, (int) hours, (int) hours)
                        : (hours == 1 ? "dans 1 heure" : "dans " + hours + " heures");
            }

            return context != null
                    ? context.getResources().getQuantityString(R.plurals.time_in_days, (int) days, (int) days)
                    : (days == 1 ? "dans 1 jour" : "dans " + days + " jours");
        }

        LocalDateTime viewedDateTime =
                Instant.ofEpochMilli(viewedAt)
                        .atZone(ZoneId.systemDefault())
                        .toLocalDateTime();

        long diffMillis = nowMillis - viewedAt;
        long minutes = diffMillis / (60 * 1000);
        long hours = diffMillis / (60 * 60 * 1000);
        long days = diffMillis / (24 * 60 * 60 * 1000);

        if (minutes < 1) {
            return context != null ? context.getString(R.string.time_now) : "À l'instant";
        }

        if (minutes < 60) {
            return context != null
                    ? context.getResources().getQuantityString(R.plurals.time_minutes, (int) minutes, (int) minutes)
                    : (minutes == 1 ? "il y a 1 minute" : "il y a " + minutes + " minutes");
        }

        if (hours < 24) {
            return context != null
                    ? context.getResources().getQuantityString(R.plurals.time_hours, (int) hours, (int) hours)
                    : (hours == 1 ? "il y a 1 heure" : "il y a " + hours + " heures");
        }

        if (days < 7) {
            return context != null
                    ? context.getResources().getQuantityString(R.plurals.time_days, (int) days, (int) days)
                    : (days == 1 ? "il y a 1 jour" : "il y a " + days + " jours");
        }

        LocalDate viewedDate = viewedDateTime.toLocalDate();
        LocalDate today = LocalDate.now();
        Period period = Period.between(viewedDate, today);

        int years = period.getYears();
        int months = period.getMonths();

        // Gestion des très vieilles dates (>= 5 ans)
        if (years >= 5) {
            SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.FRANCE);
            return sdf.format(new Date(viewedAt));
        }

        if (years == 0) {
            if (months == 0) {
                if (days >= 28) {
                    months = 1;
                } else {
                    int weeks = Math.max(1, (int) (days / 7));
                    return context != null
                            ? context.getResources().getQuantityString(R.plurals.time_weeks, weeks, weeks)
                            : (weeks == 1 ? "il y a 1 semaine" : "il y a " + weeks + " semaines");
                }
            }
            return context != null
                    ? context.getResources().getQuantityString(R.plurals.time_months, months, months)
                    : (months == 1 ? "il y a 1 mois" : "il y a " + months + " mois");
        }

        return context != null
                ? context.getResources().getQuantityString(R.plurals.time_years, years, years)
                : (years == 1 ? "il y a 1 an" : "il y a " + years + " ans");
    }

    public static String getViewedAgoShort(long viewedAt) {
        long now = System.currentTimeMillis();

        if (viewedAt <= 0 || viewedAt > now + 60000) {
            return "À l'instant";
        }

        long diff = now - viewedAt;

        long minutes = diff / (60 * 1000);
        long hours = diff / (60 * 60 * 1000);
        long days = diff / (24 * 60 * 60 * 1000);

        if (minutes < 1) return "À l'instant";
        if (minutes < 60) return minutes + " min";
        if (hours < 24) return hours + " h";
        if (days < 7) return days + " j";

        LocalDate viewedDate = Instant.ofEpochMilli(viewedAt)
                .atZone(ZoneId.systemDefault())
                .toLocalDate();
        LocalDate today = LocalDate.now();
        Period period = Period.between(viewedDate, today);

        int years = period.getYears();
        int months = period.getMonths();
        int totalMonths = years * 12 + months;

        if (years >= 5) {
            return new SimpleDateFormat("dd/MM/yyyy", Locale.FRANCE).format(new Date(viewedAt));
        }

        if (totalMonths < 12) {
            if (totalMonths == 0 && days >= 28) totalMonths = 1;
            return totalMonths + " mois";
        }

        if (years > 0) {
            if (months > 0) {
                return years + " an" + (years > 1 ? "s" : "") + " " + months + " mois";
            }
            return years + " an" + (years > 1 ? "s" : "");
        }

        return new SimpleDateFormat("dd/MM/yyyy", Locale.FRANCE).format(new Date(viewedAt));
    }
}
