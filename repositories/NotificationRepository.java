package td.teladoum.baobab.repositories;

import android.content.Context;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.HashSet;
import java.util.Set;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import com.google.firebase.database.Transaction;
import android.util.Log;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import com.google.firebase.database.*;

import td.teladoum.baobab.firebase.FirebaseHelper;
import td.teladoum.baobab.models.AppNotification;
import td.teladoum.baobab.models.User;
import td.teladoum.baobab.utils.TimeUtils;


/**
 * Repository Cloud-Native pour la gestion des notifications via Realtime Database.
 */
public class NotificationRepository {

    private static final Map<Integer, List<AppNotification>> notificationsCache = new ConcurrentHashMap<>();
    private static final Map<Integer, CopyOnWriteArrayList<Runnable>> subscribers = new ConcurrentHashMap<>();
    private final Map<Integer, ValueEventListener> notificationListeners = new ConcurrentHashMap<>();
    private final Map<Integer, ValueEventListener> readListeners = new ConcurrentHashMap<>();
    private final Map<Integer, Runnable> registeredCallbacks = new ConcurrentHashMap<>();
    private final Map<Integer, DataSnapshot> notificationsSnapshots = new ConcurrentHashMap<>();
    private final Map<Integer, DataSnapshot> readSnapshots = new ConcurrentHashMap<>();
    private final UserRepository userRepository;
    // Anti-rebond pour les anciens appelants sans identifiant d'evenement.
    // Il ne remplace PAS un identifiant de message/commentaire stable.
    private static final long LEGACY_WINDOW_MS = 10000L;
    private static final Map<String, Long> recentLegacyEvents = new ConcurrentHashMap<>();

    public NotificationRepository(Context context) {
        this.userRepository = new UserRepository(context);
    }

    public boolean addNotification(int recipientId, int senderId, String type, int targetId, String message) {
        return addNotification(recipientId, senderId, type, "POST", targetId, message);
    }

    public void createMentionNotification(int receiverUserId, int senderUserId, String senderName, int targetId, String targetType) {
        String msg = (senderName != null && !senderName.trim().isEmpty() ? senderName : "Un utilisateur") + " vous a mentionné";
        addNotification(receiverUserId, senderUserId, AppNotification.TYPE_MENTION, targetType != null ? targetType : "POST", targetId, msg);
    }

    public boolean addNotification(int recipientId, int senderId, String type,
                                   String targetType, int targetId, String message) {
        if (recipientId <= 0 || senderId <= 0 || recipientId == senderId || type == null) return false;
        // Compatibilite ascendante : suppression des retransmissions rapprochees.
        // Pour les nouveaux fux, utiliser la surcharge avec eventId !
        String fingerprint = recipientId + "|" + senderId + "|" + type + "|"
                + targetType + "|" + targetId + "|" + message;
        long now = System.currentTimeMillis();
        synchronized (recentLegacyEvents) {
            recentLegacyEvents.entrySet().removeIf(e -> now - e.getValue() > LEGACY_WINDOW_MS);
            Long last = recentLegacyEvents.get(fingerprint);
            if (last != null && now - last < LEGACY_WINDOW_MS) return false;
            recentLegacyEvents.put(fingerprint, now);
        }
        // Les anciens appels ne possedent pas d'ID d'evenement : creation distincte.
        // La methode ci-dessous utilise un eventId unique seulement pour cet appel.
        boolean started = addNotification(recipientId, senderId, type, targetType,
                targetId, message, "legacy-" + now + "-" + System.nanoTime());
        if (!started) recentLegacyEvents.remove(fingerprint, now);
        return started;
    }

