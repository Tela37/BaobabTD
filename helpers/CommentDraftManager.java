package td.teladoum.baobab.helpers;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Gestionnaire de brouillons persistants pour les commentaires et réponses (Style Facebook).
 * Assure qu'une rotation d'écran, une minimisation ou une fermeture accidentelle ne perd jamais la saisie.
 */
public class CommentDraftManager {

    private static final String PREF_NAME = "baobab_comment_drafts";
    private static final String KEY_COMMENT_DRAFT_PREFIX = "draft_comment_post_";
    private static final String KEY_REPLY_DRAFT_PREFIX = "draft_reply_comment_";

    public static void saveCommentDraft(Context context, int postId, String draftText) {
        SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        prefs.edit().putString(KEY_COMMENT_DRAFT_PREFIX + postId, draftText).apply();
    }

    public static String getCommentDraft(Context context, int postId) {
        SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        return prefs.getString(KEY_COMMENT_DRAFT_PREFIX + postId, "");
    }

    public static void clearCommentDraft(Context context, int postId) {
        SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        prefs.edit().remove(KEY_COMMENT_DRAFT_PREFIX + postId).apply();
    }

    public static void saveReplyDraft(Context context, int parentCommentId, String draftText) {
        SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        prefs.edit().putString(KEY_REPLY_DRAFT_PREFIX + parentCommentId, draftText).apply();
    }

    public static String getReplyDraft(Context context, int parentCommentId) {
        SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        return prefs.getString(KEY_REPLY_DRAFT_PREFIX + parentCommentId, "");
    }

    public static void clearReplyDraft(Context context, int parentCommentId) {
        SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        prefs.edit().remove(KEY_REPLY_DRAFT_PREFIX + parentCommentId).apply();
    }
}
