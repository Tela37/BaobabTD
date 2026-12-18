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

public class ReplyReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        Bundle results = RemoteInput.getResultsFromIntent(intent);
        if (results == null) return;

        CharSequence replySeq = results.getCharSequence("key_text_reply");
        if (replySeq == null) {
            replySeq = results.getCharSequence("key_reply");
        }
        if (replySeq == null || TextUtils.isEmpty(replySeq)) return;
        String reply = replySeq.toString().trim();

        String conversationIdStr = intent.getStringExtra("conversationId");
        int conversationId = intent.getIntExtra("conversation_id", -1);
        if (conversationId == -1 && conversationIdStr != null) {
            try {
                conversationId = Integer.parseInt(conversationIdStr);
            } catch (Exception ignored) {}
        }

        int notificationId = intent.getIntExtra("notification_id", -1);

        SessionManager sessionManager = new SessionManager(context);
        int currentUserId = sessionManager.getUserId();

        if (conversationId > 0 && currentUserId > 0 && !reply.isEmpty()) {
            MessageRepository messageRepository = new MessageRepository(context);
            messageRepository.sendMessage(conversationId, currentUserId, reply);
        }

        if (notificationId != -1) {
            try {
                NotificationManagerCompat.from(context).cancel(notificationId);
            } catch (Exception ignored) {}
        }
    }
}
