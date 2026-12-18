package td.teladoum.baobab.utils;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;

import java.util.HashSet;
import java.util.Set;

/**
 * Gestion de la session locale de Baobab.
 * Compatible avec les signatures publiques utilisees par les activites.
 * SharedPreferences ne remplace ni Firebase Authentication ni un stockage securise.
 */
public class SessionManager {

    private static final String PREF_NAME = "BaobabSession";
    private static final String KEY_IS_LOGGED_IN = "isLoggedIn";
    private static final String KEY_USER_ID = "userId";
    private static final String KEY_EMAIL = "email";
    private static final String KEY_NAME = "name";
    private static final String KEY_PROFILE_IMAGE = "profileImage";
    private static final String KEY_FIREBASE_UID = "firebaseUid";
    private static final String KEY_ADS_ENABLED = "adsEnabled";
    private static final String KEY_PRIVATE_PIN = "privatePin";
    private static final String KEY_ACTIVE_BADGES = "activeBadges_";
    private static final String KEY_PROFILE_CREATED = "profileCreated";
    private static final String KEY_DARK_MODE = "dark_mode";
    private static final String KEY_SAVED_POSTS = "savedPosts_";

    private final SharedPreferences prefs;

    public SessionManager(Context context) {
        if (context == null) {
            throw new IllegalArgumentException("Le contexte Android est obligatoire");
        }
        prefs = context.getApplicationContext()
                .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    /** Signature historique : identifiant, email, nom. */
    public void createSession(int userId, String email, String name) {
        createSessionInternal(userId, name, email, null, null, false);
    }

    /** Signature historique : identifiant, nom, email, image. */
    public void createSession(int userId, String name, String email, String profileImage) {
        createSessionInternal(userId, name, email, profileImage, null, true);
    }

    /** Signature historique : identifiant, nom, email, image, UID Firebase. */
    public void createSession(int userId, String name, String email,
                              String profileImage, String firebaseUid) {
        createSessionInternal(userId, name, email, profileImage, firebaseUid, true);
    }

    private synchronized void createSessionInternal(int userId, String name, String email,
                                                    String profileImage, String firebaseUid,
                                                    boolean imageProvided) {
        if (userId <= 0) {
            // Un identifiant invalide ne doit jamais ouvrir une session active.
            return;
        }
        final int previousId = prefs.getInt(KEY_USER_ID, -1);
        final boolean switchingAccount = previousId > 0 && previousId != userId;
        SharedPreferences.Editor edit = prefs.edit();
        if (switchingAccount) {
            // Nettoyer toutes les informations propres a l'ancien compte.
            // Conserver uniquement les preferences d'affichage globales.
            boolean darkMode = isDarkMode();
            boolean adsEnabled = isAdsEnabled();
            edit.clear();
            edit.putBoolean(KEY_DARK_MODE, darkMode);
            edit.putBoolean(KEY_ADS_ENABLED, adsEnabled);
        }
        edit.putBoolean(KEY_IS_LOGGED_IN, true);
        edit.putInt(KEY_USER_ID, userId);
        edit.putString(KEY_NAME, safe(name));
        edit.putString(KEY_EMAIL, safe(email));
        // L'image et l'UID restent ceux du meme utilisateur si non fournis.
        if (imageProvided) edit.putString(KEY_PROFILE_IMAGE, safe(profileImage));
        else if (switchingAccount) edit.remove(KEY_PROFILE_IMAGE);
        if (firebaseUid != null) edit.putString(KEY_FIREBASE_UID, firebaseUid);
        else if (switchingAccount) edit.remove(KEY_FIREBASE_UID);
        edit.apply();
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }

    public boolean isLoggedIn() {
        return prefs.getBoolean(KEY_IS_LOGGED_IN, false)
                && prefs.getInt(KEY_USER_ID, -1) > 0;
    }

    public int getUserId() {
        return isLoggedIn() ? prefs.getInt(KEY_USER_ID, -1) : -1;
    }

    public String getFirebaseUid() {
        String uid = prefs.getString(KEY_FIREBASE_UID, "");
        if (uid != null && !uid.isEmpty()) return uid;
        if (!isLoggedIn()) return "";
        try {
            com.google.firebase.auth.FirebaseUser user =
                    td.teladoum.baobab.firebase.FirebaseHelper.getInstance()
                            .getAuth().getCurrentUser();
            return user != null ? safe(user.getUid()) : "";
        } catch (RuntimeException e) {
            return "";
        }
    }

    public String getEmail() {
        return safe(prefs.getString(KEY_EMAIL, ""));
    }

    public String getName() {
        return safe(prefs.getString(KEY_NAME, ""));
    }

    public String getProfileImage() {
        return safe(prefs.getString(KEY_PROFILE_IMAGE, ""));
    }

    public void setProfileImage(String profileImage) {
        if (!isLoggedIn()) return;
        prefs.edit().putString(KEY_PROFILE_IMAGE, safe(profileImage)).apply();
    }

    public boolean isAdsEnabled() {
        return prefs.getBoolean(KEY_ADS_ENABLED, true);
    }

    public void setAdsEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_ADS_ENABLED, enabled).apply();
    }

    public boolean hasPrivatePin() {
        return !getPrivatePin().trim().isEmpty();
    }

    /**
     * Retrocompatibilite : le PIN est encore stocke en clair.
     * A migrer vers une verification securisee, sans exposer le PIN en lecture.
     */
    public String getPrivatePin() {
        if (!isLoggedIn()) return "";
        return safe(prefs.getString(KEY_PRIVATE_PIN, ""));
    }

    public void setPrivatePin(String pin) {
        if (!isLoggedIn()) return;
        prefs.edit().putString(KEY_PRIVATE_PIN, safe(pin)).apply();
    }

    public void saveActiveBadges(int userId, int count) {
        if (userId <= 0 || !isLoggedIn() || userId != getUserId()) return;
        prefs.edit().putInt(KEY_ACTIVE_BADGES + userId, Math.max(0, count)).apply();
    }

    public int getActiveBadges(int userId) {
        if (userId <= 0 || !isLoggedIn() || userId != getUserId()) return 0;
        return prefs.getInt(KEY_ACTIVE_BADGES + userId, 0);
    }

    public boolean isProfileCreated() {
        return isLoggedIn() && prefs.getBoolean(KEY_PROFILE_CREATED, false);
    }

    public void setProfileCreated(boolean created) {
        if (!isLoggedIn()) return;
        prefs.edit().putBoolean(KEY_PROFILE_CREATED, created).apply();
    }

    /**
     * Efface la session et les preferences propres au compte.
     * Le mode sombre et la preference des publicites restent globaux.
     */
    public synchronized void logout() {
        boolean darkMode = isDarkMode();
        boolean adsEnabled = isAdsEnabled();
        prefs.edit().clear()
                .putBoolean(KEY_DARK_MODE, darkMode)
                .putBoolean(KEY_ADS_ENABLED, adsEnabled)
                .commit();
    }

    public boolean isDarkMode() {
        return prefs.getBoolean(KEY_DARK_MODE, false);
    }

    public void setDarkMode(boolean darkMode) {
        prefs.edit().putBoolean(KEY_DARK_MODE, darkMode).apply();
        AppCompatDelegate.setDefaultNightMode(darkMode
                ? AppCompatDelegate.MODE_NIGHT_YES
                : AppCompatDelegate.MODE_NIGHT_NO);
    }

    /** Retourne toujours une copie defensive, jamais le Set interne des preferences. */
    public Set<String> getSavedPostIds(int userId) {
        if (userId <= 0 || !isLoggedIn() || userId != getUserId()) {
            return new HashSet<>();
        }
        Set<String> stored = prefs.getStringSet(KEY_SAVED_POSTS + userId, null);
        return stored == null ? new HashSet<>() : new HashSet<>(stored);
    }

    public synchronized void savePostId(int userId, String postId) {
        if (postId == null || postId.trim().isEmpty()
                || userId <= 0 || userId != getUserId()) return;
        Set<String> ids = getSavedPostIds(userId);
        if (ids.add(postId)) {
            prefs.edit().putStringSet(KEY_SAVED_POSTS + userId, ids).apply();
        }
    }

    public synchronized void removeSavedPostId(int userId, String postId) {
        if (postId == null || userId <= 0 || userId != getUserId()) return;
        Set<String> ids = getSavedPostIds(userId);
        if (ids.remove(postId)) {
            prefs.edit().putStringSet(KEY_SAVED_POSTS + userId, ids).apply();
        }
    }

    public boolean isPostSaved(int userId, String postId) {
        return postId != null && getSavedPostIds(userId).contains(postId);
    }
}
