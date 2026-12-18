package td.teladoum.baobab.managers;

import android.content.Context;
import android.content.SharedPreferences;

public class CommentDraftManager {

    private static final String PREFS =
            "comment_drafts";

    private static final String KEY_COMMENT =
            "comment_";

    private static final String KEY_REPLY =
            "reply_";

    public static void saveDraft(
            Context context,
            int postId,
            String text) {

        SharedPreferences prefs =
                context.getSharedPreferences(
                        PREFS,
                        Context.MODE_PRIVATE
                );

        prefs.edit()
                .putString(
                        KEY_COMMENT + postId,
                        text
                )
                .apply();
    }

    public static String getDraft(
            Context context,
            int postId) {

        SharedPreferences prefs =
                context.getSharedPreferences(
                        PREFS,
                        Context.MODE_PRIVATE
                );

        return prefs.getString(
                KEY_COMMENT + postId,
                ""
        );
    }

    public static void saveReplyId(
            Context context,
            int postId,
            int replyId) {

        SharedPreferences prefs =
                context.getSharedPreferences(
                        PREFS,
                        Context.MODE_PRIVATE
                );

        prefs.edit()
                .putInt(
                        KEY_REPLY + postId,
                        replyId
                )
                .apply();
    }

    public static int getReplyId(
            Context context,
            int postId) {

        SharedPreferences prefs =
                context.getSharedPreferences(
                        PREFS,
                        Context.MODE_PRIVATE
                );

        return prefs.getInt(
                KEY_REPLY + postId,
                -1
        );
    }

    public static void clear(
            Context context,
            int postId) {

        SharedPreferences prefs =
                context.getSharedPreferences(
                        PREFS,
                        Context.MODE_PRIVATE
                );

        prefs.edit()

                .remove(
                        KEY_COMMENT + postId
                )

                .remove(
                        KEY_REPLY + postId
                )

                .apply();
    }
}
