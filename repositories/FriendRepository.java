package td.teladoum.baobab.repositories;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import td.teladoum.baobab.firebase.FirebaseHelper;
import td.teladoum.baobab.models.User;
import td.teladoum.baobab.utils.TimeUtils;


/**
 * Repository Cloud-Native pour la gestion des amis et demandes d'amis exclusivement via Realtime Database,
 * avec persistance locale complète et synchronisation des profils.
 */
public class FriendRepository {

    private static com.google.firebase.database.ValueEventListener liveFriendRequestsListener;
    private static com.google.firebase.database.ValueEventListener liveFriendsListener;
    private static com.google.firebase.database.ValueEventListener liveCloseFriendsListener;

    public static class FriendRequestItem {
        public int requestId;
        public int senderId;
        public int receiverId;
        public String senderName;
        public String senderProfileImage;
        public String createdAt;
        public String senderFirebaseUid;
        public String receiverFirebaseUid;
    }

    public static class UserSearchItem {
        public int userId;
        public String name;
        public String profileImage;
        public boolean isFriend;
        public boolean requestSent;
    }

    private static final List<FriendRequestItem> pendingRequestsCache = Collections.synchronizedList(new ArrayList<>());
    private static final Map<String, Boolean> friendsMap = new ConcurrentHashMap<>();
    private static final Map<String, Boolean> closeFriendsMap = new ConcurrentHashMap<>();
    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private static volatile Context contextStatic;
    private static volatile boolean cacheInitialized = false;
    private static final java.util.List<Runnable> friendshipObservers =
            new java.util.concurrent.CopyOnWriteArrayList<>();
    public static void addFriendshipObserver(Runnable observer) {
        if (observer != null && !friendshipObservers.contains(observer)) friendshipObservers.add(observer);
    }
    public static void removeFriendshipObserver(Runnable observer) {
        friendshipObservers.remove(observer);
    }


    private static final String PREF_FRIENDS = "baobab_friends_pref";
    private static final String KEY_PENDING_REQUESTS_JSON = "pending_requests_json";
    private static final String KEY_FRIENDS_MAP_JSON = "friends_map_json";
    private static final String KEY_CLOSE_FRIENDS_JSON = "close_friends_json";

    public FriendRepository(Context context) {
        this.notificationRepository = new NotificationRepository(context);
        this.userRepository = new UserRepository(context);
        if (context != null) {
            contextStatic = context.getApplicationContext();
            synchronized (FriendRepository.class) {
                if (!cacheInitialized) {
                    loadCachedFriendData(contextStatic);
                    cacheInitialized = true;
                }
            }
        }
        syncCloseFriendsFromCloud(null);
    }

    public static synchronized void saveCachedFriendData(Context context) {
        if (context == null) return;
        try {
            SharedPreferences prefs = context.getSharedPreferences(PREF_FRIENDS, Context.MODE_PRIVATE);
            JSONArray reqArray = new JSONArray();
            synchronized (pendingRequestsCache) {
                for (FriendRequestItem req : pendingRequestsCache) {
                    JSONObject obj = new JSONObject();
                    obj.put("requestId", req.requestId);
                    obj.put("senderId", req.senderId);
                    obj.put("receiverId", req.receiverId);
                    obj.put("senderName", req.senderName);
                    obj.put("senderProfileImage", req.senderProfileImage);
                    obj.put("createdAt", req.createdAt);
                    obj.put("senderFirebaseUid", req.senderFirebaseUid);
                    obj.put("receiverFirebaseUid", req.receiverFirebaseUid);
                    reqArray.put(obj);
                }
            }

            JSONObject friendsObj = new JSONObject();
            for (Map.Entry<String, Boolean> entry : friendsMap.entrySet()) {
                friendsObj.put(entry.getKey(), entry.getValue());
            }

            JSONObject closeFriendsObj = new JSONObject();
            for (Map.Entry<String, Boolean> entry : closeFriendsMap.entrySet()) {
                closeFriendsObj.put(entry.getKey(), entry.getValue());
            }

            prefs.edit()
                    .putString(KEY_PENDING_REQUESTS_JSON, reqArray.toString())
                    .putString(KEY_FRIENDS_MAP_JSON, friendsObj.toString())
                    .putString(KEY_CLOSE_FRIENDS_JSON, closeFriendsObj.toString())
                    .apply();
        } catch (Exception ignored) {}
    }

