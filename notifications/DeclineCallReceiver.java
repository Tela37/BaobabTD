package td.teladoum.baobab.notifications;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import androidx.core.app.NotificationManagerCompat;

import com.google.firebase.database.FirebaseDatabase;

public class DeclineCallReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        String targetUserId = intent.getStringExtra("targetUserId");
        int notificationId = intent.getIntExtra("notification_id", -1);

        if (targetUserId != null) {
            FirebaseDatabase.getInstance()
                    .getReference("call_status")
                    .child(targetUserId)
                    .child("state")
                    .setValue("DECLINED");
        }

        if (notificationId != -1) {
            try {
                NotificationManagerCompat.from(context).cancel(notificationId);
            } catch (Exception ignored) {}
        }
    }
}
