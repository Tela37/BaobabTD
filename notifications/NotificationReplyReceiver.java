package td.teladoum.baobab.notifications;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;

import androidx.core.app.NotificationManagerCompat;
import androidx.core.app.RemoteInput;

import td.teladoum.baobab.repositories.MessageRepository;
import td.teladoum.baobab.utils.SessionManager;

public class NotificationReplyReceiver extends BroadcastReceiver {

    public static final String ACTION_MARK_READ = "td.teladoum.baobab.ACTION_MARK_READ";
    public static final String ACTION_LIKE = "td.teladoum.baobab.ACTION_LIKE";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        String action = intent.getAction();
        int conversationId = intent.getIntExtra("conversation_id", -1);
        int notificationId = intent.getIntExtra("notification_id", -1);

        SessionManager sessionManager = new SessionManager(context);
        int currentUserId = sessionManager.getUserId();

        MessageRepository messageRepo = new MessageRepository(context);

        if (ACTION_MARK_READ.equals(action)) {
            if (conversationId > 0 && currentUserId > 0) {
                messageRepo.markMessagesAsRead(conversationId, currentUserId);
            }
            if (notificationId != -1) {
                try {
                    NotificationManagerCompat.from(context).cancel(notificationId);
                } catch (Exception ignored) {}
            }
        } else if (ACTION_LIKE.equals(action)) {
            if (conversationId > 0 && currentUserId > 0) {
                int lastMsgId = messageRepo.getLastMessageId(conversationId);
                if (lastMsgId > 0) {
                    messageRepo.setMessageReaction(lastMsgId, currentUserId, "👍");
                }
            }
            if (notificationId != -1) {
                try {
                    NotificationManagerCompat.from(context).cancel(notificationId);
                } catch (Exception ignored) {}
            }
        } else {
            // Default: RemoteInput Reply
            Bundle remoteInputResults = RemoteInput.getResultsFromIntent(intent);
            if (remoteInputResults != null) {
                CharSequence replyText = remoteInputResults.getCharSequence("key_text_reply");
                if (replyText == null) {
                    replyText = remoteInputResults.getCharSequence("key_reply");
                }
                if (replyText != null && !TextUtils.isEmpty(replyText)) {
                    if (conversationId > 0 && currentUserId > 0) {
                        messageRepo.sendMessage(conversationId, currentUserId, replyText.toString().trim());
                        messageRepo.markMessagesAsRead(conversationId, currentUserId);
                    }
                }
            }
            if (notificationId != -1) {
                try {
                    NotificationManagerCompat.from(context).cancel(notificationId);
                } catch (Exception ignored) {}
            }
        }
    }
}