    public static synchronized void loadCachedFriendData(Context context) {
        if (context == null) return;
        try {
            SharedPreferences prefs = context.getSharedPreferences(PREF_FRIENDS, Context.MODE_PRIVATE);
            String reqJson = prefs.getString(KEY_PENDING_REQUESTS_JSON, "[]");
            JSONArray reqArray = new JSONArray(reqJson);
            synchronized (pendingRequestsCache) {
                pendingRequestsCache.clear();
                for (int i = 0; i < reqArray.length(); i++) {
                    JSONObject obj = reqArray.getJSONObject(i);
                    FriendRequestItem item = new FriendRequestItem();
                    item.requestId = obj.optInt("requestId");
                    item.senderId = obj.optInt("senderId");
                    item.receiverId = obj.optInt("receiverId");
                    item.senderName = obj.optString("senderName", null);
                    item.senderProfileImage = obj.optString("senderProfileImage", null);
                    item.createdAt = obj.optString("createdAt", null);
                    item.senderFirebaseUid = obj.optString("senderFirebaseUid", null);
                    item.receiverFirebaseUid = obj.optString("receiverFirebaseUid", null);
                    pendingRequestsCache.add(item);
                }
            }

            String friendsJson = prefs.getString(KEY_FRIENDS_MAP_JSON, "{}");
            JSONObject friendsObj = new JSONObject(friendsJson);
            friendsMap.clear();
            java.util.Iterator<String> keys = friendsObj.keys();
            while (keys.hasNext()) {
                String key = keys.next();
                friendsMap.put(key, friendsObj.optBoolean(key, true));
            }

            String closeFriendsJson = prefs.getString(KEY_CLOSE_FRIENDS_JSON, "{}");
            JSONObject closeObj = new JSONObject(closeFriendsJson);
            closeFriendsMap.clear();
            java.util.Iterator<String> closeKeys = closeObj.keys();
            while (closeKeys.hasNext()) {
                String key = closeKeys.next();
                closeFriendsMap.put(key, closeObj.optBoolean(key, true));
            }
        } catch (Exception ignored) {}
    }

    /** Synchronise les relations amicales avant de signaler la fin du chargement. */
    public static void syncFriendDataFromCloud(Runnable onComplete) {
        syncCloseFriendsFromCloud(null);
        final com.google.firebase.database.DatabaseReference friendsRef =
                FirebaseHelper.getInstance().getRealtimeDb().getReference("friends");
        if (liveFriendsListener == null) {
            liveFriendsListener = new com.google.firebase.database.ValueEventListener() {
                @Override
                public void onDataChange(@NonNull com.google.firebase.database.DataSnapshot snapshot) {
                    updateFriendsFromSnapshot(snapshot);
                }
                @Override
                public void onCancelled(@NonNull com.google.firebase.database.DatabaseError error) {
                    android.util.Log.e("FRIENDS", "Synchronisation impossible", error.toException());
                }
            };
            friendsRef.addValueEventListener(liveFriendsListener);
        }
        // Une lecture ponctuelle garantit que onComplete n'est pas declenche trop tot,
        // meme si un listener global etait deja installe.
        friendsRef.get().addOnSuccessListener(snapshot -> {
            updateFriendsFromSnapshot(snapshot);
            if (onComplete != null) onComplete.run();
        }).addOnFailureListener(error -> {
            // Echec ferme: aucun droit d'acces ne repose sur un cache potentiellement obsolete.
            // Conserver le cache affichable, mais ne pas utiliser cet etat pour accorder des droits.
            android.util.Log.e("FRIENDS", "Lecture des amis impossible", error);
            if (onComplete != null) onComplete.run();
        });
        if (liveFriendRequestsListener == null) {
            liveFriendRequestsListener = new com.google.firebase.database.ValueEventListener() {
                @Override
                public void onDataChange(@NonNull com.google.firebase.database.DataSnapshot snapshot) {
                    synchronized (pendingRequestsCache) {
                        pendingRequestsCache.clear();
                        for (com.google.firebase.database.DataSnapshot snap : snapshot.getChildren()) {
                            FriendRequestItem item = snap.getValue(FriendRequestItem.class);
                            if (item != null) {
                                pendingRequestsCache.add(item);
                            }
                        }
                    }
                    if (contextStatic != null) {
                        saveCachedFriendData(contextStatic);
                    }
                }

                @Override
                public void onCancelled(@NonNull com.google.firebase.database.DatabaseError error) {
                }
            };
            FirebaseHelper.getInstance().getRealtimeDb().getReference("friend_requests")
                    .addValueEventListener(liveFriendRequestsListener);
        } else {
        }
    }

