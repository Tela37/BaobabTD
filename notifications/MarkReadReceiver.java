package td.teladoum.baobab.notifications;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import androidx.core.app.NotificationManagerCompat;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.FirebaseDatabase;

public class MarkReadReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        String conversationId = intent.getStringExtra("conversationId");
        int notificationId = intent.getIntExtra("notification_id", -1);

        if (conversationId != null) {
            FirebaseDatabase.getInstance()
                    .getReference("messages")
                    .child(conversationId)
                    .get()
                    .addOnSuccessListener(snapshot -> {
                        for (DataSnapshot child : snapshot.getChildren()) {
                            child.getRef()
                                    .child("read")
                                    .setValue(true);
                        }
                    });
        }

        if (notificationId != -1) {
            try {
                NotificationManagerCompat.from(context).cancel(notificationId);
            } catch (Exception ignored) {}
        }
    }
}
