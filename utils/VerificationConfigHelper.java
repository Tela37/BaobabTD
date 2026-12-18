package td.teladoum.baobab.utils;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Utilitaire pour gérer la configuration globale de la vérification de téléphone
 * définie par le Fondateur ou le Super Administrateur depuis l'AdminActivity.
 */
public class VerificationConfigHelper {

    private static final String PREF_NAME = "BaobabAdminSettings";
    public static final String KEY_MODE = "phone_verify_mode"; // "choice", "whatsapp", "sms"

    public static String getVerificationMode(Context context) {
        if (context == null) return "choice";
        SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        return prefs.getString(KEY_MODE, "choice");
    }

    public static void setVerificationMode(Context context, String mode) {
        if (context == null) return;
        SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        prefs.edit().putString(KEY_MODE, mode).apply();
    }
}