    private static synchronized void updateFriendsFromSnapshot(@NonNull com.google.firebase.database.DataSnapshot snapshot) {
        Map<String, Boolean> updated = new ConcurrentHashMap<>();
        for (com.google.firebase.database.DataSnapshot snap : snapshot.getChildren()) {
            String key = snap.getKey();
            if (key != null && Boolean.TRUE.equals(snap.getValue(Boolean.class))) {
                updated.put(key, true);
            }
        }
        friendsMap.clear();
        friendsMap.putAll(updated);
        if (contextStatic != null) saveCachedFriendData(contextStatic);
        notifyFriendshipChanged();
    }

    public List<FriendRequestItem> getPendingRequests(int receiverId) {
        List<FriendRequestItem> result = new ArrayList<>();
        synchronized (pendingRequestsCache) {
            for (FriendRequestItem item : pendingRequestsCache) {
                if (item.receiverId == receiverId) {
                    result.add(item);
                }
            }
        }
        return result;
    }

    public List<FriendRequestItem> getSentRequests(int senderId) {
        List<FriendRequestItem> result = new ArrayList<>();
        synchronized (pendingRequestsCache) {
            for (FriendRequestItem item : pendingRequestsCache) {
                if (item.senderId == senderId) {
                    result.add(item);
                }
            }
        }
        return result;
    }

    public boolean isFriend(int userId1, int userId2) {
        if (userId1 <= 0 || userId2 <= 0 || userId1 == userId2) return false;
        String key = friendshipKey(userId1, userId2);
        return Boolean.TRUE.equals(friendsMap.get(key));
    }

    private static String friendshipKey(int first, int second) {
        return Math.min(first, second) + "_" + Math.max(first, second);
    }

    private static boolean validPair(int first, int second) {
        return first > 0 && second > 0 && first != second;
    }

    private static void notifyFriendshipChanged() {
        for (Runnable observer : friendshipObservers) {
            try { observer.run(); }
            catch (Exception e) { android.util.Log.e("FriendRepository", "Observer", e); }
        }
    }

    public static void syncCloseFriendsFromCloud(Runnable onComplete) {
        if (liveCloseFriendsListener == null) {
            liveCloseFriendsListener = new com.google.firebase.database.ValueEventListener() {
                @Override
                public void onDataChange(@NonNull com.google.firebase.database.DataSnapshot snapshot) {
                    closeFriendsMap.clear();
                    for (com.google.firebase.database.DataSnapshot ownerSnap : snapshot.getChildren()) {
                        String ownerIdStr = ownerSnap.getKey();
                        if (ownerIdStr != null) {
                            for (com.google.firebase.database.DataSnapshot friendSnap : ownerSnap.getChildren()) {
                                String friendIdStr = friendSnap.getKey();
                                if (friendIdStr != null && Boolean.TRUE.equals(friendSnap.getValue(Boolean.class))) {
                                    closeFriendsMap.put(ownerIdStr + "_" + friendIdStr, true);
                                }
                            }
                        }
                    }
                    if (contextStatic != null) {
                        saveCachedFriendData(contextStatic);
                    }
                    if (onComplete != null) {
                        onComplete.run();
                    }
                }

                @Override
                public void onCancelled(@NonNull com.google.firebase.database.DatabaseError error) {
                    if (onComplete != null) {
                        onComplete.run();
                    }
                }
            };
            FirebaseHelper.getInstance().getRealtimeDb().getReference("close_friends")
                    .addValueEventListener(liveCloseFriendsListener);
        } else {
            if (onComplete != null) {
                onComplete.run();
            }
        }
    }