    /**
     * Surcharge recommandee : eventId = ID PERSISTANT du message, commentaire,
     * like ou demande d'ami ; le meme evennement conserve exactement le meme ID.
     * Retourne true si l'operation asynchrone a ete demandee, pas si elle a reussi.
     */
    public boolean addNotification(int recipientId, int senderId, String type,
                                   String targetType, int targetId, String message,
                                   String eventId) {
        if (recipientId <= 0 || senderId <= 0 || recipientId == senderId
                || type == null || type.trim().isEmpty()
                || eventId == null || eventId.trim().isEmpty()) return false;

        String key = recipientId + "|" + senderId + "|" + type.trim() + "|"
                + String.valueOf(targetType) + "|" + eventId.trim();
        int notifId = stablePositiveId(key);
        String createdAt = TimeUtils.getCurrentLocalDateTime();
        User sender = userRepository.getUserById(senderId);
        String senderName = sender != null && sender.getName() != null
                && !sender.getName().trim().isEmpty() ? sender.getName() : "Utilisateur";
        String senderAvatar = sender == null ? null : sender.getProfileImage();
        AppNotification notif = new AppNotification(notifId, recipientId, senderId,
                senderName, senderAvatar, type, targetType, targetId, message, false, createdAt);
        if (sender != null && sender.getFirebaseUid() != null) {
            notif.setSenderFirebaseUid(sender.getFirebaseUid());
        }
        User recipient = userRepository.getUserById(recipientId);
        if (recipient != null && recipient.getFirebaseUid() != null) {
            notif.setRecipientFirebaseUid(recipient.getFirebaseUid());
        }
        // Ne jamais remplacer une notification existante ni remettre son statut a non-lu.
        String uid = getRecipientFirebaseUid(recipientId);
        DatabaseReference ref = FirebaseHelper.getInstance().getRealtimeDb()
                .getReference("notifications").child(uid).child(String.valueOf(notifId));
        ref.runTransaction(new Transaction.Handler() {
            @NonNull @Override
            public Transaction.Result doTransaction(@NonNull MutableData data) {
                if (data.getValue() != null) return Transaction.abort();
                data.setValue(notif);
                return Transaction.success(data);
            }
            @Override
            public void onComplete(DatabaseError error, boolean committed, DataSnapshot snapshot) {
                if (error != null) {
                    Log.e("NotificationRepository", "Ecriture notification refusee", error.toException());
                } else if (committed) {
                    // Un listener Firebase actualisera aussi le cache si l'ecran est ouvert.
                    List<AppNotification> list = notificationsCache.computeIfAbsent(recipientId,
                            k -> Collections.synchronizedList(new ArrayList<>()));
                    synchronized (list) {
                        boolean exists = false;
                        for (AppNotification n : list) {
                            if (n.getId() == notifId) { exists = true; break; }
                        }
                        if (!exists) list.add(notif);
                    }
                    publish(recipientId);
                }
            }
        });
        return true;
    }

