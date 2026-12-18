package td.teladoum.baobab.notifications;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import androidx.core.app.NotificationManagerCompat;

import com.google.firebase.database.FirebaseDatabase;

import td.teladoum.baobab.utils.SessionManager;

public class LikeReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        String postId = intent.getStringExtra("postId");
        int notificationId = intent.getIntExtra("notification_id", -1);

        SessionManager sessionManager = new SessionManager(context);
        int currentUserId = sessionManager.getUserId();

        if (postId != null && currentUserId > 0) {
            FirebaseDatabase.getInstance()
                    .getReference()
                    .child("post_reactions")
                    .child(postId)
                    .child(String.valueOf(currentUserId))
                    .setValue("LIKE");
        }

        if (notificationId != -1) {
            try {
                NotificationManagerCompat.from(context).cancel(notificationId);
            } catch (Exception ignored) {}
        }
    }
}
