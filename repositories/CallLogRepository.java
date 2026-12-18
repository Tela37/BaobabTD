package td.teladoum.baobab.repositories;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import td.teladoum.baobab.firebase.FirebaseHelper;
import td.teladoum.baobab.models.CallLogItem;
import td.teladoum.baobab.models.User;
import td.teladoum.baobab.utils.TimeUtils;

/**
 * Repository 100% Cloud-Native (mémoire / Firebase), sans stockage local SQLite/Room.
 */
public class CallLogRepository {
    private static final Map<Integer, List<CallLogItem>> callLogsCache = new ConcurrentHashMap<>();

    public CallLogRepository(Context context) {
    }

    public void logCall(int currentUserId, int targetUserId, String targetName, String targetAvatar, boolean isVideoCall) {
        String now = TimeUtils.getCurrentLocalDateTime();
        CallLogItem item = new CallLogItem(currentUserId, targetUserId, targetName, targetAvatar, isVideoCall, now);
        try {
            UserRepository uRepo = new UserRepository();
            User u1 = uRepo.getUserById(currentUserId);
            if (u1 != null) item.currentUserFirebaseUid = u1.getFirebaseUid();
            User u2 = uRepo.getUserById(targetUserId);
            if (u2 != null) item.targetUserFirebaseUid = u2.getFirebaseUid();
        } catch (Exception ignored) {}
        if (item.currentUserFirebaseUid == null || item.currentUserFirebaseUid.isEmpty()) {
            try {
                if (FirebaseHelper.getInstance().getAuth().getCurrentUser() != null) {
                    item.currentUserFirebaseUid = FirebaseHelper.getInstance().getAuth().getCurrentUser().getUid();
                }
            } catch (Exception ignored) {}
        }

        List<CallLogItem> list = callLogsCache.computeIfAbsent(currentUserId, k -> new ArrayList<>());
        list.add(0, item);
        try {
            FirebaseHelper.getInstance().getRealtimeDb()
                    .getReference("call_logs")
                    .child(String.valueOf(currentUserId))
                    .child(String.valueOf(item.id))
                    .setValue(item);
        } catch (Exception ignored) {}
    }

    public List<CallLogItem> getCallLogs(int currentUserId) {
        return callLogsCache.getOrDefault(currentUserId, new ArrayList<>());
    }

    public void loadCallLogsFromCloud(int currentUserId, Runnable onComplete) {
        if (currentUserId <= 0) {
            if (onComplete != null) onComplete.run();
            return;
        }
        try {
            FirebaseHelper.getInstance().getRealtimeDb()
                    .getReference("call_logs")
                    .child(String.valueOf(currentUserId))
                    .addListenerForSingleValueEvent(new com.google.firebase.database.ValueEventListener() {
                        @Override
                        public void onDataChange(@androidx.annotation.NonNull com.google.firebase.database.DataSnapshot snapshot) {
                            List<CallLogItem> fetched = new ArrayList<>();
                            for (com.google.firebase.database.DataSnapshot snap : snapshot.getChildren()) {
                                CallLogItem item = snap.getValue(CallLogItem.class);
                                if (item != null) {
                                    fetched.add(item);
                                }
                            }
                            fetched.sort((l1, l2) -> Integer.compare(l2.id, l1.id));
                            callLogsCache.put(currentUserId, fetched);
                            if (onComplete != null) onComplete.run();
                        }

                        @Override
                        public void onCancelled(@androidx.annotation.NonNull com.google.firebase.database.DatabaseError error) {
                            if (onComplete != null) onComplete.run();
                        }
                    });
        } catch (Exception e) {
            if (onComplete != null) onComplete.run();
        }
    }

    public void deleteCallLog(int id) {
        for (Map.Entry<Integer, List<CallLogItem>> entry : callLogsCache.entrySet()) {
            int userId = entry.getKey();
            List<CallLogItem> list = entry.getValue();
            boolean removed = list.removeIf(log -> log.id == id);
            if (removed) {
                try {
                    FirebaseHelper.getInstance().getRealtimeDb()
                    .getReference("call_logs")
                    .child(String.valueOf(userId))
                    .child(String.valueOf(id))
                    .removeValue();
                } catch (Exception ignored) {}
            }
        }
    }

    public void deleteAllCallLogs(int currentUserId) {
        List<CallLogItem> list = callLogsCache.get(currentUserId);
        if (list != null) list.clear();
        try {
            FirebaseHelper.getInstance().getRealtimeDb()
                    .getReference("call_logs")
                    .child(String.valueOf(currentUserId))
                    .removeValue();
        } catch (Exception ignored) {}
    }
}
