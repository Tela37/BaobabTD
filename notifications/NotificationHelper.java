package td.teladoum.baobab.notifications;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import td.teladoum.baobab.R;
import td.teladoum.baobab.activities.AcceuilActivity;
import td.teladoum.baobab.activities.AmiActivity;
import td.teladoum.baobab.activities.CallActivity;
import td.teladoum.baobab.activities.ChatActivity;
import td.teladoum.baobab.activities.GroupChatActivity;
import td.teladoum.baobab.activities.NotificationActivity;
import td.teladoum.baobab.utils.ChatStateManager;

public class NotificationHelper {

    public static final String CHANNEL_ID = "chat_messages_channel";
    private static final int BADGE_NOTIF_ID = 99991;

    public static void createNotificationChannel(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.notification_channel_name),
                    NotificationManager.IMPORTANCE_HIGH
            );
            channel.setDescription(context.getString(R.string.notification_channel_desc));
            channel.setShowBadge(true);

            NotificationManager manager = context.getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }

    public static void updateAppBadge(Context context, int totalUnreadCount) {
        if (context == null) return;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                return;
            }
        }

        createNotificationChannel(context);
        NotificationManagerCompat manager = NotificationManagerCompat.from(context);

        if (totalUnreadCount <= 0) {
            try {
                manager.cancel(BADGE_NOTIF_ID);
            } catch (Exception ignored) {}
            return;
        }

        Intent intent = new Intent(context, AcceuilActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pendingIntent = PendingIntent.getActivity(
                context,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.baobab)
                .setContentTitle(context.getString(R.string.app_name))
                .setContentText(context.getString(R.string.notification_unread_format, totalUnreadCount))
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setNumber(totalUnreadCount)
                .setBadgeIconType(NotificationCompat.BADGE_ICON_SMALL)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent);

        try {
            manager.notify(BADGE_NOTIF_ID, builder.build());
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void showChatNotification(Context context,
                                            String title,
                                            String body,
                                            int conversationId,
                                            String receiverName) {
        showChatNotification(context, title, body, conversationId, receiverName, null);
    }

    public static void showChatNotification(Context context,
                                            String title,
                                            String body,
                                            int conversationId,
                                            String receiverName,
                                            String profileImageUrl) {
        if (conversationId > 0 && !ChatStateManager.shouldShowChatNotification(conversationId)) return;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                return;
            }
        }

        createNotificationChannel(context);

        Intent intent = new Intent(context, ChatActivity.class);
        intent.putExtra("conversation_id", conversationId);
        intent.putExtra("receiver_name", receiverName);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);

        int notifId = conversationId != 0 ? (("chat_" + conversationId).hashCode() & 0x7fffffff) : 100;

        PendingIntent pendingIntent = PendingIntent.getActivity(
                context,
                notifId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        androidx.core.app.Person.Builder personBuilder = new androidx.core.app.Person.Builder()
                .setName(receiverName != null && !receiverName.isEmpty() ? receiverName : title);

        if (profileImageUrl != null && !profileImageUrl.trim().isEmpty() && !profileImageUrl.equalsIgnoreCase("null")) {
            try {
                android.graphics.Bitmap bitmap = com.bumptech.glide.Glide.with(context)
                        .asBitmap()
                        .load(profileImageUrl)
                        .submit(120, 120)
                        .get();
                if (bitmap != null) {
                    personBuilder.setIcon(androidx.core.graphics.drawable.IconCompat.createWithBitmap(bitmap));
                }
            } catch (Exception e) {
                android.util.Log.e("NotificationHelper", "Error loading notification avatar", e);
            }
        }
        androidx.core.app.Person sender = personBuilder.build();

        NotificationCompat.MessagingStyle messagingStyle = new NotificationCompat.MessagingStyle(sender)
                .addMessage(body, System.currentTimeMillis(), sender);

        String KEY_TEXT_REPLY = "key_text_reply";
        androidx.core.app.RemoteInput remoteInput = new androidx.core.app.RemoteInput.Builder(KEY_TEXT_REPLY)
                .setLabel(context.getString(R.string.btn_reply))
                .build();

        // 1. Réponse rapide
        Intent replyIntent = new Intent(context, NotificationReplyReceiver.class);
        replyIntent.putExtra("conversation_id", conversationId);
        replyIntent.putExtra("notification_id", notifId);

        PendingIntent replyPendingIntent = PendingIntent.getBroadcast(
                context,
                conversationId != 0 ? Math.abs(("reply_" + conversationId).hashCode()) : notifId,
                replyIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE
        );

        NotificationCompat.Action replyAction = new NotificationCompat.Action.Builder(
                android.R.drawable.ic_menu_send,
                context.getString(R.string.btn_reply),
                replyPendingIntent
        )
                .addRemoteInput(remoteInput)
                .build();

        // 2. J'aime 👍
        Intent likeIntent = new Intent(context, NotificationReplyReceiver.class);
        likeIntent.setAction(NotificationReplyReceiver.ACTION_LIKE);
        likeIntent.putExtra("conversation_id", conversationId);
        likeIntent.putExtra("notification_id", notifId);

        PendingIntent likePendingIntent = PendingIntent.getBroadcast(
                context,
                conversationId != 0 ? Math.abs(("like_" + conversationId).hashCode()) : notifId + 2000,
                likeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE
        );

        NotificationCompat.Action likeAction = new NotificationCompat.Action.Builder(
                android.R.drawable.ic_input_add,
                "👍 J'aime",
                likePendingIntent
        ).build();

        // 3. Marquer comme lu ✅
        Intent readIntent = new Intent(context, MarkReadReceiver.class);
        readIntent.putExtra("conversationId", String.valueOf(conversationId));
        readIntent.putExtra("notification_id", notifId);

        PendingIntent readPendingIntent = PendingIntent.getBroadcast(
                context,
                conversationId != 0 ? conversationId + 1000 : notifId + 1000,
                readIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        NotificationCompat.Action markReadAction = new NotificationCompat.Action.Builder(
                android.R.drawable.ic_menu_agenda,
                context.getString(R.string.notification_action_read),
                readPendingIntent
        ).build();

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.baobab)
                .setStyle(messagingStyle)
                .setContentTitle(title)
                .setContentText(body)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setAutoCancel(true)
                .addAction(replyAction)
                .addAction(likeAction)
                .addAction(markReadAction)
                .setContentIntent(pendingIntent);

        try {
            NotificationManagerCompat manager = NotificationManagerCompat.from(context);
            manager.notify(notifId, builder.build());
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void showGroupChatNotification(Context context,
                                                 String title,
                                                 String body,
                                                 int groupId,
                                                 String groupName,
                                                 String profileImageUrl) {
        if (groupId > 0 && !ChatStateManager.shouldShowGroupNotification(groupId)) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                return;
            }
        }

        createNotificationChannel(context);

        Intent intent = new Intent(context, GroupChatActivity.class);
        intent.putExtra("group_id", groupId);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);

        int notifId = groupId != 0 ? (("group_" + groupId).hashCode() & 0x7fffffff) : 200;

        PendingIntent pendingIntent = PendingIntent.getActivity(
                context,
                notifId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        androidx.core.app.Person.Builder personBuilder = new androidx.core.app.Person.Builder()
                .setName(groupName != null && !groupName.isEmpty() ? groupName : title);

        if (profileImageUrl != null && !profileImageUrl.trim().isEmpty() && !profileImageUrl.equalsIgnoreCase("null")) {
            try {
                android.graphics.Bitmap bitmap = com.bumptech.glide.Glide.with(context)
                        .asBitmap()
                        .load(profileImageUrl)
                        .submit(120, 120)
                        .get();
                if (bitmap != null) {
                    personBuilder.setIcon(androidx.core.graphics.drawable.IconCompat.createWithBitmap(bitmap));
                }
            } catch (Exception e) {
                android.util.Log.e("NotificationHelper", "Error loading group notification avatar", e);
            }
        }

        androidx.core.app.Person sender = personBuilder.build();
        NotificationCompat.MessagingStyle messagingStyle = new NotificationCompat.MessagingStyle(sender)
                .addMessage(body, System.currentTimeMillis(), sender);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.baobab)
                .setStyle(messagingStyle)
                .setContentTitle(groupName != null && !groupName.isEmpty() ? groupName : title)
                .setContentText(body)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent);

        try {
            NotificationManagerCompat manager = NotificationManagerCompat.from(context);
            manager.notify(notifId, builder.build());
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void showFriendRequestNotification(Context context, String title, String body) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                return;
            }
        }

        createNotificationChannel(context);
        int notifId = Math.abs(("friend_request_" + title + "_" + body).hashCode());

        Intent intent = new Intent(context, AmiActivity.class);
        intent.putExtra("open_requests", true);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);

        PendingIntent pendingIntent = PendingIntent.getActivity(
                context,
                notifId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        NotificationCompat.BigTextStyle bigTextStyle = new NotificationCompat.BigTextStyle()
                .bigText(body);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.baobab)
                .setStyle(bigTextStyle)
                .setContentTitle(title)
                .setContentText(body)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_SOCIAL)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent);

        try {
            NotificationManagerCompat manager = NotificationManagerCompat.from(context);
            manager.notify(notifId, builder.build());
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void showGeneralNotification(Context context, String title, String body) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                return;
            }
        }

        createNotificationChannel(context);
        int notifId = Math.abs(("general_" + title + "_" + body).hashCode());

        Intent intent = new Intent(context, NotificationActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);

        PendingIntent pendingIntent = PendingIntent.getActivity(
                context,
                notifId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        NotificationCompat.BigTextStyle bigTextStyle = new NotificationCompat.BigTextStyle()
                .bigText(body);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.baobab)
                .setStyle(bigTextStyle)
                .setContentTitle(title)
                .setContentText(body)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent);

        try {
            NotificationManagerCompat manager = NotificationManagerCompat.from(context);
            manager.notify(notifId, builder.build());
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void showIncomingCallNotification(Context context,
                                                    String callerName,
                                                    String targetUserId,
                                                    String callId) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                return;
            }
        }

        createNotificationChannel(context);
        int notifId = callId != null ? Math.abs(callId.hashCode()) : 777;

        Intent acceptIntent = new Intent(context, CallActivity.class);
        acceptIntent.putExtra("call_id", callId);
        acceptIntent.putExtra("target_id", targetUserId != null ? Integer.parseInt(targetUserId) : 0);
        acceptIntent.putExtra("is_video_call", false);
        acceptIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);

        PendingIntent acceptPendingIntent = PendingIntent.getActivity(
                context,
                notifId + 1,
                acceptIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Intent declineIntent = new Intent(context, DeclineCallReceiver.class);
        declineIntent.putExtra("targetUserId", targetUserId);
        declineIntent.putExtra("notification_id", notifId);

        PendingIntent declinePendingIntent = PendingIntent.getBroadcast(
                context,
                notifId + 2,
                declineIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        NotificationCompat.Action declineAction = new NotificationCompat.Action.Builder(
                android.R.drawable.ic_menu_close_clear_cancel,
                context.getString(R.string.decline),
                declinePendingIntent
        ).build();

        Intent callbackIntent = new Intent(context, CallbackReceiver.class);
        callbackIntent.putExtra("targetUserId", targetUserId);
        callbackIntent.putExtra("notification_id", notifId);

        PendingIntent callbackPendingIntent = PendingIntent.getBroadcast(
                context,
                notifId + 3,
                callbackIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        NotificationCompat.Action callbackAction = new NotificationCompat.Action.Builder(
                android.R.drawable.ic_menu_call,
                context.getString(R.string.adapter_chat_btn_callback),
                callbackPendingIntent
        ).build();

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.baobab)
                .setContentTitle(context.getString(R.string.notification_incoming_call))
                .setContentText("📞 " + (callerName != null ? callerName : context.getString(R.string.call_log_default_name)))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_CALL)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setAutoCancel(true)
                .setContentIntent(acceptPendingIntent)
                .addAction(declineAction)
                .addAction(callbackAction);

        try {
            NotificationManagerCompat manager = NotificationManagerCompat.from(context);
            manager.notify(notifId, builder.build());
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void showNotification(Context context,
                                        String title,
                                        String body,
                                        int conversationId,
                                        String receiverName) {
        showChatNotification(context, title, body, conversationId, receiverName);
    }
}
