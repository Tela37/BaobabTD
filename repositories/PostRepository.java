package td.teladoum.baobab.repositories;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;

import androidx.annotation.NonNull;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import td.teladoum.baobab.R;
import td.teladoum.baobab.firebase.FirebaseHelper;
import td.teladoum.baobab.models.Post;
import td.teladoum.baobab.models.User;
import td.teladoum.baobab.utils.TimeUtils;
import td.teladoum.baobab.utils.ToastUtils;


/**
 * Repository Cloud-Native pour la gestion des publications (posts) exclusivement via Realtime Database,
 * avec persistance locale complète (cache de flux persistant hors-ligne).
 */
public class PostRepository {

    private static final Map<Integer, Post> postsCache = new ConcurrentHashMap<>();
    private static final Map<String, String> userReactionsMap = new ConcurrentHashMap<>();
    // Modifications locales en attente d'acquittement du serveur.
    private static final Map<String, String> pendingReactions = new ConcurrentHashMap<>();
    private static final String PREF_PENDING_REACTIONS = "baobab_pending_reactions";
    private static final java.util.Set<String> inFlightReactions = ConcurrentHashMap.newKeySet();
    private static final List<ReportItem> reportsCache = Collections.synchronizedList(new ArrayList<>());
    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final Context context;
    private static volatile Context contextStatic;

    private static final String PREF_PRIVATE_STATES = "baobab_post_private_states";
    private static final String PREF_PENDING_DELETIONS = "baobab_pending_post_deletions";
    private static final String KEY_PENDING_DELETE_IDS = "ids";
    private static final java.util.Set<Integer> inFlightPosts = ConcurrentHashMap.newKeySet();
    private static final java.util.Set<Integer> pendingDeletionIds = ConcurrentHashMap.newKeySet();
    private static final String PREF_OFFLINE_POSTS = "baobab_offline_posts_pref";
    private static final String KEY_OFFLINE_POSTS_JSON = "offline_posts_json";

    private static final String PREF_CACHED_FEED = "baobab_cached_feed_pref";
    private static final String KEY_CACHED_FEED_JSON = "cached_feed_json";

    public PostRepository(Context context) {
        this.notificationRepository = new NotificationRepository(context);
        this.userRepository = new UserRepository(context);
        this.context = context != null ? context.getApplicationContext() : null;
        if (this.context != null) {
            contextStatic = this.context;
            loadPendingDeletions(this.context);
            loadPendingReactions(this.context);
        }
    }

    public PostRepository(Object unused) {
        this.notificationRepository = new NotificationRepository(null);
        this.userRepository = new UserRepository();
        this.context = null;
    }

    private String getAuthorFirebaseUid(int userId) {
        try {
            User u = userRepository.getUserById(userId);
            if (u != null && u.getFirebaseUid() != null && !u.getFirebaseUid().isEmpty()) {
                return u.getFirebaseUid();
            }
        } catch (Exception ignored) {}
        try {
            if (FirebaseHelper.getInstance().getAuth().getCurrentUser() != null) {
                return FirebaseHelper.getInstance().getAuth().getCurrentUser().getUid();
            }
        } catch (Exception ignored) {}
        return null;
    }

    public boolean createPost(int userId, String content, String imagePath) {
        return createPost(userId, content, imagePath, null);
    }

    public boolean createPost(int userId, String content, String imagePath, String videoPath) {
        return createPost(userId, content, imagePath, videoPath, false);
    }

    public boolean createPost(int userId, String content, String imagePath, String videoPath, boolean isSensitive) {
        return createPost(userId, content, imagePath, videoPath, isSensitive, -1);
    }

    public boolean createPost(int userId, String content, String imagePath, String videoPath, boolean isSensitive, int wallUserId) {
        if (userId <= 0 || context == null || isUserRestricted(userId)) return false;
        int id;
        do {
            id = 1 + new java.security.SecureRandom().nextInt(Integer.MAX_VALUE - 1);
        } while (postsCache.containsKey(id));
        Post post = new Post(id, userId, getUserName(userId), getUserProfileImage(userId),
                content, imagePath, videoPath, 0, false, TimeUtils.getCurrentLocalDateTime());
        post.setSensitive(isSensitive);
        post.setFirebaseUid(getAuthorFirebaseUid(userId));
        if (wallUserId > 0 && wallUserId != userId) {
            post.setWallUserId(wallUserId);
            post.setWallUserName(getUserName(wallUserId));
        }
        postsCache.put(id, post);
        saveOfflinePost(context, post); // Toujours conserver une operation tant que le serveur n'a pas confirme.
        saveCachedFeedPosts(context, new ArrayList<>(postsCache.values()));
        if (isNetworkAvailable(context)) syncPendingPosts(context);
        return true;
    }

