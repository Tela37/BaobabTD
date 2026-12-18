package td.teladoum.baobab.notifications;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import androidx.core.app.NotificationManagerCompat;

import td.teladoum.baobab.activities.CallActivity;

public class CallbackReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        String targetUserId = intent.getStringExtra("targetUserId");
        int notificationId = intent.getIntExtra("notification_id", -1);

        if (targetUserId != null) {
            try {
                int targetId = Integer.parseInt(targetUserId);
                Intent openCall = new Intent(context, CallActivity.class);
                openCall.putExtra("target_id", targetId);
                openCall.putExtra("is_video_call", false);
                openCall.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(openCall);
            } catch (Exception ignored) {}
        }

        if (notificationId != -1) {
            try {
                NotificationManagerCompat.from(context).cancel(notificationId);
            } catch (Exception ignored) {}
        }
    }
}
