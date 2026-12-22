package td.teladoum.baobab.notifications;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;
import com.google.firebase.messaging.RemoteMessage;
import java.util.Map;
import td.teladoum.baobab.utils.ChatStateManager;
import td.teladoum.baobab.utils.SessionManager;

/** Route uniquement les anciens payloads data FCM complets pour messages prives. */
public final class IncomingMessageNotificationRouter {
    private IncomingMessageNotificationRouter() {}
    public static boolean handle(Context context, RemoteMessage incoming) {
        if (context == null || incoming == null) return false;
        Map<String, String> data = incoming.getData();
        if (data == null || data.isEmpty()) return false;
        String kind = data.get("type");
        if (!"MESSAGE".equalsIgnoreCase(kind) && !"CHAT".equalsIgnoreCase(kind)) return false;
        int conversationId = positiveNumber(data.get("conversation_id"));
        int senderId = positiveNumber(data.get("sender_id"));
        int recipientId = positiveNumber(data.get("recipient_id"));
        int messageId = positiveNumber(firstNonEmpty(data.get("message_id"), data.get("messageId")));
        if (conversationId <= 0 || senderId <= 0 || recipientId <= 0 || messageId <= 0) {
            Log.w("BaobabChatFCM", "Payload partiel : routage legacy");
            return false;
        }
        if (new SessionManager(context).getUserId() != recipientId || senderId == recipientId) return true;
        String fingerprint = recipientId + "_" + conversationId + "_" + messageId;
        SharedPreferences prefs = context.getSharedPreferences("baobab_fcm_seen", Context.MODE_PRIVATE);
        synchronized (IncomingMessageNotificationRouter.class) {
            if (prefs.getBoolean(fingerprint, false)) return true;
            if (!ChatStateManager.shouldShowChatNotification(conversationId)) {
                prefs.edit().putBoolean(fingerprint, true).apply();
                return true;
            }
            if (android.os.Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(
                    android.Manifest.permission.POST_NOTIFICATIONS)
                    != android.content.pm.PackageManager.PERMISSION_GRANTED) return true;
            ChatNotificationHelper.show(context, conversationId, senderId, recipientId,
                    messageId, data.get("sender_name"),
                    firstNonEmpty(data.get("message_text"), data.get("body")));
            prefs.edit().putBoolean(fingerprint, true).apply();
        }
        return true;
    }
    private static String firstNonEmpty(String a, String b) {
        return a != null && !a.trim().isEmpty() ? a : b;
    }
    private static int positiveNumber(String value) {
        try { int n = Integer.parseInt(value); return n > 0 ? n : -1; }
        catch (Exception ignored) { return -1; }
    }
}