    public boolean isCloseFriend(int ownerId, int friendId) {
        if (ownerId <= 0 || friendId <= 0) return false;
        if (ownerId == friendId) return true;
        String key = ownerId + "_" + friendId;
        return Boolean.TRUE.equals(closeFriendsMap.get(key));
    }

    public List<Integer> getFriendIds(int userId) {
        List<Integer> result = new ArrayList<>();
        if (userId <= 0) return result;
        Set<Integer> distinct = new HashSet<>();
        for (Map.Entry<String, Boolean> entry : friendsMap.entrySet()) {
            if (!Boolean.TRUE.equals(entry.getValue())) continue;
            String[] parts = entry.getKey().split("_");
            if (parts.length != 2) continue;
            try {
                int a = Integer.parseInt(parts[0]);
                int b = Integer.parseInt(parts[1]);
                if (a == userId && b > 0 && b != userId) distinct.add(b);
                else if (b == userId && a > 0 && a != userId) distinct.add(a);
            } catch (NumberFormatException ignored) { }
        }
        result.addAll(distinct);
        Collections.sort(result);
        return result;
    }

    public FriendRequestItem getIncomingRequestFromUser(int receiverId, int senderId) {
        synchronized (pendingRequestsCache) {
            for (FriendRequestItem item : pendingRequestsCache) {
                if (item.receiverId == receiverId && item.senderId == senderId) {
                    return item;
                }
            }
        }
        return null;
    }

    public boolean sendFriendRequest(int senderId, int receiverId) {
        if (!validPair(senderId, receiverId) || isFriend(senderId, receiverId)) return false;
        synchronized (pendingRequestsCache) {
            for (FriendRequestItem request : pendingRequestsCache) {
                if ((request.senderId == senderId && request.receiverId == receiverId)
                        || (request.senderId == receiverId && request.receiverId == senderId)) return false;
            }
            FriendRequestItem item = new FriendRequestItem();
            item.requestId = 1 + new java.security.SecureRandom().nextInt(Integer.MAX_VALUE - 1);
            item.senderId = senderId;
            item.receiverId = receiverId;
            item.senderName = userRepository.getUserName(senderId);
            item.senderProfileImage = userRepository.getUserProfileImage(senderId);
            item.createdAt = TimeUtils.getCurrentLocalDateTime();
            User sender = userRepository.getUserById(senderId);
            User receiver = userRepository.getUserById(receiverId);
            if (sender != null) item.senderFirebaseUid = sender.getFirebaseUid();
            if (receiver != null) item.receiverFirebaseUid = receiver.getFirebaseUid();
            try {
                FirebaseHelper.getInstance().syncFriendRequestToRealtimeDb(senderId, receiverId, item);
                pendingRequestsCache.add(item);
                saveCachedFriendData(contextStatic);
                notificationRepository.addNotification(receiverId, senderId,
                        "FRIEND_REQUEST", "USER", receiverId,
                        item.senderName + " vous a envoyé une demande d'ami.");
                return true; // Operation lancee, non confirmee par Firebase.
            } catch (Exception e) {
                android.util.Log.e("FriendRepository", "Demande d'ami", e);
                return false;
            }
        }
    }

    public boolean acceptFriendRequest(int requestId, int senderId, int receiverId) {
        if (requestId <= 0 || !validPair(senderId, receiverId)) return false;
        FriendRequestItem request = getIncomingRequestFromUser(receiverId, senderId);
        if (request == null || request.requestId != requestId) return false;
        try {
            FirebaseHelper.getInstance().syncFriendToRealtimeDb(senderId, receiverId, true);
            FirebaseHelper.getInstance().removeFriendRequestFromRealtimeDb(senderId, receiverId);
            synchronized (pendingRequestsCache) {
                pendingRequestsCache.removeIf(req -> req.requestId == requestId);
            }
            friendsMap.put(friendshipKey(senderId, receiverId), true);
            saveCachedFriendData(contextStatic);
            notifyFriendshipChanged();
            notificationRepository.addNotification(senderId, receiverId,
                    "FRIEND_ACCEPT", "USER", senderId,
                    userRepository.getUserName(receiverId) + " a accepté votre demande d'ami.");
            return true; // Ecritures distantes asynchrones, a confirmer cote serveur.
        } catch (Exception e) {
            android.util.Log.e("FriendRepository", "Acceptation d'ami", e);
            return false;
        }
    }

