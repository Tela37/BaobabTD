package td.teladoum.baobab.utils;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashSet;
import java.util.Set;

/**
 * Gestionnaire des favoris et signets de pages pour les documents PDF (PdfBookmarkManager).
 */
public class PdfBookmarkManager {

    private static final String PREF_NAME = "pdf_bookmarks_prefs";
    private final SharedPreferences preferences;

    public PdfBookmarkManager(Context context) {
        this.preferences = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public boolean isPageBookmarked(String livreId, int userId, int pageIndex) {
        if (livreId == null) return false;
        String key = userId + "_" + livreId + "_bookmarks";
        Set<String> bookmarks = preferences.getStringSet(key, new HashSet<>());
        return bookmarks.contains(String.valueOf(pageIndex));
    }

    public void toggleBookmark(String livreId, int userId, int pageIndex) {
        if (livreId == null) return;
        String key = userId + "_" + livreId + "_bookmarks";
        Set<String> bookmarks = new HashSet<>(preferences.getStringSet(key, new HashSet<>()));
        String pageStr = String.valueOf(pageIndex);

        if (bookmarks.contains(pageStr)) {
            bookmarks.remove(pageStr);
        } else {
            bookmarks.add(pageStr);
        }

        preferences.edit().putStringSet(key, bookmarks).apply();
    }

    public Set<String> getBookmarks(String livreId, int userId) {
        if (livreId == null) return new HashSet<>();
        String key = userId + "_" + livreId + "_bookmarks";
        return preferences.getStringSet(key, new HashSet<>());
    }
}
