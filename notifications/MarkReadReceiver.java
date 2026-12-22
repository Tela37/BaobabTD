package td.teladoum.baobab.notifications;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;
import androidx.core.app.NotificationManagerCompat;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import td.teladoum.baobab.utils.SessionManager;

/** Ne marque que les messages entrants d'une conversation dont on est membre. */
public class MarkReadReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        String conversationId = intent.getStringExtra("conversationId");
        int notificationId = intent.getIntExtra("notification_id", -1);
        int self = new SessionManager(context).getUserId();
        if (self <= 0 || conversationId == null || conversationId.trim().isEmpty()) return;
        final PendingResult pending = goAsync();
        DatabaseReference root = FirebaseDatabase.getInstance().getReference();
        root.child("conversations").child(conversationId).get()
                .addOnCompleteListener(membership -> {
                    if (!membership.isSuccessful() || membership.getResult() == null) {
                        pending.finish();
                        return;
                    }
                    DataSnapshot conv = membership.getResult();
                    Long a = conv.child("user1Id").getValue(Long.class);
                    Long b = conv.child("user2Id").getValue(Long.class);
                    if ((a == null || a != self) && (b == null || b != self)) {
                        pending.finish();
                        return;
                    }
                    root.child("messages").child(conversationId).get()
                            .addOnCompleteListener(messages -> {
                                if (messages.isSuccessful() && messages.getResult() != null) {
                                    java.util.Map<String, Object> updates = new java.util.HashMap<>();
                                    for (DataSnapshot child : messages.getResult().getChildren()) {
                                        Long sender = child.child("senderId").getValue(Long.class);
                                        Boolean read = child.child("read").getValue(Boolean.class);
                                        if (sender != null && sender != self && !Boolean.TRUE.equals(read)) {
                                            updates.put(child.getKey() + "/read", true);
                                        }
                                    }
                                    if (!updates.isEmpty()) {
                                        root.child("messages").child(conversationId).updateChildren(updates)
                                                .addOnCompleteListener(done -> {
                                                    if (done.isSuccessful() && notificationId >= 0)
                                                        NotificationManagerCompat.from(context).cancel(notificationId);
                                                    pending.finish();
                                                });
                                        return;
                                    }
                                    if (notificationId >= 0)
                                        NotificationManagerCompat.from(context).cancel(notificationId);
                                }
                                pending.finish();
                            });
                });
    }
}