    public boolean declineFriendRequest(int requestId) {
        if (requestId <= 0) return false;
        FriendRequestItem target = null;
        synchronized (pendingRequestsCache) {
            for (FriendRequestItem req : pendingRequestsCache) {
                if (req.requestId == requestId) { target = req; break; }
            }
        }
        if (target == null) return false;
        try {
            FirebaseHelper.getInstance().removeFriendRequestFromRealtimeDb(target.senderId, target.receiverId);
            synchronized (pendingRequestsCache) { pendingRequestsCache.remove(target); }
            saveCachedFriendData(contextStatic);
            return true;
        } catch (Exception e) {
            android.util.Log.e("FriendRepository", "Refus de demande", e);
            return false;
        }
    }

    public boolean removeFriend(int userId1, int userId2) {
        if (!validPair(userId1, userId2) || !isFriend(userId1, userId2)) return false;
        try {
            FirebaseHelper.getInstance().syncFriendToRealtimeDb(userId1, userId2, false);
            friendsMap.remove(friendshipKey(userId1, userId2));
            closeFriendsMap.remove(userId1 + "_" + userId2);
            closeFriendsMap.remove(userId2 + "_" + userId1);
            saveCachedFriendData(contextStatic);
            notifyFriendshipChanged();
            return true;
        } catch (Exception e) {
            android.util.Log.e("FriendRepository", "Suppression ami", e);
            return false;
        }
    }

    public List<User> getFriendsList(int userId, String query) {
        List<User> result = new ArrayList<>();
        if (userId <= 0) return result;
        String needle = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        for (Integer id : getFriendIds(userId)) {
            User u = userRepository.getUserById(id);
            if (u == null) continue; // Le profil peut ne pas etre encore synchronise.
            String name = u.getName() == null ? "" : u.getName();
            if (needle.isEmpty() || name.toLowerCase(Locale.ROOT).contains(needle)) result.add(u);
        }
        return result;
    }

    public List<UserSearchItem> searchUsersToBefriend(int currentUserId, String query) {
        List<UserSearchItem> results = new ArrayList<>();
        if (currentUserId <= 0) return results;
        boolean isQueryEmpty = (query == null || query.trim().isEmpty());
        for (User u : userRepository.getAllUsersExcept(currentUserId)) {
            if (u != null && (isQueryEmpty || (u.getName() != null && u.getName().toLowerCase(Locale.ROOT).contains(query.trim().toLowerCase(Locale.ROOT))))) {
                int u1 = Math.min(currentUserId, u.getId());
                int u2 = Math.max(currentUserId, u.getId());
                boolean isFriend = Boolean.TRUE.equals(friendsMap.get(u1 + "_" + u2));

                // Exclure les utilisateurs déjà amis
                if (isFriend) {
                    continue;
                }

                // Exclure les utilisateurs bloqués (par l'utilisateur ou ayant bloqué l'utilisateur)
                if (userRepository.isUserBlocked(currentUserId, u.getId()) || userRepository.isUserBlocked(u.getId(), currentUserId)) {
                    continue;
                }

                // Exclure les utilisateurs ayant une demande d'ami en attente (envoyée ou reçue)
                boolean requestPending = false;
                synchronized (pendingRequestsCache) {
                    for (FriendRequestItem req : pendingRequestsCache) {
                        if ((req.senderId == currentUserId && req.receiverId == u.getId()) ||
                                (req.senderId == u.getId() && req.receiverId == currentUserId)) {
                            requestPending = true;
                            break;
                        }
                    }
                }

                if (requestPending) {
                    continue;
                }

                UserSearchItem item = new UserSearchItem();
                item.userId = u.getId();
                item.name = u.getName();
                item.profileImage = u.getProfileImage();
                item.isFriend = false;
                item.requestSent = false;

                results.add(item);
            }
        }

        // Mélanger aléatoirement la liste lorsque la recherche est vide
        if (isQueryEmpty) {
            Collections.shuffle(results, new java.util.Random(System.currentTimeMillis() + System.nanoTime()));
        }

        return results;
    }

