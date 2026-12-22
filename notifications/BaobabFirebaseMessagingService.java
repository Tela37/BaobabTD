package td.teladoum.baobab.notifications;

import android.content.SharedPreferences;

import androidx.annotation.NonNull;

import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;

import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import td.teladoum.baobab.activities.ChatActivity;
import td.teladoum.baobab.firebase.FirebaseHelper;
import td.teladoum.baobab.utils.AppForegroundManager;
import td.teladoum.baobab.utils.ChatStateManager;
import td.teladoum.baobab.utils.NotificationSoundManager;
import td.teladoum.baobab.utils.SessionManager;

/**
 * Service FCM pour la réception des notifications ciblées (Tokens d'appareil)
 * et par canal/sujet (Topics), évitant la diffusion globale et les doublons.
 */
public class BaobabFirebaseMessagingService extends FirebaseMessagingService {

    private static final String TAG = "BaobabFcmService";
    private static final String PREFS_FCM = "BaobabFcmPrefs";
    private static final String KEY_FCM_TOKEN = "fcm_token";

    private static final int MAX_CACHE_SIZE = 500;
    private static final Set<String> processedMessages =
            Collections.synchronizedSet(new HashSet<>());
    private static final Map<String, Long> recentNotificationTimes = new ConcurrentHashMap<>();
    private static final long DEDUPLICATION_WINDOW_MS = 3000L;

    @Override
    public void onNewToken(@NonNull String token) {
        super.onNewToken(token);
        SharedPreferences prefs = getSharedPreferences(PREFS_FCM, MODE_PRIVATE);
        prefs.edit().putString(KEY_FCM_TOKEN, token).apply();

        SessionManager sessionManager = new SessionManager(this);
        if (sessionManager.isLoggedIn()) {
            FirebaseHelper.getInstance().syncFcmToken(sessionManager.getUserId(), token);
        }
    }

    @Override
    public void onMessageReceived(@NonNull RemoteMessage remoteMessage) {
        super.onMessageReceived(remoteMessage);


        Map<String, String> data = remoteMessage.getData();

        String title = "BaobabTD";
        String body = "";
        int conversationId = -1;
        int groupId = -1;
        String senderName = "Correspondant";
        String profileImageUrl = null;
        String type = "chat";

        // Éviter les doublons si FCM envoie à la fois notification et data
        if (data.isEmpty() && remoteMessage.getNotification() != null) {
            if (remoteMessage.getNotification().getTitle() != null) {
                title = remoteMessage.getNotification().getTitle();
            }
            if (remoteMessage.getNotification().getBody() != null) {
                body = remoteMessage.getNotification().getBody();
            }
        }

        // Les champs sont d'abord analyzes ci-dessous. Ne pas appeler le routeur
        // avant ce tri, sinon la meme notification est affichee deux fois.
        String messageId = data.get("message_id");
        if (messageId == null) {
            messageId = data.get("messageId");
        }

        if (!data.isEmpty()) {
            if (data.containsKey("title") && data.get("title") != null) {
                title = data.get("title");
            }
            if (data.containsKey("body") && data.get("body") != null) {
                body = data.get("body");
            }
            if (data.containsKey("type") && data.get("type") != null) {
                type = data.get("type");
            }
            if (data.containsKey("conversation_id")) {
                String convIdStr = data.get("conversation_id");
                if (convIdStr != null) {
                    try {
                        conversationId = Integer.parseInt(convIdStr);
                    } catch (Exception e) {
                        android.util.Log.e(TAG, "Error parsing conversation_id", e);
                    }
                }
            }
            if (data.containsKey("group_id")) {
                String groupIdStr = data.get("group_id");
                if (groupIdStr != null) {
                    try {
                        groupId = Integer.parseInt(groupIdStr);
                    } catch (Exception e) {
                        android.util.Log.e(TAG, "Error parsing group_id", e);
                    }
                }
            }
            if (data.containsKey("sender_name") && data.get("sender_name") != null) {
                senderName = data.get("sender_name");
            }
            if (data.containsKey("sender_profile_image") && data.get("sender_profile_image") != null) {
                profileImageUrl = data.get("sender_profile_image");
            } else if (data.containsKey("profile_image_url") && data.get("profile_image_url") != null) {
                profileImageUrl = data.get("profile_image_url");
            }
        }

        // Les messages prives passent par UNE SEULE construction Android avec
        // reponse directe et accuse de lecture. Les groupes restent dans la branche existante.
        if (("chat".equalsIgnoreCase(type) || "message".equalsIgnoreCase(type))
                && groupId <= 0 && conversationId > 0) {
            if (AppForegroundManager.isAppForeground()
                    && ChatStateManager.isChatVisible()
                    && ChatStateManager.getActiveConversationId() == conversationId) {
                NotificationSoundManager.playMessageSound(this);
                return;
            }
            try {
                if (IncomingMessageNotificationRouter.handle(this, remoteMessage)) return;
            } catch (Exception error) {
                android.util.Log.e(TAG, "Erreur de notification interactive", error);
            }
            // Anciennes charges utiles sans sender_id/recipient_id/message_id :
            // conserver l'affichage simple pour compatibilite. Elles n'ont pas d'actions.
        }

        // De-duplication des anciens payloads non pris en charge par le routeur.
        // La cle inclut la conversation/le groupe pour ne pas supprimer un autre evenement.
        if (messageId != null) {
            if (processedMessages.contains(type + ":" + conversationId + ":" + groupId + ":" + messageId)) {
                return;
            }
            if (processedMessages.size() > MAX_CACHE_SIZE) {
                processedMessages.clear();
            }
            processedMessages.add(type + ":" + conversationId + ":" + groupId + ":" + messageId);
        }

        // Fenêtre de déduplication temporelle si messageId est absent
        String deduupKey = type + "_" + conversationId + "_" + groupId + "_" + body;
        long now = System.currentTimeMillis();
        Long lastTime = recentNotificationTimes.get(deduupKey);
        if (lastTime != null && (now - lastTime) < DEDUPLICATION_WINDOW_MS) {
            return;
        }
        if (recentNotificationTimes.size() > MAX_CACHE_SIZE) {
            recentNotificationTimes.clear();
        }
        recentNotificationTimes.put(deduupKey, now);

        if (body != null && !body.trim().isEmpty()) {
            if ("friend_request".equalsIgnoreCase(type)) {
                NotificationHelper.showFriendRequestNotification(this, title, body);
            } else if ("notification".equalsIgnoreCase(type) || "general".equalsIgnoreCase(type)) {
                NotificationHelper.showGeneralNotification(this, title, body);
            } else {
                if ("chat".equalsIgnoreCase(type)) {
                    if (AppForegroundManager.isAppForeground()
                            && ChatStateManager.isChatVisible()
                            && ChatStateManager.getActiveConversationId() == conversationId) {
                        NotificationSoundManager.playMessageSound(this);
                        return;
                    }
                } else if ("group_chat".equalsIgnoreCase(type) || groupId != -1) {
                    if (AppForegroundManager.isAppForeground()
                            && ChatStateManager.isChatVisible()
                            && ChatStateManager.getActiveGroupId() == groupId) {
                        NotificationSoundManager.playMessageSound(this);
                        return;
                    }
                    NotificationHelper.showGroupChatNotification(this, title, body, groupId, senderName, profileImageUrl);
                    return;
                } else if (ChatActivity.isChatVisible) {
                    NotificationSoundManager.playMessageSound(this);
                    return;
                }
                NotificationHelper.showChatNotification(this, title, body, conversationId, senderName, profileImageUrl);
            }
        }
    }
}