    public static boolean isNetworkAvailable(Context context) {
        if (context == null) return true;
        try {
            ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm != null) {
                NetworkInfo activeNetwork = cm.getActiveNetworkInfo();
                return activeNetwork != null && activeNetwork.isConnected();
            }
        } catch (Exception e) {
            // ignore
        }
        return true;
    }

    public static synchronized void saveOfflinePost(Context context, Post post) {
        if (context == null || post == null) return;
        try {
            List<Post> list = getOfflinePendingPosts(context);
            boolean exists = false;
            for (Post p : list) {
                if (p.getId() == post.getId()) {
                    exists = true;
                    break;
                }
            }
            if (!exists) {
                list.add(post);
                saveAllOfflinePosts(context, list);
            }
        } catch (Exception ignored) {}
    }

    public static List<Post> getOfflinePendingPosts(Context context) {
        List<Post> list = new ArrayList<>();
        if (context == null) return list;
        try {
            SharedPreferences prefs = context.getSharedPreferences(PREF_OFFLINE_POSTS, Context.MODE_PRIVATE);
            String jsonStr = prefs.getString(KEY_OFFLINE_POSTS_JSON, "[]");
            JSONArray array = new JSONArray(jsonStr);
            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.getJSONObject(i);
                Post p = jsonToPost(obj);
                if (p != null) {
                    list.add(p);
                }
            }
        } catch (Exception ignored) {}
        return list;
    }

    public static synchronized void saveAllOfflinePosts(Context context, List<Post> posts) {
        if (context == null) return;
        try {
            SharedPreferences prefs = context.getSharedPreferences(PREF_OFFLINE_POSTS, Context.MODE_PRIVATE);
            JSONArray array = new JSONArray();
            if (posts != null) {
                for (Post p : posts) {
                    JSONObject obj = postToJson(p);
                    if (obj != null) {
                        array.put(obj);
                    }
                }
            }
            prefs.edit().putString(KEY_OFFLINE_POSTS_JSON, array.toString()).apply();
        } catch (Exception ignored) {}
    }

    public static void saveCachedFeedPosts(Context context, List<Post> posts) {
        if (context == null || posts == null) return;
        try {
            SharedPreferences prefs = context.getSharedPreferences(PREF_CACHED_FEED, Context.MODE_PRIVATE);
            JSONArray array = new JSONArray();
            for (Post p : posts) {
                JSONObject obj = postToJson(p);
                if (obj != null) {
                    array.put(obj);
                }
            }
            prefs.edit().putString(KEY_CACHED_FEED_JSON, array.toString()).apply();
        } catch (Exception ignored) {}
    }

    public static List<Post> getCachedFeedPosts(Context context) {
        List<Post> list = new ArrayList<>();
        if (context == null) return list;
        try {
            SharedPreferences prefs = context.getSharedPreferences(PREF_CACHED_FEED, Context.MODE_PRIVATE);
            String jsonStr = prefs.getString(KEY_CACHED_FEED_JSON, "[]");
            JSONArray array = new JSONArray(jsonStr);
            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.getJSONObject(i);
                Post p = jsonToPost(obj);
                if (p != null) {
                    list.add(p);
                }
            }
        } catch (Exception ignored) {}
        return list;
    }

    /**
     * Lance les envois. Le retour compte les operations lancees, pas les succes.
     * Les entrees ne sont effacees qu'apres acquittement Firebase.
     */
    public static int syncPendingPosts(Context context) {
        if (context == null || !isNetworkAvailable(context)) return 0;
        syncPendingDeletions(context);
        syncPendingReactions(context);
        List<Post> pending = getOfflinePendingPosts(context);
        int started = 0;
        for (Post post : pending) {
            if (post == null || post.getId() <= 0
                    || pendingDeletionIds.contains(post.getId())
                    || !inFlightPosts.add(post.getId())) continue;
            started++;
            final int id = post.getId();
            try {
                FirebaseHelper.getInstance().getRealtimeDb().getReference("posts")
                        .child(String.valueOf(id)).setValue(post).addOnCompleteListener(task -> {
                            inFlightPosts.remove(id);
                            if (task.isSuccessful()) {
                                removePendingPost(context, id);
                                if (pendingDeletionIds.contains(id)) syncPendingDeletions(context);
                            } else {
                                android.util.Log.e("PostRepository", "Echec de synchronisation du post " + id,
                                        task.getException());
                            }
                        });
            } catch (Exception e) {
                inFlightPosts.remove(id);
                android.util.Log.e("PostRepository", "Echec de lancement post " + id, e);
            }
        }
        return started;
    }

    private static synchronized void removePendingPost(Context context, int id) {
        List<Post> list = getOfflinePendingPosts(context);
        list.removeIf(p -> p.getId() == id);
        saveAllOfflinePosts(context, list);
    }

    private static synchronized void queueDeletion(Context context, int id) {
        if (context == null || id <= 0) return;
        pendingDeletionIds.add(id);
        savePendingDeletions(context);
    }

    private static synchronized void loadPendingDeletions(Context context) {
        if (context == null) return;
        try {
            String encoded = context.getSharedPreferences(PREF_PENDING_DELETIONS, Context.MODE_PRIVATE)
                    .getString(KEY_PENDING_DELETE_IDS, "[]");
            JSONArray array = new JSONArray(encoded);
            for (int i = 0; i < array.length(); i++) {
                int id = array.optInt(i);
                if (id > 0) pendingDeletionIds.add(id);
            }
        } catch (Exception e) {
            android.util.Log.e("PostRepository", "Chargement des suppressions", e);
        }
    }

    private static synchronized void savePendingDeletions(Context context) {
        if (context == null) return;
        JSONArray arr = new JSONArray();
        for (Integer id : pendingDeletionIds) arr.put(id);
        context.getSharedPreferences(PREF_PENDING_DELETIONS, Context.MODE_PRIVATE)
                .edit().putString(KEY_PENDING_DELETE_IDS, arr.toString()).apply();
    }

    public static void syncPendingDeletions(Context context) {
        if (context == null || !isNetworkAvailable(context)) return;
        loadPendingDeletions(context);
        for (Integer id : new ArrayList<>(pendingDeletionIds)) {
            if (inFlightPosts.contains(id)) continue;
            try {
                FirebaseHelper.getInstance().getRealtimeDb().getReference("posts")
                        .child(String.valueOf(id)).removeValue().addOnCompleteListener(task -> {
                            if (task.isSuccessful()) {
                                pendingDeletionIds.remove(id);
                                savePendingDeletions(context);
                            } else android.util.Log.e("PostRepository", "Suppression distante echouee : " + id,
                                    task.getException());
                        });
            } catch (Exception e) {
                android.util.Log.e("PostRepository", "Suppression distante " + id, e);
            }
        }
    }

    private static String oldestLoadedPostKey = null;
    private static boolean hasMorePostsToLoad = true;

    public static boolean hasMorePosts() {
        return hasMorePostsToLoad;
    }

    public static void resetPagination() {
        oldestLoadedPostKey = null;
        hasMorePostsToLoad = true;
    }

    public static void loadFirstPage(Context context, int limit, Runnable onComplete) {
        resetPagination();
        loadPostsPage(context, limit, onComplete);
    }

    public static void loadNextPage(Context context, int limit, Runnable onComplete) {
        if (!hasMorePostsToLoad) {
            if (onComplete != null) onComplete.run();
            return;
        }
        loadPostsPage(context, limit, onComplete);
    }

    public static Post snapToPost(com.google.firebase.database.DataSnapshot snap) {
        if (snap == null) return null;
        try {
            Post p = snap.getValue(Post.class);
            if (p != null && p.getId() != 0) {
                return p;
            }
        } catch (Exception e) {
            android.util.Log.e("PostRepository", "snap.getValue(Post.class) failed for key " + snap.getKey() + ": " + e.getMessage());
        }

        try {
            int id = 0;
            Long idObj = snap.child("id").getValue(Long.class);
            if (idObj != null) {
                id = idObj.intValue();
            } else {
                try {
                    id = Integer.parseInt(snap.getKey());
                } catch (Exception ignored) {}
            }

            int userId = 0;
            Long uIdObj = snap.child("userId").getValue(Long.class);
            if (uIdObj == null) uIdObj = snap.child("user_id").getValue(Long.class);
            if (uIdObj != null) userId = uIdObj.intValue();

            String authorName = snap.child("authorName").getValue(String.class);
            if (authorName == null) authorName = snap.child("author_name").getValue(String.class);

            String authorProfileImage = snap.child("authorProfileImage").getValue(String.class);
            if (authorProfileImage == null) authorProfileImage = snap.child("author_profile_image").getValue(String.class);

            String content = snap.child("content").getValue(String.class);

            String imagePath = snap.child("imagePath").getValue(String.class);
            if (imagePath == null) imagePath = snap.child("image_path").getValue(String.class);

            String videoPath = snap.child("videoPath").getValue(String.class);
            if (videoPath == null) videoPath = snap.child("video_path").getValue(String.class);

            int likesCount = 0;
            Long likesObj = snap.child("likesCount").getValue(Long.class);
            if (likesObj != null) likesCount = likesObj.intValue();

            int commentsCount = 0;
            Long commentsObj = snap.child("commentsCount").getValue(Long.class);
            if (commentsObj != null) commentsCount = commentsObj.intValue();

            int sharesCount = 0;
            Long sharesObj = snap.child("sharesCount").getValue(Long.class);
            if (sharesObj != null) sharesCount = sharesObj.intValue();

            Boolean sensitiveObj = snap.child("isSensitive").getValue(Boolean.class);
            if (sensitiveObj == null) sensitiveObj = snap.child("sensitive").getValue(Boolean.class);
            boolean isSensitive = sensitiveObj != null && sensitiveObj;

            Boolean pinnedObj = snap.child("isPinned").getValue(Boolean.class);
            if (pinnedObj == null) pinnedObj = snap.child("pinned").getValue(Boolean.class);
            boolean isPinned = pinnedObj != null && pinnedObj;

            String createdAt = snap.child("createdAt").getValue(String.class);
            if (createdAt == null) createdAt = snap.child("created_at").getValue(String.class);

            Post post = new Post(id, userId, authorName, authorProfileImage, content, imagePath, videoPath, likesCount, false, createdAt);
            post.setCommentsCount(commentsCount);
            post.setSharesCount(sharesCount);
            post.setSensitive(isSensitive);
            post.setPinned(isPinned);
            return post;
        } catch (Exception e) {
            android.util.Log.e("PostRepository", "Manual snapToPost failed: " + e.getMessage(), e);
            return null;
        }
    }

    public static void loadPostsPage(Context context, int limit, Runnable onComplete) {
        Context ctx = context != null ? context : contextStatic;
        com.google.firebase.database.DatabaseReference ref = FirebaseHelper.getInstance().getRealtimeDb().getReference("posts");

        com.google.firebase.database.Query query;
        if (oldestLoadedPostKey == null) {
            query = ref.orderByKey().limitToLast(limit);
        } else {
            query = ref.orderByKey().endBefore(oldestLoadedPostKey).limitToLast(limit);
        }

        query.addListenerForSingleValueEvent(new com.google.firebase.database.ValueEventListener() {
            @Override
            public void onDataChange(@NonNull com.google.firebase.database.DataSnapshot snapshot) {
                List<Post> pagePosts = new ArrayList<>();
                String firstKeyInBatch = null;

                for (com.google.firebase.database.DataSnapshot snap : snapshot.getChildren()) {
                    if (firstKeyInBatch == null) {
                        firstKeyInBatch = snap.getKey();
                    }
                    Post post = snapToPost(snap);
                    if (post != null) {
                        postsCache.put(post.getId(), post);
                        pagePosts.add(post);
                    }
                }

                if (firstKeyInBatch != null) {
                    oldestLoadedPostKey = firstKeyInBatch;
                }

                if (snapshot.getChildrenCount() < limit) {
                    hasMorePostsToLoad = false;
                }

                if (ctx != null && !pagePosts.isEmpty()) {
                    saveCachedFeedPosts(ctx, pagePosts);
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
        });
    }

    private static com.google.firebase.database.ValueEventListener livePostsListener = null;
    private static com.google.firebase.database.ValueEventListener liveReactionsListener = null;

    public static com.google.firebase.database.ValueEventListener listenToRealtimePosts(Context context, Runnable onPostsUpdated) {
        Context ctx = context != null ? context : contextStatic;
        com.google.firebase.database.DatabaseReference ref = FirebaseHelper.getInstance().getRealtimeDb().getReference("posts");

        if (livePostsListener != null) {
            ref.removeEventListener(livePostsListener);
        }

        livePostsListener = new com.google.firebase.database.ValueEventListener() {
            @Override
            public void onDataChange(@NonNull com.google.firebase.database.DataSnapshot snapshot) {
                List<Post> allPosts = new ArrayList<>();
                for (com.google.firebase.database.DataSnapshot snap : snapshot.getChildren()) {
                    Post post = snapToPost(snap);
                    if (post != null) {
                        postsCache.put(post.getId(), post);
                        allPosts.add(post);
                    }
                }

                if (ctx != null && !allPosts.isEmpty()) {
                    saveCachedFeedPosts(ctx, allPosts);
                }

                if (onPostsUpdated != null) {
                    onPostsUpdated.run();
                }
            }

            @Override
            public void onCancelled(@NonNull com.google.firebase.database.DatabaseError error) {
                if (onPostsUpdated != null) {
                    onPostsUpdated.run();
                }
            }
        };

        ref.addValueEventListener(livePostsListener);

        try {
            com.google.firebase.database.DatabaseReference reactionsRef = FirebaseHelper.getInstance().getRealtimeDb().getReference("post_reactions");
            if (liveReactionsListener != null) reactionsRef.removeEventListener(liveReactionsListener);
            liveReactionsListener = new com.google.firebase.database.ValueEventListener() {
                @Override
                public void onDataChange(@NonNull com.google.firebase.database.DataSnapshot snapshot) {
                    Map<String, String> freshReactions = new java.util.HashMap<>();
                    for (com.google.firebase.database.DataSnapshot postSnap : snapshot.getChildren()) {
                        String postIdStr = postSnap.getKey();
                        if (postIdStr == null) continue;
                        for (com.google.firebase.database.DataSnapshot userSnap : postSnap.getChildren()) {
                            String userIdStr = userSnap.getKey();
                            String reaction = userSnap.getValue(String.class);
                            if (userIdStr != null && reaction != null && !reaction.trim().isEmpty() && !"UNLIKE".equalsIgnoreCase(reaction)) {
                                freshReactions.put(postIdStr + "_" + userIdStr, reaction);
                                // Avoid a second numeric alias for the same Firebase UID.
                                // Otherwise one user's reaction is counted twice.
                            }
                        }
                    }
                    userReactionsMap.clear();
                    userReactionsMap.putAll(freshReactions);
                    userReactionsMap.putAll(pendingReactions);

                    for (Post post : postsCache.values()) {
                        if (post != null) {
                            post.setLikesCount(getLikesCountForPost(post.getId()));
                        }
                    }

                    if (onPostsUpdated != null) {
                        onPostsUpdated.run();
                    }
                }

                @Override
                public void onCancelled(@NonNull com.google.firebase.database.DatabaseError error) {}
            };
            reactionsRef.addValueEventListener(liveReactionsListener);
        } catch (Exception ignored) {}

        return livePostsListener;
    }

    public static void loadAllPostsFromCloud(Runnable onComplete) {
        loadAllPostsFromCloud(contextStatic, onComplete);
    }

    public static void loadAllPostsFromCloud(Context context, Runnable onComplete) {
        Context ctx = context != null ? context : contextStatic;
        if (ctx != null) {
            List<Post> cached = getCachedFeedPosts(ctx);
            for (Post p : cached) {
                postsCache.put(p.getId(), p);
            }
        }
        listenToRealtimePosts(ctx, onComplete);
    }

    private static JSONObject postToJson(Post p) {
        try {
            JSONObject obj = new JSONObject();
            obj.put("id", p.getId());
            obj.put("userId", p.getUserId());
            obj.put("authorName", p.getAuthorName());
            obj.put("authorProfileImage", p.getAuthorProfileImage());
            obj.put("content", p.getContent());
            obj.put("imagePath", p.getImagePath());
            obj.put("videoPath", p.getVideoPath());
            obj.put("likesCount", p.getLikesCount());
            obj.put("likedByCurrentUser", p.isLikedByCurrentUser());
            obj.put("createdAt", p.getCreatedAt());
            obj.put("wallUserId", p.getWallUserId());
            obj.put("wallUserName", p.getWallUserName());
            obj.put("firebaseUid", p.getFirebaseUid());
            obj.put("isSensitive", p.isSensitive());
            obj.put("userReactionType", p.getUserReactionType());
            obj.put("sharesCount", p.getSharesCount());
            obj.put("commentsCount", p.getCommentsCount());
            obj.put("isSavedByCurrentUser", false);
            obj.put("isPinned", p.isPinned());
            return obj;
        } catch (Exception e) {
            return null;
        }
    }

    private static Post jsonToPost(JSONObject obj) {
        try {
            Post p = new Post(
                    obj.optInt("id"),
                    obj.optInt("userId"),
                    obj.optString("authorName", null),
                    obj.optString("authorProfileImage", null),
                    obj.optString("content", null),
                    obj.optString("imagePath", null),
                    obj.optString("videoPath", null),
                    obj.optInt("likesCount", 0),
                    obj.optBoolean("likedByCurrentUser", false),
                    obj.optString("createdAt", null)
            );
            p.setSensitive(obj.optBoolean("isSensitive", false));
            p.setWallUserId(obj.optInt("wallUserId", 0));
            p.setWallUserName(obj.optString("wallUserName", null));
            p.setFirebaseUid(obj.optString("firebaseUid", null));
            p.setUserReactionType(obj.optString("userReactionType", null));
            p.setSharesCount(obj.optInt("sharesCount", 0));
            p.setCommentsCount(obj.optInt("commentsCount", 0));
            p.setSavedByCurrentUser(false);
            p.setPinned(obj.optBoolean("isPinned", false));
            return p;
        } catch (Exception e) {
            return null;
        }
    }

    public List<Post> getAllPosts(int currentUserId) {
        if (contextStatic != null) loadPendingDeletions(contextStatic);
        if (postsCache.isEmpty() && contextStatic != null) {
            List<Post> cached = getCachedFeedPosts(contextStatic);
            for (Post p : cached) {
                postsCache.put(p.getId(), p);
            }
        }
        Map<Integer, Post> map = new LinkedHashMap<>();
        List<Post> list = new ArrayList<>(postsCache.values());
        for (Post post : list) {
            if (pendingDeletionIds.contains(post.getId())) continue;
            enrichPostAuthorData(post);
            // Champs propres au spectateur : pas de recyclage entre comptes.
            post.setLikedByCurrentUser(false);
            post.setUserReactionType(null);
            if (currentUserId > 0) {
                String firebaseUid = getAuthorFirebaseUid(currentUserId);
                String key1 = post.getId() + "_" + currentUserId;
                String key2 = post.getId() + "_" + firebaseUid;
                // A local pending UNLIKE takes priority over a stale cloud LIKE.
                String reaction = pendingReactions.get(key2);
                if (reaction == null) reaction = pendingReactions.get(key1);
                if (reaction == null) reaction = userReactionsMap.get(key2);
                if (reaction == null) reaction = userReactionsMap.get(key1);
                if (reaction != null && !"UNLIKE".equalsIgnoreCase(reaction)) {
                    post.setLikedByCurrentUser(true);
                    post.setUserReactionType(reaction);
                } else {
                    post.setLikedByCurrentUser(false);
                    post.setUserReactionType(null);
                }
            }
            map.put(post.getId(), post);
        }
        List<Post> uniqueList = new ArrayList<>();
        for (Post post : map.values()) {
            if (shouldShowPostToUser(post, currentUserId)) {
                uniqueList.add(post);
            }
        }
        Collections.sort(uniqueList, (p1, p2) -> {
            String t1 = p1.getCreatedAt() != null ? p1.getCreatedAt() : "";
            String t2 = p2.getCreatedAt() != null ? p2.getCreatedAt() : "";
            return -t1.compareTo(t2);
        });
        return uniqueList;
    }

    public boolean shouldShowPostToUser(Post post, int currentUserId) {
        if (post == null) return false;
        if (post.getReportCount() <= 5) return true;
        if (currentUserId == post.getUserId()) return true;
        User u = userRepository.getUserById(currentUserId);
        if (u != null && (u.isAdmin() || userRepository.isSuperAdmin(currentUserId))) return true;
        return false;
    }

    public List<Post> getPostsByUserId(int targetUserId, int currentUserId) {
        List<Post> result = new ArrayList<>();
        for (Post p : getAllPosts(currentUserId)) {
            if (p.getUserId() == targetUserId || p.getWallUserId() == targetUserId) {
                result.add(p);
            }
        }
        return result;
    }

    public static int getLikesCountForPost(int postId) {
        int count = 0;
        String prefix = postId + "_";
        for (Map.Entry<String, String> entry : userReactionsMap.entrySet()) {
            if (entry.getKey().startsWith(prefix)) {
                String val = entry.getValue();
                if (val != null && !"UNLIKE".equalsIgnoreCase(val)) {
                    count++;
                }
            }
        }
        return count;
    }

    public static Map<String, String> getUserReactionsMap() {
        return userReactionsMap;
    }

    public static java.util.List<String> getReactionEmojisForPost(int postId) {
        java.util.Set<String> emojis = new java.util.LinkedHashSet<>();
        String prefix = postId + "_";
        for (Map.Entry<String, String> entry : userReactionsMap.entrySet()) {
            if (entry.getKey().startsWith(prefix)) {
                String val = entry.getValue();
                if (val != null && !val.trim().isEmpty() && !"UNLIKE".equalsIgnoreCase(val)) {
                    String emoji = getEmojiForReaction(val);
                    if (emoji != null && !emoji.isEmpty()) {
                        emojis.add(emoji);
                    }
                }
            }
        }
        return new java.util.ArrayList<>(emojis);
    }

    public static String getEmojiForReaction(String reaction) {
        if (reaction == null) return "👍";
        String r = reaction.toUpperCase();
        if (r.contains("LOVE") || r.contains("❤️")) return "❤️";
        if (r.contains("HAHA") || r.contains("😄") || r.contains("😆")) return "😄";
        if (r.contains("WOW") || r.contains("😮")) return "😮";
        if (r.contains("SAD") || r.contains("😢")) return "😢";
        if (r.contains("ANGRY") || r.contains("😡")) return "😡";
        if (r.contains("CARE") || r.contains("🥰")) return "🥰";
        return reaction;
    }

    private void enrichPostAuthorData(Post post) {
        if (post == null) return;
        User user = userRepository.getUserById(post.getUserId());
        if (user != null) {
            if (user.getName() != null && !user.getName().trim().isEmpty()) {
                post.setAuthorName(user.getName());
            }
            if (user.getProfileImage() != null && !user.getProfileImage().trim().isEmpty()) {
                post.setAuthorProfileImage(user.getProfileImage());
            }
        }
        int commentCount = CommentRepository.getCommentsCountForPost(post.getId());
        if (commentCount > post.getCommentsCount()) {
            post.setCommentsCount(commentCount);
        }
        int realLikesCount = getLikesCountForPost(post.getId());
        post.setLikesCount(Math.max(0, realLikesCount));
    }

    public static void incrementPostCommentsCount(int postId) {
        Post post = postsCache.get(postId);
        if (post != null) {
            post.setCommentsCount(post.getCommentsCount() + 1);
            if (isNetworkAvailable(contextStatic)) {
                FirebaseHelper.getInstance().syncPostToRealtimeDb(post);
            }
        }
    }

    public boolean updatePost(int postId, int userId, String newText, String imagePath) {
        Post post = postsCache.get(postId);
        if (post != null && post.getUserId() == userId) {
            post.setContent(newText);
            if (imagePath != null) post.setImagePath(imagePath);
            saveCachedFeedPosts(context, new ArrayList<>(postsCache.values()));
            saveOfflinePost(context, post);
            if (isNetworkAvailable(context)) syncPendingPosts(context);
            return true;
        }
        return false;
    }

    public boolean deletePost(int postId, int userId) {
        Post post = postsCache.get(postId);
        if (post == null || userId <= 0 || post.getUserId() != userId || context == null) return false;
        // La suppression est idempotente et sera retentee si necessaire.
        queueDeletion(context, postId);
        removePendingPost(context, postId);
        postsCache.remove(postId);
        saveCachedFeedPosts(context, new ArrayList<>(postsCache.values()));
        if (isNetworkAvailable(context)) syncPendingDeletions(context);
        return true;
    }

    private String findCurrentReaction(int postId, int userId) {
        String uid = getAuthorFirebaseUid(userId);
        String uidKey = postId + "_" + uid;
        String numericKey = postId + "_" + userId;
        String value = pendingReactions.get(uidKey);
        if (value == null) value = pendingReactions.get(numericKey);
        if (value == null) value = userReactionsMap.get(uidKey);
        if (value == null) value = userReactionsMap.get(numericKey);
        return value;
    }

    public boolean toggleLikePost(int postId, int userId) {
        if (postId <= 0 || userId <= 0 || !postsCache.containsKey(postId)) return false;
        String current = findCurrentReaction(postId, userId);
        boolean active = current != null && !current.trim().isEmpty()
                && !"UNLIKE".equalsIgnoreCase(current);
        applyPostReaction(postId, userId, active ? "UNLIKE" : "LIKE");
        return !active;
    }

    public void setPostReaction(int postId, int userId, String reactionType) {
        if (postId <= 0 || userId <= 0 || !postsCache.containsKey(postId)) return;
        applyPostReaction(postId, userId, reactionType);
    }

    private void applyPostReaction(int postId, int userId, String reactionType) {
        Post post = postsCache.get(postId);
        if (post == null) return;
        String normalized = reactionType == null || reactionType.trim().isEmpty()
                ? "UNLIKE" : reactionType.trim().toUpperCase(java.util.Locale.ROOT);
        String firebaseUid = getAuthorFirebaseUid(userId);
        String canonicalIdentity = firebaseUid != null && !firebaseUid.trim().isEmpty()
                ? firebaseUid : String.valueOf(userId);
        String key = postId + "_" + canonicalIdentity;
        String numericKey = postId + "_" + userId;
        String previous = findCurrentReaction(postId, userId);
        boolean previouslyActive = previous != null && !previous.trim().isEmpty()
                && !"UNLIKE".equalsIgnoreCase(previous);
        if (normalized.equalsIgnoreCase(previous)) return;
        // Numeric aliases from older versions must not inflate the counter.
        if (!key.equals(numericKey)) userReactionsMap.remove(numericKey);
        userReactionsMap.put(key, normalized);
        boolean active = !"UNLIKE".equalsIgnoreCase(normalized);
        post.setLikedByCurrentUser(active);
        post.setUserReactionType(active ? normalized : null);
        post.setLikesCount(getLikesCountForPost(postId));
        if (context != null) {
            pendingReactions.put(key, normalized);
            savePendingReactions(context);
            saveCachedFeedPosts(context, new ArrayList<>(postsCache.values()));
            if (isNetworkAvailable(context)) syncPendingReactions(context);
        }
        if (active && !previouslyActive && post.getUserId() != userId) {
            notificationRepository.addNotification(post.getUserId(), userId,
                    "POST_REACTION", "POST", postId,
                    getUserName(userId) + " a réagi à votre publication.");
        }
    }

    private static synchronized void loadPendingReactions(Context context) {
        if (context == null) return;
        try {
            String serialized = context.getSharedPreferences(PREF_PENDING_REACTIONS, Context.MODE_PRIVATE)
                    .getString("items", "{}");
            JSONObject json = new JSONObject(serialized);
            java.util.Iterator<String> keys = json.keys();
            while (keys.hasNext()) {
                String key = keys.next();
                String value = json.optString(key, "");
                if (!value.isEmpty()) pendingReactions.put(key, value);
            }
            userReactionsMap.putAll(pendingReactions);
        } catch (Exception e) {
            android.util.Log.e("PostRepository", "Chargement des reactions", e);
        }
    }

    private static synchronized void savePendingReactions(Context context) {
        if (context == null) return;
        JSONObject json = new JSONObject();
        try {
            for (Map.Entry<String, String> entry : pendingReactions.entrySet()) {
                json.put(entry.getKey(), entry.getValue());
            }
            context.getSharedPreferences(PREF_PENDING_REACTIONS, Context.MODE_PRIVATE)
                    .edit().putString("items", json.toString()).apply();
        } catch (Exception e) {
            android.util.Log.e("PostRepository", "Sauvegarde des reactions", e);
        }
    }

    public static void syncPendingReactions(Context context) {
        if (context == null || !isNetworkAvailable(context)) return;
        loadPendingReactions(context);
        for (Map.Entry<String, String> entry : new java.util.HashMap<>(pendingReactions).entrySet()) {
            String key = entry.getKey();
            String reaction = entry.getValue();
            int sep = key.lastIndexOf('_');
            if (sep < 1 || sep >= key.length() - 1) continue;
            if (!inFlightReactions.add(key)) continue;
            try {
                int postId = Integer.parseInt(key.substring(0, sep));
                String userPart = key.substring(sep + 1);

                String firebaseUid = userPart;
                if (userPart.matches("\\d+")) {
                    int userId = Integer.parseInt(userPart);
                    try {
                        User u = new UserRepository().getUserById(userId);
                        if (u != null && u.getFirebaseUid() != null && !u.getFirebaseUid().isEmpty()) {
                            firebaseUid = u.getFirebaseUid();
                        }
                    } catch (Exception ignored) {}
                }
                if (firebaseUid == null || firebaseUid.isEmpty() || firebaseUid.matches("\\d+")) {
                    try {
                        if (FirebaseHelper.getInstance().getAuth().getCurrentUser() != null) {
                            firebaseUid = FirebaseHelper.getInstance().getAuth().getCurrentUser().getUid();
                        }
                    } catch (Exception ignored) {}
                }
                if (firebaseUid == null || firebaseUid.isEmpty()) {
                    firebaseUid = userPart;
                }

                FirebaseHelper.getInstance().getRealtimeDb().getReference("post_reactions")
                        .child(String.valueOf(postId))
                        .child(firebaseUid)
                        .setValue("UNLIKE".equalsIgnoreCase(reaction) ? null : reaction)
                        .addOnCompleteListener(task -> {
                            inFlightReactions.remove(key);
                            if (task.isSuccessful()) {
                                // Ne pas supprimer une nouvelle réaction arrivée entre-temps.
                                if (pendingReactions.remove(key, reaction)) {
                                    savePendingReactions(context);
                                } else {
                                    syncPendingReactions(context);
                                }
                            } else {
                                android.util.Log.e("PostRepository", "Reaction non synchronisee: " + key,
                                        task.getException());
                            }
                        });
            } catch (Exception e) {
                inFlightReactions.remove(key);
                android.util.Log.e("PostRepository", "Echec de reaction: " + key, e);
            }
        }
    }

    public void recordPostShare(int postId, int userId) {
        Post post = postsCache.get(postId);
        if (post != null) {
            post.setSharesCount(post.getSharesCount() + 1);
        }
    }

    public boolean toggleSavePost(int postId, int userId) {
        if (userId <= 0 || postId <= 0 || context == null || !postsCache.containsKey(postId)) return false;
        SharedPreferences prefs = context.getSharedPreferences(PREF_PRIVATE_STATES, Context.MODE_PRIVATE);
        String key = "saved_" + userId + "_" + postId;
        boolean next = !prefs.getBoolean(key, false);
        prefs.edit().putBoolean(key, next).apply();
        return next;
    }

    public List<Post> getSavedPosts(int currentUserId) {
        List<Post> saved = new ArrayList<>();
        if (currentUserId <= 0 || context == null) return saved;
        SharedPreferences prefs = context.getSharedPreferences(PREF_PRIVATE_STATES, Context.MODE_PRIVATE);
        for (Post p : getAllPosts(currentUserId)) {
            if (prefs.getBoolean("saved_" + currentUserId + "_" + p.getId(), false)) saved.add(p);
        }
        return saved;
    }

    public boolean togglePinPost(int postId, int userId) {
        Post post = postsCache.get(postId);
        if (post != null && post.getUserId() == userId) {
            boolean wasPinned = post.isPinned();
            post.setPinned(!wasPinned);
            saveCachedFeedPosts(context, new ArrayList<>(postsCache.values()));
            if (isNetworkAvailable(context)) {
                FirebaseHelper.getInstance().syncPostToRealtimeDb(post);
            }
            return !wasPinned;
        }
        return false;
    }

    public boolean reportPost(int postId, int reporterId, String reason) {
        ReportItem item = new ReportItem();
        item.reportId = Math.abs(java.util.UUID.randomUUID().hashCode());
        item.postId = postId;
        item.reporterId = reporterId;
        item.reporterName = getUserName(reporterId);
        item.reason = reason != null ? reason : "Contenu inapproprié";
        item.createdAt = TimeUtils.getCurrentLocalDateTime();

        Post p = postsCache.get(postId);
        if (p != null) {
            p.setReportCount(p.getReportCount() + 1);
            item.postContent = p.getContent();
            item.imagePath = p.getImagePath();
            item.videoPath = p.getVideoPath();
            saveCachedFeedPosts(contextStatic, new ArrayList<>(postsCache.values()));
        }

        reportsCache.add(item);
        return true;
    }

    public static class ReportItem {
        public int reportId;
        public int postId;
        public int reporterId;
        public String reporterName;
        public String postContent;
        public String reason;
        public String createdAt;
        public String imagePath;
        public String videoPath;
    }

    public List<ReportItem> getReports() {
        return new ArrayList<>(reportsCache);
    }

    public boolean deleteReport(int reportId) {
        return reportsCache.removeIf(item -> item.reportId == reportId);
    }

    private String getUserName(int userId) {
        User user = userRepository.getUserById(userId);
        return (user != null && user.getName() != null && !user.getName().trim().isEmpty()) ? user.getName() : "Utilisateur";
    }

    private String getUserProfileImage(int userId) {
        User user = userRepository.getUserById(userId);
        return user != null ? user.getProfileImage() : null;
    }

    public boolean isUserRestricted(int userId) {
        User user = userRepository.getUserById(userId);
        return user != null && user.isSuspended();
    }

    public static void clearCaches() {
        postsCache.clear();
        userReactionsMap.clear();
        pendingReactions.clear();
        inFlightReactions.clear();
        reportsCache.clear();
    }
}

