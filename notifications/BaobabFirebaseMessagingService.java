package td.teladoum.baobab.notifications;

import android.content.SharedPreferences;
import android.util.Log;
import androidx.annotation.NonNull;
import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import td.teladoum.baobab.firebase.FirebaseHelper;
import td.teladoum.baobab.utils.ChatStateManager;
import td.teladoum.baobab.utils.SessionManager;

/** Un seul point d'entree pour les messages FCM data. */
public class BaobabFirebaseMessagingService extends FirebaseMessagingService {
    private static final String TAG = "BaobabFcmService";
    private static final Map<String, Long> recentLegacy = new ConcurrentHashMap<>();
    private static final long LEGACY_WINDOW_MS = 3000L;

    @Override public void onNewToken(@NonNull String token) {
        super.onNewToken(token);
        SharedPreferences prefs = getSharedPreferences("BaobabFcmPrefs", MODE_PRIVATE);
        prefs.edit().putString("fcm_token", token).apply();
        SessionManager session = new SessionManager(this);
        if (session.isLoggedIn() && session.getUserId() > 0)
            FirebaseHelper.getInstance().syncFcmToken(session.getUserId(), token);
    }

    @Override public void onMessageReceived(@NonNull RemoteMessage remote) {
        super.onMessageReceived(remote);
        Map<String, String> data = remote.getData();
        if (data == null || data.isEmpty()) {
            // Notification-only en arriere-plan : Android peut l'afficher automatiquement.
            return;
        }
        String type = get(data, "type", "chat");
        int conversationId = number(data.get("conversation_id"));
        int groupId = number(data.get("group_id"));
        int senderId = number(data.get("sender_id"));
        int recipientId = number(data.get("recipient_id"));
        int self = new SessionManager(this).getUserId();
        if (self <= 0) return;
        if (recipientId > 0 && recipientId != self) return;
        if (senderId > 0 && senderId == self) return;
        // La route moderne possede deja sa propre deduplication durable.
        if (("chat".equalsIgnoreCase(type) || "message".equalsIgnoreCase(type))
                && groupId <= 0 && conversationId > 0) {
            try {
                if (IncomingMessageNotificationRouter.handle(this, remote)) return;
            } catch (Exception error) { Log.e(TAG, "Router", error); }
        }
        String body = get(data, "body", get(data, "message_text", ""));
        if (body.trim().isEmpty()) return;
        String title = get(data, "title", "BaobabTD");
        String senderName = get(data, "sender_name", "Correspondant");
        String avatar = get(data, "sender_profile_image", data.get("profile_image_url"));
        String msgId = get(data, "message_id", data.get("messageId"));
        String key = type + ":" + conversationId + ":" + groupId + ":" +
                (msgId != null ? msgId : body);
        long now = System.currentTimeMillis();
        Long prev = recentLegacy.putIfAbsent(key, now);
        if (prev != null) {
            if (now - prev < LEGACY_WINDOW_MS) return;
            recentLegacy.put(key, now);
        }
        if (recentLegacy.size() > 500) recentLegacy.entrySet().removeIf(e -> now - e.getValue() > LEGACY_WINDOW_MS);
        if ("friend_request".equalsIgnoreCase(type)) {
            NotificationHelper.showFriendRequestNotification(this, title, body);
        } else if ("notification".equalsIgnoreCase(type) || "general".equalsIgnoreCase(type)) {
            NotificationHelper.showGeneralNotification(this, title, body);
        } else if ("group_chat".equalsIgnoreCase(type) || groupId > 0) {
            if (groupId <= 0 || !ChatStateManager.shouldShowGroupNotification(groupId)) return;
            NotificationHelper.showGroupChatNotification(this, title, body, groupId, senderName, avatar);
        } else if ("chat".equalsIgnoreCase(type) || "message".equalsIgnoreCase(type)) {
            if (conversationId <= 0 || !ChatStateManager.shouldShowChatNotification(conversationId)) return;
            NotificationHelper.showChatNotification(this, title, body, conversationId, senderName, avatar);
        } else {
            Log.d(TAG, "Type FCM non gere: " + type);
        }
    }
    private static String get(Map<String, String> data, String key, String fallback) {
        String v = data.get(key);
        return v == null || v.trim().isEmpty() ? fallback : v;
    }
    private static int number(String value) {
        try { return Integer.parseInt(value); }
        catch (Exception ignored) { return -1; }
    }
}
