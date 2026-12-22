package td.teladoum.baobab.notifications;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;
import com.google.firebase.messaging.RemoteMessage;
import java.util.Map;
import td.teladoum.baobab.utils.SessionManager;

/**
 * Brancher depuis le FirebaseMessagingService DEJA present dans BaobabTD.
 * Le serveur doit expedier des messages FCM data contenant les champs documentes ci-dessous.
 * Ne pas enregistrer un second FirebaseMessagingService en parallele.
 */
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
            Log.w("BaobabChatFCM", "Message ignore : identifiants incomplets");
            return false;
        }
        if (new SessionManager(context).getUserId() != recipientId) return true;
        if (senderId == recipientId) return true;
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
                context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                        != android.content.pm.PackageManager.PERMISSION_GRANTED) return true;

        // Le meme evenement FCM rejoue ne doit pas refaire sonner la notification.
        // L'identifiant d'evenement est le message_id persistant, non l'heure courante.
        String fingerprint = recipientId + "_" + conversationId + "_" + messageId;
        SharedPreferences prefs = context.getSharedPreferences("baobab_fcm_seen", Context.MODE_PRIVATE);
        synchronized (IncomingMessageNotificationRouter.class) {
            if (prefs.getBoolean(fingerprint, false)) return true;
            String senderName = data.get("sender_name");
            String preview = firstNonEmpty(data.get("message_text"), data.get("body"));
            ChatNotificationHelper.show(context, conversationId, senderId, recipientId,
                    messageId, senderName, preview);
            prefs.edit().putBoolean(fingerprint, true).apply();
        }
        return true;
    }

    private static String firstNonEmpty(String first, String second) {
        return first != null && !first.trim().isEmpty() ? first : second;
    }

    private static int positiveNumber(String value) {
        if (value == null) return -1;
        try {
            int answer = Integer.parseInt(value);
            return answer > 0 ? answer : -1;
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }
}