    public List<UserSearchItem> getRandomSuggestions(int currentUserId, int limit) {
        if (limit <= 0) return new ArrayList<>();
        List<UserSearchItem> all = searchUsersToBefriend(currentUserId, null);
        List<UserSearchItem> notFriends = new ArrayList<>();
        for (UserSearchItem item : all) {
            if (!item.isFriend && !item.requestSent) {
                notFriends.add(item);
            }
        }
        Collections.shuffle(notFriends, new java.util.Random(System.currentTimeMillis() + System.nanoTime()));
        List<UserSearchItem> result = new ArrayList<>();
        for (int i = 0; i < Math.min(limit, notFriends.size()); i++) {
            result.add(notFriends.get(i));
        }
        return result;
    }

    public boolean cancelFriendRequest(int senderId, int receiverId) {
        if (!validPair(senderId, receiverId)) return false;
        boolean removed = false;
        synchronized (pendingRequestsCache) {
            removed = pendingRequestsCache.removeIf(req -> req.senderId == senderId && req.receiverId == receiverId);
        }
        if (removed) {
            saveCachedFriendData(contextStatic);
            FirebaseHelper.getInstance().removeFriendRequestFromRealtimeDb(senderId, receiverId);
            return true;
        }
        return false;
    }

    public boolean addCloseFriend(
            int ownerId,
            int friendId
    ) {
        if (!validPair(ownerId, friendId) || !isFriend(ownerId, friendId)) {
            return false;
        }

        String key =
                ownerId
                        + "_"
                        + friendId;

        closeFriendsMap.put(
                key,
                true
        );

        saveCachedFriendData(
                contextStatic
        );

        FirebaseHelper.getInstance()
                .getRealtimeDb()
                .getReference(
                        "close_friends"
                )
                .child(
                        String.valueOf(ownerId)
                )
                .child(
                        String.valueOf(friendId)
                )
                .setValue(true);

        return true;
    }

    public boolean removeCloseFriend(
            int ownerId,
            int friendId
    ) {
        if (!validPair(ownerId, friendId)) return false;
        String key =
                ownerId
                        + "_"
                        + friendId;

        closeFriendsMap.remove(key);

        saveCachedFriendData(
                contextStatic
        );

        FirebaseHelper.getInstance()
                .getRealtimeDb()
                .getReference(
                        "close_friends"
                )
                .child(
                        String.valueOf(ownerId)
                )
                .child(
                        String.valueOf(friendId)
                )
                .removeValue();

        return true;
    }

    public List<Integer> getCloseFriendIds(
            int ownerId
    ) {
        List<Integer> result =
                new ArrayList<>();
        if (ownerId <= 0) return result;

        String prefix =
                ownerId + "_";

        for (String key :
                closeFriendsMap.keySet()) {

            if (key.startsWith(prefix)) {

                try {

                    String[] split =
                            key.split("_");

                    result.add(
                            Integer.parseInt(
                                    split[1]
                            )
                    );

                } catch (Exception ignored) {
                }
            }
        }

        return result;
    }

    public static void clearCaches() {
        com.google.firebase.database.DatabaseReference root =
                FirebaseHelper.getInstance().getRealtimeDb().getReference();
        if (liveFriendsListener != null) root.child("friends").removeEventListener(liveFriendsListener);
        if (liveFriendRequestsListener != null) root.child("friend_requests").removeEventListener(liveFriendRequestsListener);
        if (liveCloseFriendsListener != null) root.child("close_friends").removeEventListener(liveCloseFriendsListener);
        liveFriendsListener = null;
        liveFriendRequestsListener = null;
        liveCloseFriendsListener = null;
        if (contextStatic != null) contextStatic.getSharedPreferences(PREF_FRIENDS, Context.MODE_PRIVATE).edit().clear().apply();
        synchronized (pendingRequestsCache) { pendingRequestsCache.clear(); }
        friendsMap.clear();
        closeFriendsMap.clear();
        cacheInitialized = false;
        friendshipObservers.clear();
    }
}

