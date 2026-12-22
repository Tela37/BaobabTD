package td.teladoum.baobab.notifications;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.util.Log;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.app.RemoteInput;
import td.teladoum.baobab.activities.ChatActivity;
import td.teladoum.baobab.repositories.MessageRepository;
import td.teladoum.baobab.utils.SessionManager;
import td.teladoum.baobab.firebase.FirebaseHelper;
import td.teladoum.baobab.utils.ChatStateManager;

/** A appeler UNIQUEMENT pour une notification de message prive. */
public final class ChatNotificationHelper {
    public static final String CHANNEL_ID = "baobab_private_messages_v2";
    private static final String INPUT_KEY = "baobab_inline_reply";
    private static final String ACTION_REPLY = "td.teladoum.baobab.CHAT_REPLY";
    private static final String ACTION_READ = "td.teladoum.baobab.CHAT_READ";
    private static final String EXTRA_CONVERSATION = "conversation_id";
    private static final String EXTRA_SENDER = "sender_id";
    private static final String EXTRA_RECIPIENT = "recipient_id";
    private static final String EXTRA_MESSAGE = "message_id";
    private static final String EXTRA_NOTIFICATION = "notification_id";

    private ChatNotificationHelper() {}

    public static void show(Context context, int conversationId, int senderId,
                            int recipientId, int messageId, String senderName,
                            String messageText) {
        if (conversationId <= 0 || senderId <= 0 || recipientId <= 0 || messageId <= 0) return;
        if (!ChatStateManager.shouldShowChatNotification(conversationId)) return;
        if (new SessionManager(context).getUserId() != recipientId) return;

        NotificationManager manager = (NotificationManager)
                context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) return;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, "Messages prives", NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription("Messages et reponses BaobabTD");
            manager.createNotificationChannel(channel);
        }

        int notificationId = ("chat_" + conversationId).hashCode() & 0x7fffffff;
        Intent openIntent = new Intent(context, ChatActivity.class);
        openIntent.putExtra(EXTRA_CONVERSATION, conversationId);
        openIntent.putExtra("receiver_id", senderId);
        openIntent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent open = PendingIntent.getActivity(context, notificationId, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent replyIntent = new Intent(context, ActionReceiver.class).setAction(ACTION_REPLY);
        fill(replyIntent, conversationId, senderId, recipientId, messageId, notificationId);
        PendingIntent reply = PendingIntent.getBroadcast(context, notificationId * 2,
                replyIntent, PendingIntent.FLAG_UPDATE_CURRENT | mutableFlags());
        RemoteInput input = new RemoteInput.Builder(INPUT_KEY).setLabel("Repondre au message").build();

        Intent readIntent = new Intent(context, ActionReceiver.class).setAction(ACTION_READ);
        fill(readIntent, conversationId, senderId, recipientId, messageId, notificationId);
        PendingIntent read = PendingIntent.getBroadcast(context, notificationId * 2 + 1,
                readIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent settings = new Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS);
        settings.putExtra(Settings.EXTRA_APP_PACKAGE, context.getPackageName());
        settings.putExtra(Settings.EXTRA_CHANNEL_ID, CHANNEL_ID);
        PendingIntent silence = PendingIntent.getActivity(context, notificationId + 7,
                settings, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_email)
                .setContentTitle(senderName != null ? senderName : "Nouveau message")
                .setContentText(messageText != null ? messageText : "Nouveau message")
                .setStyle(new NotificationCompat.BigTextStyle().bigText(messageText != null ? messageText : "Nouveau message"))
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setGroup("chat_" + recipientId + "_" + conversationId)
                .setContentIntent(open).setAutoCancel(true)
                .addAction(new NotificationCompat.Action.Builder(0, "Repondre", reply)
                        .addRemoteInput(input).setAllowGeneratedReplies(true).build())
                .addAction(0, "Marquer comme lu", read)
                .addAction(0, "Gerer le silence", silence);
        if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(
                android.Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) return;
        NotificationManagerCompat.from(context).notify(notificationId, builder.build());
    }

    private static int mutableFlags() {
        return Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0;
    }
    private static void fill(Intent i, int conversation, int sender, int recipient,
                             int message, int notification) {
        i.putExtra(EXTRA_CONVERSATION, conversation);
        i.putExtra(EXTRA_SENDER, sender);
        i.putExtra(EXTRA_RECIPIENT, recipient);
        i.putExtra(EXTRA_MESSAGE, message);
        i.putExtra(EXTRA_NOTIFICATION, notification);
    }

    /** Declarer cette classe imbriquee dans AndroidManifest.xml, exported=false. */
    public static final class ActionReceiver extends BroadcastReceiver {
        @Override public void onReceive(Context context, Intent intent) {
            if (intent == null) return;
            int recipient = intent.getIntExtra(EXTRA_RECIPIENT, -1);
            int conversation = intent.getIntExtra(EXTRA_CONVERSATION, -1);
            int message = intent.getIntExtra(EXTRA_MESSAGE, -1);
            int notification = intent.getIntExtra(EXTRA_NOTIFICATION, -1);
            if (recipient <= 0 || conversation <= 0 || message <= 0 ||
                    new SessionManager(context).getUserId() != recipient) return;
            String action = intent.getAction();
            if (ACTION_REPLY.equals(action)) {
                Bundle results = RemoteInput.getResultsFromIntent(intent);
                CharSequence value = results != null ? results.getCharSequence(INPUT_KEY) : null;
                String text = value == null ? "" : value.toString().trim();
                if (text.isEmpty()) return;
                PendingResult pending = goAsync();
                new Thread(() -> {
                    try {
                        boolean accepted = new MessageRepository(context)
                                .sendMessage(conversation, recipient, text);
                        if (accepted) NotificationManagerCompat.from(context).cancel(notification);
                    } catch (Exception e) {
                        Log.e("ChatNotification", "Reponse impossible", e);
                    } finally {
                        pending.finish();
                    }
                }).start();
            } else if (ACTION_READ.equals(action)) {
                com.google.firebase.database.DatabaseReference ref = FirebaseHelper.getInstance()
                        .getRealtimeDb().getReference("messages")
                        .child(String.valueOf(conversation)).child(String.valueOf(message));
                ref.get().addOnSuccessListener(snapshot -> {
                    Integer actualSender = snapshot.child("senderId").getValue(Integer.class);
                    if (actualSender == null || actualSender == recipient) return;
                    ref.child("read").setValue(true)
                            .addOnSuccessListener(unused -> NotificationManagerCompat.from(context).cancel(notification))
                            .addOnFailureListener(error -> Log.e("ChatNotification", "Lecture non enregistree", error));
                });
            }
        }
    }
}