    private static int stablePositiveId(String key) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(key.getBytes(StandardCharsets.UTF_8));
            int value = ((digest[0] & 0x7f) << 24) | ((digest[1] & 0xff) << 16)
                    | ((digest[2] & 0xff) << 8) | (digest[3] & 0xff);
            return value == 0 ? 1 : value;
        } catch (Exception exception) {
            int value = key.hashCode() & 0x7fffffff;
            return value == 0 ? 1 : value;
        }
    }

    public List<AppNotification> getNotificationsForUser(int recipientId) {
        List<AppNotification> list = notificationsCache.get(recipientId);
        if (list == null) return new ArrayList<>();
        List<AppNotification> result = new ArrayList<>();
        synchronized (list) {
            for (AppNotification notif : list) {
                enrichNotificationSender(notif);
                result.add(notif);
            }
        }
        return result;
    }

    private static void publish(int userId) {
        CopyOnWriteArrayList<Runnable> list = subscribers.get(userId);
        if (list != null) for (Runnable callback : list) callback.run();
    }

    /** Notifications independantes de la disponibilite des statuts. */
    private String getRecipientFirebaseUid(int recipientId) {
        try {
            User u = userRepository.getUserById(recipientId);
            if (u != null && u.getFirebaseUid() != null && !u.getFirebaseUid().isEmpty()) {
                return u.getFirebaseUid();
            }
        } catch (Exception ignored) {}
        // Pas de repli vers le compte Firebase connecte : ce pourrait etre un autre utilisateur.
        return String.valueOf(recipientId);
    }

    public synchronized void loadNotificationsFromCloud(int recipientId, Runnable onComplete) {
        if (recipientId <= 0) {
            if (onComplete != null) onComplete.run();
            return;
        }
        stopListening(recipientId);
        if (onComplete != null) {
            registeredCallbacks.put(recipientId, onComplete);
            subscribers.computeIfAbsent(recipientId, k -> new CopyOnWriteArrayList<>())
                    .add(onComplete);
        }
        String recipientFirebaseUid = getRecipientFirebaseUid(recipientId);
        DatabaseReference notifRef = FirebaseHelper.getInstance().getRealtimeDb()
                .getReference("notifications").child(recipientFirebaseUid);
        DatabaseReference statusRef = FirebaseHelper.getInstance().getRealtimeDb()
                .getReference("notification_status").child(recipientFirebaseUid);
        ValueEventListener notificationsListener = new ValueEventListener() {
            @Override public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (notificationListeners.get(recipientId) != this) return;
                notificationsSnapshots.put(recipientId, snapshot);
                rebuild(recipientId);
            }
            @Override public void onCancelled(@NonNull DatabaseError error) {
                android.util.Log.e("NotificationRepository", "Echec lecture notifications", error.toException());
                publish(recipientId);
            }
        };
        ValueEventListener statusListener = new ValueEventListener() {
            @Override public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (readListeners.get(recipientId) != this) return;
                readSnapshots.put(recipientId, snapshot);
                rebuild(recipientId);
            }
            @Override public void onCancelled(@NonNull DatabaseError error) {
                android.util.Log.e("NotificationRepository", "Echec lecture statuts", error.toException());
                publish(recipientId);
            }
        };
        notificationListeners.put(recipientId, notificationsListener);
        readListeners.put(recipientId, statusListener);
        notifRef.addValueEventListener(notificationsListener);
        statusRef.addValueEventListener(statusListener);
    }

    private synchronized void rebuild(int userId) {
        DataSnapshot snapshot = notificationsSnapshots.get(userId);
        if (snapshot == null) return;
        DataSnapshot statusSnapshot = readSnapshots.get(userId);
        Map<Integer, Boolean> oldRead = new java.util.HashMap<>();
        List<AppNotification> old = notificationsCache.get(userId);
        if (old != null) synchronized (old) {
            for (AppNotification item : old) if (item.isRead()) oldRead.put(item.getId(), true);
        }
        List<AppNotification> refreshed = Collections.synchronizedList(new ArrayList<>());
        Set<Integer> seen = new HashSet<>();
        for (DataSnapshot item : snapshot.getChildren()) {
            try {
                AppNotification n = item.getValue(AppNotification.class);
                if (n == null || !seen.add(n.getId())) continue;
                n.setRecipientId(userId);
                boolean statusRead = statusSnapshot != null && Boolean.TRUE.equals(
                        statusSnapshot.child(String.valueOf(n.getId()))
                                .child("read").getValue(Boolean.class));
                if (statusRead || Boolean.TRUE.equals(oldRead.get(n.getId()))) n.setRead(true);
                enrichNotificationSender(n);
                refreshed.add(n);
            } catch (Exception e) {
                android.util.Log.e("NotificationRepository", "Notification illisible " + item.getKey(), e);
            }
        }
        notificationsCache.put(userId, refreshed);
        publish(userId);
    }

    public synchronized void stopListening(int userId) {
        DatabaseReference db = FirebaseHelper.getInstance().getRealtimeDb().getReference();
        ValueEventListener n = notificationListeners.remove(userId);
        ValueEventListener r = readListeners.remove(userId);
        String recipientFirebaseUid = getRecipientFirebaseUid(userId);
        if (n != null) db.child("notifications").child(recipientFirebaseUid).removeEventListener(n);
        if (r != null) db.child("notification_status").child(recipientFirebaseUid).removeEventListener(r);
        notificationsSnapshots.remove(userId);
        readSnapshots.remove(userId);
        Runnable callback = registeredCallbacks.remove(userId);
        if (callback != null) {
            CopyOnWriteArrayList<Runnable> list = subscribers.get(userId);
            if (list != null) {
                list.remove(callback);
                if (list.isEmpty()) subscribers.remove(userId, list);
            }
        }
    }

    public synchronized void stopAllListening() {
        for (Integer userId : new ArrayList<>(notificationListeners.keySet())) {
            stopListening(userId);
        }
    }

    private void enrichNotificationSender(AppNotification notif) {
        if (notif == null) return;
        if (notif.getSenderAvatar() == null || notif.getSenderAvatar().trim().isEmpty() || notif.getSenderName() == null || "Utilisateur".equalsIgnoreCase(notif.getSenderName())) {
            User sender = userRepository.getUserById(notif.getSenderId());
            if (sender != null) {
                if (sender.getName() != null && !sender.getName().trim().isEmpty()) {
                    notif.setSenderName(sender.getName());
                }
                if (sender.getProfileImage() != null && !sender.getProfileImage().trim().isEmpty()) {
                    notif.setSenderAvatar(sender.getProfileImage());
                }
            }
        }
    }

    public void markAllAsRead(int recipientId) {
        List<AppNotification> list = notificationsCache.get(recipientId);
        if (list != null) {
            synchronized (list) {
                String recipientFirebaseUid = getRecipientFirebaseUid(recipientId);
                for (AppNotification notif : list) {
                    if (!notif.isRead()) {
                        notif.setRead(true);
                        FirebaseHelper.getInstance().getRealtimeDb()
                                .getReference("notification_status")
                                .child(recipientFirebaseUid)
                                .child(String.valueOf(notif.getId()))
                                .child("read")
                                .setValue(true);
                    }
                }
            }
        }
    }

    public void markAsRead(int recipientId, int notificationId) {
        List<AppNotification> list = notificationsCache.get(recipientId);
        if (list != null) {
            synchronized (list) {
                String recipientFirebaseUid = getRecipientFirebaseUid(recipientId);
                for (AppNotification notif : list) {
                    if (notif.getId() == notificationId && !notif.isRead()) {
                        notif.setRead(true);
                        FirebaseHelper.getInstance().getRealtimeDb()
                                .getReference("notification_status")
                                .child(recipientFirebaseUid)
                                .child(String.valueOf(notificationId))
                                .child("read")
                                .setValue(true);
                        break;
                    }
                }
            }
        }
    }

    public AppNotification getNotificationById(int notificationId) {
        for (List<AppNotification> list : notificationsCache.values()) {
            if (list != null) {
                synchronized (list) {
                    for (AppNotification notif : list) {
                        if (notif.getId() == notificationId) {
                            return notif;
                        }
                    }
                }
            }
        }
        return null;
    }



    public void markAsRead(int notificationId,
                           td.teladoum.baobab.data.repository.RepositoryCallback<Boolean> callback) {
        AppNotification notification = getNotificationById(notificationId);
        if (notification == null) {
            if (callback != null) callback.onError("Notification introuvable", null);
            return;
        }
        int recipientId = notification.getRecipientId();
        if (recipientId <= 0) {
            if (callback != null) callback.onError("Destinataire invalide", null);
            return;
        }
        String uid = getRecipientFirebaseUid(recipientId);
        FirebaseHelper.getInstance().getRealtimeDb()
                .getReference("notification_status").child(uid)
                .child(String.valueOf(notificationId)).child("read")
                .setValue(true).addOnSuccessListener(unused -> {
                    notification.setRead(true);
                    publish(recipientId);
                    if (callback != null) callback.onSuccess(true);
                }).addOnFailureListener(error -> {
                    if (callback != null) callback.onError("Impossible de marquer comme lu", error);
                });
    }

    public int getUnreadNotificationCount(int recipientId) {
        return getUnreadCount(recipientId);
    }

    public int getUnreadCount(int recipientId) {
        List<AppNotification> list = notificationsCache.get(recipientId);
        if (list == null) return 0;
        int count = 0;
        synchronized (list) {
            for (AppNotification notif : list) {
                if (!notif.isRead()) count++;
            }
        }
        return count;
    }

    public void clearNotificationsForOtherUsers(int activeUserId) {
        notificationsCache.keySet().removeIf(id -> id != activeUserId);
    }

    public void clearNotificationsForUser(int userId) {
        stopListening(userId);
        notificationsCache.remove(userId);
    }

    public static void clearCaches() {
        notificationsCache.clear();
        // Les ecoutes sont gerees par chaque instance via stopAllListening().
    }
}

