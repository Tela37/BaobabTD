package td.teladoum.baobab.utils;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Gestionnaire de brouillons persistant pour les commentaires et réponses (Style Facebook / Chat).
 * Utilise SharedPreferences avec des clés dédiées par post (ex: draft_comment_post_123, draft_reply_post_123).
 */
public class CommentDraftManager {

    private static final String PREF_COMMENT_DRAFTS = "baobab_comment_drafts_pref";
    private static final String KEY_COMMENT_DRAFT_PREFIX = "draft_comment_post_";
    private static final String KEY_REPLY_DRAFT_PREFIX = "draft_reply_post_";
    private static final String KEY_REPLY_COMMENT_ID_PREFIX = "reply_comment_id_post_";

    private final SharedPreferences prefs;

    public CommentDraftManager(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREF_COMMENT_DRAFTS, Context.MODE_PRIVATE);
    }

    public void saveCommentDraft(int postId, String draftText) {
        prefs.edit().putString(KEY_COMMENT_DRAFT_PREFIX + postId, draftText != null ? draftText : "").apply();
    }

    public String getCommentDraft(int postId) {
        return prefs.getString(KEY_COMMENT_DRAFT_PREFIX + postId, "");
    }

    public void saveReplyDraft(int postId, String replyText, Integer replyingToCommentId) {
        SharedPreferences.Editor editor = prefs.edit();
        editor.putString(KEY_REPLY_DRAFT_PREFIX + postId, replyText != null ? replyText : "");
        if (replyingToCommentId != null) {
            editor.putInt(KEY_REPLY_COMMENT_ID_PREFIX + postId, replyingToCommentId);
        } else {
            editor.remove(KEY_REPLY_COMMENT_ID_PREFIX + postId);
        }
        editor.apply();
    }

    public String getReplyDraft(int postId) {
        return prefs.getString(KEY_REPLY_DRAFT_PREFIX + postId, "");
    }

    public int getReplyingToCommentId(int postId) {
        return prefs.getInt(KEY_REPLY_COMMENT_ID_PREFIX + postId, -1);
    }

    public void clearDrafts(int postId) {
        prefs.edit()
                .remove(KEY_COMMENT_DRAFT_PREFIX + postId)
                .remove(KEY_REPLY_DRAFT_PREFIX + postId)
                .remove(KEY_REPLY_COMMENT_ID_PREFIX + postId)
                .apply();
    }
}
