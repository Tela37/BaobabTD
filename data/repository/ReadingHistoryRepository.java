package td.teladoum.baobab.data.repository;

import android.content.Context;
import android.content.SharedPreferences;

public class ReadingHistoryRepository {

    private static final String PREF_NAME = "reading_history";
    private final SharedPreferences preferences;

    public ReadingHistoryRepository(Context context) {
        preferences = context.getSharedPreferences(
                PREF_NAME,
                Context.MODE_PRIVATE
        );
    }

    public void saveHistory(
            String livreId,
            int userId,
            int page) {

        if (livreId == null || livreId.isEmpty()) return;

        preferences.edit()
                .putInt(userId + "_" + livreId + "_page", page)
                .putLong(
                        userId + "_" + livreId + "_date",
                        System.currentTimeMillis()
                )
                .apply();
    }

    public int getLastPage(
            String livreId,
            int userId) {

        if (livreId == null || livreId.isEmpty()) return 0;

        return preferences.getInt(
                userId + "_" + livreId + "_page",
                0
        );
    }

    public long getLastReadingDate(
            String livreId,
            int userId) {

        if (livreId == null || livreId.isEmpty()) return 0L;

        return preferences.getLong(
                userId + "_" + livreId + "_date",
                0L
        );
    }
}
