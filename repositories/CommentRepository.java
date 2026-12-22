package td.teladoum.baobab.repositories;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import td.teladoum.baobab.firebase.FirebaseHelper;
import td.teladoum.baobab.models.Comment;
import td.teladoum.baobab.models.User;
import td.teladoum.baobab.utils.TimeUtils;


/**
 * Repository Cloud-Native responsable des commentaires sur les publications via Realtime Database
 * avec persistance locale complète hors-ligne.
 */
public class CommentRepository {

    private static final Map<Integer, List<Comment>> commentsCache = new ConcurrentHashMap<>();
    private static final Map<String, String> commentReactionsMap = new ConcurrentHashMap<>();
    private static final Map<String, com.google.firebase.database.ValueEventListener> commentListenersMap = new ConcurrentHashMap<>();
    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final Context context;
    private static Context contextStatic;

    private static final String PREF_CACHED_COMMENTS = "baobab_cached_comments_pref";

    public CommentRepository(Context context) {
        this.notificationRepository = new NotificationRepository(context);
        this.userRepository = new UserRepository(context);
        this.context = context != null ? context.getApplicationContext() : null;
        if (this.context != null) {
            contextStatic = this.context;
        }
    }

    public CommentRepository(Object unused) {
        this.notificationRepository = new NotificationRepository(null);
        this.userRepository = new UserRepository();
        this.context = null;
    }

    public static int getCommentsCountForPost(int postId) {
        List<Comment> list = commentsCache.get(postId);
        if (list == null || list.isEmpty()) {
            if (contextStatic != null) {
                List<Comment> cached = getCachedComments(contextStatic, postId);
                if (!cached.isEmpty()) {
                    commentsCache.put(postId, cached);
                    return cached.size();
                }
            }
        }
        return list != null ? list.size() : 0;
    }

    public static int getLikesCountForComment(int commentId) {
        int count = 0;
        String prefix = commentId + "_";
        for (Map.Entry<String, String> entry : commentReactionsMap.entrySet()) {
            if (entry.getKey().startsWith(prefix)) {
                String val = entry.getValue();
                if (val != null && !"UNLIKE".equalsIgnoreCase(val)) {
                    count++;
                }
            }
        }
        return count;
    }

    public static Map<String, String> getCommentReactionsMap() {
        return commentReactionsMap;
    }

    public static List<String> getReactionEmojisForComment(int commentId) {
        java.util.Set<String> emojis = new java.util.LinkedHashSet<>();
        String prefix = commentId + "_";
        for (Map.Entry<String, String> entry : commentReactionsMap.entrySet()) {
            if (entry.getKey().startsWith(prefix)) {
                String val = entry.getValue();
                if (val != null && !"UNLIKE".equalsIgnoreCase(val)) {
                    String emoji = PostRepository.getEmojiForReaction(val);
                    if (emoji != null) emojis.add(emoji);
                }
            }
        }
        if (emojis.isEmpty()) {
            emojis.add("👍");
        }
        return new ArrayList<>(emojis);
    }

    private void enrichCommentReaction(Comment c, int currentUserId) {
        if (c == null) return;
        String reaction = commentReactionsMap.get(c.getId() + "_" + currentUserId);
        // Le flag userReactionType stocke sur un commentaire partage ne permet
        // pas d'identifier de facon fiable l'utilisateur connecte.
        // En l'absence de reaction personnelle connue, ne pas en inventer.
        boolean liked = reaction != null && !"UNLIKE".equalsIgnoreCase(reaction);
        c.setLikedByCurrentUser(liked);
        c.setUserReactionType(liked ? reaction : null);
        // Le compteur total est celui du commentaire synchronise.
        // Ne jamais le recalculer a partir d'une carte locale incomplete.
    }

    /**
     * Récupère la liste des commentaires pour un post donné.
     */
    public List<Comment> getCommentsForPost(int postId, int currentUserId) {
        List<Comment> list = commentsCache.get(postId);
        if (list == null || list.isEmpty()) {
            Context ctx = context != null ? context : contextStatic;
            if (ctx != null) {
                List<Comment> cached = getCachedComments(ctx, postId);
                if (!cached.isEmpty()) {
                    commentsCache.put(postId, cached);
                    list = cached;
                }
            }
        }
        if (list != null) {
            normalizeComments(list);
        }
        if (list == null) return new ArrayList<>();
        List<Comment> result = new ArrayList<>();
        UserRepository uRepo = new UserRepository(context != null ? context : contextStatic);
        User currentUser = uRepo.getUserById(currentUserId);
        boolean isAdmin = currentUser != null && (currentUser.isAdmin() || uRepo.isSuperAdmin(currentUserId));

        synchronized (list) {
            for (Comment c : list) {
                enrichCommentAuthor(c);
                enrichCommentReaction(c, currentUserId);
                if (c.getReportCount() <= 5 || c.getUserId() == currentUserId || isAdmin) {
                    result.add(c);
                }
            }
        }
        result.sort((c1, c2) -> {
            String t1 = c1 != null && c1.getCreatedAt() != null ? c1.getCreatedAt() : "";
            String t2 = c2 != null && c2.getCreatedAt() != null ? c2.getCreatedAt() : "";
            int cmp = t2.compareTo(t1);
            if (cmp != 0) return cmp;
            int id1 = c1 != null ? c1.getId() : 0;
            int id2 = c2 != null ? c2.getId() : 0;
            return Integer.compare(id2, id1);
        });
        return result;
    }

    /**
     * Charge et synchronise les commentaires depuis Firebase Realtime Database pour un index d'image spécifique.
     */
    /**
     * Ecoute l'ensemble des commentaires d'une publication, y compris les
     * anciens commentaires stockes directement sous post_comments/{postId}.
     * Les branches numeriques 0, 1, etc. correspondent aux images du post.
     */
    public void loadCommentsFromCloud(int postId, int imageIndex, Runnable onComplete) {
        if (postId <= 0) {
            if (onComplete != null) onComplete.run();
            return;
        }
        com.google.firebase.database.DatabaseReference ref = FirebaseHelper.getInstance()
                .getRealtimeDb().getReference("post_comments")
                .child(String.valueOf(postId));
        String listenerKey = String.valueOf(postId);
        // Remplacer l'ancien listener pour ne pas garder un callback d'une
        // Activity ou d'un ViewModel deja termine.
        com.google.firebase.database.ValueEventListener previous =
                commentListenersMap.remove(listenerKey);
        if (previous != null) ref.removeEventListener(previous);
        com.google.firebase.database.ValueEventListener listener =
                new com.google.firebase.database.ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull com.google.firebase.database.DataSnapshot snapshot) {
                        Map<Integer, Comment> byId = new HashMap<>();
                        for (com.google.firebase.database.DataSnapshot child : snapshot.getChildren()) {
                            // Ancien schema : post_comments/{postId}/{commentId}
                            Comment direct = safeReadComment(child, postId, -1);
                            if (direct != null) {
                                byId.put(direct.getId(), direct);
                                continue;
                            }
                            // Schema par photo : post_comments/{postId}/{imageIndex}/{commentId}
                            int idx;
                            try { idx = Integer.parseInt(child.getKey()); }
                            catch (Exception ignored) { continue; }
                            for (com.google.firebase.database.DataSnapshot commentSnap : child.getChildren()) {
                                Comment c = safeReadComment(commentSnap, postId, idx);
                                if (c != null) byId.put(c.getId(), c);
                            }
                        }
                        List<Comment> existing = commentsCache.get(postId);
                        if (existing != null) {
                            synchronized (existing) {
                                for (Comment localComment : existing) {
                                    if (localComment != null && !byId.containsKey(localComment.getId())) {
                                        byId.put(localComment.getId(), localComment);
                                    }
                                }
                            }
                        }

                        List<Comment> merged = Collections.synchronizedList(
                                sortCommentsHierarchically(new ArrayList<>(byId.values())));
                        normalizeComments(merged);
                        commentsCache.put(postId, merged);
                        Context ctx = context != null ? context : contextStatic;
                        if (ctx != null) saveCachedComments(ctx, postId, merged);
                        if (onComplete != null) onComplete.run();
                    }

                    @Override
                    public void onCancelled(@NonNull com.google.firebase.database.DatabaseError error) {
                        android.util.Log.e("CommentRepository", "Lecture commentaires post=" + postId,
                                error.toException());
                        if (onComplete != null) onComplete.run();
                    }
                };
        commentListenersMap.put(listenerKey, listener);
        ref.addValueEventListener(listener);
    }

    private static Comment safeReadComment(
            com.google.firebase.database.DataSnapshot snap, int postId, int imageIndex) {
        try {
            if (!snap.hasChild("content") && !snap.hasChild("imagePath")) return null;
            Comment comment = snap.getValue(Comment.class);
            if (comment == null) return null;
            if (comment.getId() <= 0) {
                try { comment.setId(Integer.parseInt(snap.getKey())); }
                catch (Exception ignored) { return null; }
            }
            if (comment.getPostId() <= 0) comment.setPostId(postId);
            if (comment.getImageIndex() < 0) comment.setImageIndex(imageIndex);
            return comment;
        } catch (Exception e) {
            android.util.Log.w("CommentRepository", "Commentaire illisible : " + snap.getKey(), e);
            return null;
        }
    }

    public void loadCommentsFromCloud(int postId, Runnable onComplete) {
        loadCommentsFromCloud(postId, 0, onComplete);
    }

    public static void saveCachedComments(Context context, int postId, List<Comment> comments) {
        if (context == null) return;
        try {
            SharedPreferences prefs = context.getSharedPreferences(PREF_CACHED_COMMENTS, Context.MODE_PRIVATE);
            JSONArray array = new JSONArray();
            if (comments != null) {
                synchronized (comments) {
                    for (Comment c : comments) {
                        JSONObject obj = commentToJson(c);
                        if (obj != null) {
                            array.put(obj);
                        }
                    }
                }
            }
            prefs.edit().putString("comments_post_" + postId, array.toString()).apply();
        } catch (Exception ignored) {}
    }

    /**
     * Récupère les commentaires depuis le cache local et normalise les anciens commentaires sans rootCommentId.
     */
    public static List<Comment> getCachedComments(Context context, int postId) {
        List<Comment> list = Collections.synchronizedList(new ArrayList<>());
        if (context == null) return list;
        try {
            SharedPreferences prefs = context.getSharedPreferences(PREF_CACHED_COMMENTS, Context.MODE_PRIVATE);
            String jsonStr = prefs.getString("comments_post_" + postId, "[]");
            JSONArray array = new JSONArray(jsonStr);
            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.getJSONObject(i);
                Comment c = jsonToComment(obj);
                if (c != null) {
                    list.add(c);
                }
            }
            normalizeComments(list);
        } catch (Exception ignored) {}
        return list;
    }

    public static void normalizeComments(List<Comment> comments) {
        if (comments == null || comments.isEmpty()) {
            return;
        }

        Map<Integer, Comment> commentMap = new HashMap<>();

        for (Comment comment : comments) {
            if (comment != null) {
                commentMap.put(comment.getId(), comment);
            }
        }

        for (Comment comment : comments) {

            if (comment == null) continue;

            Set<Integer> visited = new HashSet<>();

            Comment current = comment;

            int depth = 0;
            int rootId = comment.getId();

            while (current.getParentId() != null
                    && current.getParentId() > 0) {

                if (!visited.add(current.getId())) {
                    break;
                }

                Comment parent =
                        commentMap.get(current.getParentId());

                if (parent == null) {
                    break;
                }

                if (visited.contains(parent.getId())) {
                    break;
                }

                rootId = parent.getId();
                depth++;

                current = parent;
            }

            comment.setRootCommentId(rootId);
            comment.setDepth(depth);
        }
    }

    private static JSONObject commentToJson(Comment c) {
        try {
            JSONObject obj = new JSONObject();
            obj.put("id", c.getId());
            obj.put("postId", c.getPostId());
            if (c.getParentId() != null) {
                obj.put("parentId", c.getParentId().intValue());
            }
            if (c.getRootCommentId() != null) {
                obj.put("rootCommentId", c.getRootCommentId().intValue());
            }
            obj.put("depth", c.getDepth());
            obj.put("userId", c.getUserId());
            obj.put("authorName", c.getAuthorName());
            obj.put("authorProfileImage", c.getAuthorProfileImage());
            obj.put("content", c.getContent());
            obj.put("imagePath", c.getImagePath());
            obj.put("likesCount", c.getLikesCount());
            obj.put("likedByCurrentUser", c.isLikedByCurrentUser());
            obj.put("userReactionType", c.getUserReactionType());
            obj.put("imageIndex", c.getImageIndex());
            obj.put("createdAt", c.getCreatedAt());
            return obj;
        } catch (Exception e) {
            return null;
        }
    }

    private static Comment jsonToComment(JSONObject obj) {
        try {
            Integer parentId = obj.has("parentId") && !obj.isNull("parentId") ? obj.getInt("parentId") : null;
            Integer rootCommentId = obj.has("rootCommentId") && !obj.isNull("rootCommentId") ? obj.getInt("rootCommentId") : null;
            int depth = obj.optInt("depth", 0);
            Comment c = new Comment(
                    obj.optInt("id"),
                    obj.optInt("postId"),
                    parentId,
                    obj.optInt("userId"),
                    obj.optString("authorName", null),
                    obj.optString("authorProfileImage", null),
                    obj.optString("content", null),
                    obj.optInt("likesCount", 0),
                    obj.optBoolean("likedByCurrentUser", false),
                    obj.optString("createdAt", null)
            );
            c.setRootCommentId(rootCommentId);
            c.setDepth(depth);
            c.setImagePath(obj.optString("imagePath", null));
            c.setUserReactionType(obj.optString("userReactionType", null));
            c.setImageIndex(obj.optInt("imageIndex", -1));
            return c;
        } catch (Exception e) {
            return null;
        }
    }

    private void enrichCommentAuthor(Comment comment) {
        if (comment == null) return;
        if (comment.getAuthorName() == null || comment.getAuthorName().isEmpty() || "Utilisateur".equals(comment.getAuthorName()) || comment.getAuthorProfileImage() == null) {
            User user = userRepository.getUserById(comment.getUserId());
            if (user != null) {
                if (user.getName() != null && !user.getName().trim().isEmpty()) {
                    comment.setAuthorName(user.getName());
                }
                if (user.getProfileImage() != null && !user.getProfileImage().trim().isEmpty()) {
                    comment.setAuthorProfileImage(user.getProfileImage());
                }
            }
        }
    }

    private Comment findCommentById(int postId, Integer commentId) {
        if (commentId == null) {
            return null;
        }
        List<Comment> list = commentsCache.get(postId);
        if (list == null) {
            return null;
        }
        synchronized (list) {
            for (Comment c : list) {
                if (c.getId() == commentId) {
                    return c;
                }
            }
        }
        return null;
    }

    public boolean addComment(int postId, Integer parentId, int currentUserId, String content) {
        return addComment(postId, parentId, currentUserId, content, null, -1);
    }

    public boolean addComment(int postId, Integer parentId, int currentUserId, String content, String imagePath) {
        return addComment(postId, parentId, currentUserId, content, imagePath, -1);
    }

    public boolean addComment(int postId, Integer parentId, int currentUserId, String content, String imagePath, int imageIndex) {
        boolean hasText = content != null && !content.trim().isEmpty();
        boolean hasImage = imagePath != null && !imagePath.trim().isEmpty();

        if (!hasText && !hasImage) {
            return false;
        }

        int commentId = Math.abs((postId + "_" + currentUserId + "_" + System.currentTimeMillis()).hashCode());
        String createdAt = TimeUtils.getCurrentLocalDateTime();

        User user = userRepository.getUserById(currentUserId);
        String authorName = (user != null && user.getName() != null && !user.getName().trim().isEmpty()) ? user.getName() : "Utilisateur";
        String authorProfileImage = user != null ? user.getProfileImage() : null;

        Comment parentComment = findCommentById(postId, parentId);

        Integer rootCommentId;
        int depth;

        if (parentComment == null) {
            rootCommentId = commentId;
            depth = 0;
        } else {
            rootCommentId = parentComment.getRootCommentId();
            if (rootCommentId == null) {
                rootCommentId = parentComment.getId();
            }
            depth = parentComment.getDepth() + 1;
        }

        Comment comment = new Comment();
        comment.setId(commentId);
        comment.setPostId(postId);
        comment.setParentId(parentId);
        comment.setRootCommentId(rootCommentId);
        comment.setDepth(depth);
        comment.setUserId(currentUserId);
        comment.setAuthorName(authorName);
        comment.setAuthorProfileImage(authorProfileImage);
        comment.setContent(hasText ? content.trim() : "");
        comment.setImagePath(imagePath);
        comment.setImageIndex(imageIndex);
        comment.setCreatedAt(createdAt);
        comment.setDeleted(false);
        comment.setEdited(false);
        comment.setVersion(1);
        comment.setLastModifiedAt(System.currentTimeMillis());

        if (user != null && user.getFirebaseUid() != null && !user.getFirebaseUid().isEmpty()) {
            comment.setFirebaseUid(user.getFirebaseUid());
        } else {
            try {
                if (com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser() != null) {
                    comment.setFirebaseUid(com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser().getUid());
                }
            } catch (Exception ignored) {}
        }

        List<Comment> comments = commentsCache.computeIfAbsent(postId, k -> Collections.synchronizedList(new ArrayList<>()));
        comments.add(comment);
        List<Comment> sorted = sortCommentsHierarchically(new ArrayList<>(comments));
        commentsCache.put(postId, Collections.synchronizedList(sorted));
        comments = commentsCache.get(postId);

        Context ctx = context != null ? context : contextStatic;
        if (ctx != null) {
            saveCachedComments(ctx, postId, comments);
        }

        PostRepository.incrementPostCommentsCount(postId);

        FirebaseHelper.getInstance().syncCommentToRealtimeDb(postId, imageIndex, comment);

        if (parentComment != null && parentComment.getUserId() != currentUserId) {
            notificationRepository.addNotification(
                    parentComment.getUserId(),
                    currentUserId,
                    "COMMENT_REPLY",
                    "COMMENT",
                    parentComment.getId(),
                    authorName + " a répondu à votre commentaire"
            );
        } else {
            String snippet = hasText ? (content.length() > 35 ? content.substring(0, 35) + "..." : content) : "Image partagée";
            notificationRepository.addNotification(currentUserId, currentUserId, "POST_COMMENT", "POST", postId, "Un commentaire a été ajouté : \"" + snippet + "\"");
        }

        return true;
    }

    public List<Comment> getCommentsForImage(int postId, int imageIndex, int currentUserId) {
        List<Comment> list = commentsCache.get(postId);
        if (list == null || list.isEmpty()) {
            Context ctx = context != null ? context : contextStatic;
            if (ctx != null) {
                List<Comment> cached = getCachedComments(ctx, postId);
                if (!cached.isEmpty()) {
                    commentsCache.put(postId, cached);
                    list = cached;
                }
            }
        }
        if (list == null) return new ArrayList<>();
        List<Comment> result = new ArrayList<>();
        UserRepository uRepo = new UserRepository(context != null ? context : contextStatic);
        User currentUser = uRepo.getUserById(currentUserId);
        boolean isAdmin = currentUser != null && (currentUser.isAdmin() || uRepo.isSuperAdmin(currentUserId));

        synchronized (list) {
            for (Comment c : list) {
                enrichCommentAuthor(c);
                enrichCommentReaction(c, currentUserId);
                boolean matchesImage = c.getImageIndex() == imageIndex
                        || (imageIndex == 0 && c.getImageIndex() < 0);
                if (matchesImage && (c.getReportCount() <= 5 || c.getUserId() == currentUserId || isAdmin)) {
                    result.add(c);
                }
            }
        }
        return sortCommentsHierarchically(result);
    }

    public static List<Comment> sortCommentsHierarchically(List<Comment> rawList) {
        List<Comment> sorted = new ArrayList<>();
        if (rawList == null) return sorted;

        List<Comment> parents = new ArrayList<>();
        Map<Integer, List<Comment>> childrenMap = new HashMap<>();

        for (Comment c : rawList) {
            if (c == null) continue;
            if (c.getParentId() == null || c.getParentId() <= 0) {
                parents.add(c);
            } else {
                int parentId = c.getParentId();
                childrenMap.computeIfAbsent(parentId, k -> new ArrayList<>()).add(c);
            }
        }

        parents.sort((c1, c2) -> {
            String t1 = c1.getCreatedAt() != null ? c1.getCreatedAt() : "";
            String t2 = c2.getCreatedAt() != null ? c2.getCreatedAt() : "";
            int cmp = t2.compareTo(t1);
            if (cmp != 0) return cmp;
            return Integer.compare(c2.getId(), c1.getId());
        });

        for (Comment parent : parents) {
            sorted.add(parent);
            List<Comment> children = childrenMap.get(parent.getId());
            if (children != null && !children.isEmpty()) {
                children.sort((c1, c2) -> {
                    String t1 = c1.getCreatedAt() != null ? c1.getCreatedAt() : "";
                    String t2 = c2.getCreatedAt() != null ? c2.getCreatedAt() : "";
                    int cmp = t1.compareTo(t2);
                    if (cmp != 0) return cmp;
                    return Integer.compare(c1.getId(), c2.getId());
                });
                sorted.addAll(children);
            }
        }

        for (Map.Entry<Integer, List<Comment>> entry : childrenMap.entrySet()) {
            boolean found = false;
            for (Comment p : parents) {
                if (p.getId() == entry.getKey()) {
                    found = true;
                    break;
                }
            }
            if (!found) {
                sorted.addAll(entry.getValue());
            }
        }

        return sorted;
    }

    public static int getCommentsCountForImage(int postId, int imageIndex) {
        List<Comment> list = commentsCache.get(postId);
        if (list == null || list.isEmpty()) {
            if (contextStatic != null) {
                List<Comment> cached = getCachedComments(contextStatic, postId);
                if (!cached.isEmpty()) {
                    commentsCache.put(postId, cached);
                    list = cached;
                }
            }
        }
        if (list == null) return 0;
        int count = 0;
        synchronized (list) {
            for (Comment c : list) {
                if (c.getImageIndex() == imageIndex
                        || (imageIndex == 0 && c.getImageIndex() < 0)) {
                    count++;
                }
            }
        }
        return count;
    }

    public boolean editComment(int commentId, String newContent) {
        for (Map.Entry<Integer, List<Comment>> entry : commentsCache.entrySet()) {
            int postId = entry.getKey();
            List<Comment> list = entry.getValue();
            if (list != null) {
                synchronized (list) {
                    for (Comment c : list) {
                        if (c.getId() == commentId) {
                            c.setContent(newContent);
                            Context ctx = context != null ? context : contextStatic;
                            if (ctx != null) {
                                saveCachedComments(ctx, postId, list);
                            }
                            FirebaseHelper.getInstance().syncCommentToRealtimeDb(postId, c.getImageIndex(), c);
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    public boolean toggleLikeComment(int commentId, int currentUserId) {
        for (Map.Entry<Integer, List<Comment>> entry : commentsCache.entrySet()) {
            int postId = entry.getKey();
            List<Comment> list = entry.getValue();
            if (list == null) continue;
            synchronized (list) {
                for (Comment c : list) {
                    if (c == null || c.getId() != commentId) continue;
                    String key = commentId + "_" + currentUserId;
                    String previous = commentReactionsMap.get(key);
                    boolean wasLiked = previous != null
                            ? !"UNLIKE".equalsIgnoreCase(previous)
                            : c.isLikedByCurrentUser();
                    boolean nowLiked = !wasLiked;
                    commentReactionsMap.put(key, nowLiked ? "LIKE" : "UNLIKE");
                    c.setLikedByCurrentUser(nowLiked);
                    c.setUserReactionType(nowLiked ? "LIKE" : null);

                    int currentLikes = c.getLikesCount();
                    if (wasLiked) {
                        currentLikes = Math.max(0, currentLikes - 1);
                    } else {
                        currentLikes = currentLikes + 1;
                    }
                    c.setLikesCount(currentLikes);

                    Context ctx = context != null ? context : contextStatic;
                    if (ctx != null) saveCachedComments(ctx, postId, list);
                    FirebaseHelper helper = FirebaseHelper.getInstance();
                    helper.syncCommentLikesCountToRealtimeDb(
                            postId, c.getImageIndex(), c.getId(), c.getLikesCount());
                    helper.syncCommentReactionToRealtimeDb(commentId, currentUserId,
                            nowLiked ? "LIKE" : "UNLIKE");
                    helper.syncCommentToRealtimeDb(postId, c.getImageIndex(), c);
                    return nowLiked;
                }
            }
        }
        return false;
    }

    public void setCommentReaction(int commentId, int currentUserId, String reactionType) {
        for (Map.Entry<Integer, List<Comment>> entry : commentsCache.entrySet()) {
            int postId = entry.getKey();
            List<Comment> list = entry.getValue();
            if (list == null) continue;
            synchronized (list) {
                for (Comment c : list) {
                    if (c == null || c.getId() != commentId) continue;
                    String key = commentId + "_" + currentUserId;
                    String previous = commentReactionsMap.get(key);
                    boolean wasLiked = previous != null
                            ? !"UNLIKE".equalsIgnoreCase(previous)
                            : c.isLikedByCurrentUser();
                    boolean nowLiked = reactionType != null
                            && !reactionType.trim().isEmpty()
                            && !"UNLIKE".equalsIgnoreCase(reactionType);
                    String stored = nowLiked ? reactionType : "UNLIKE";
                    commentReactionsMap.put(key, stored);
                    c.setLikedByCurrentUser(nowLiked);
                    c.setUserReactionType(nowLiked ? reactionType : null);

                    int currentLikes = c.getLikesCount();
                    if (wasLiked != nowLiked) {
                        if (wasLiked) {
                            currentLikes = Math.max(0, currentLikes - 1);
                        } else {
                            currentLikes = currentLikes + 1;
                        }
                    }
                    c.setLikesCount(currentLikes);

                    Context ctx = context != null ? context : contextStatic;
                    if (ctx != null) saveCachedComments(ctx, postId, list);
                    FirebaseHelper helper = FirebaseHelper.getInstance();
                    helper.syncCommentLikesCountToRealtimeDb(
                            postId, c.getImageIndex(), c.getId(), c.getLikesCount());
                    helper.syncCommentReactionToRealtimeDb(commentId, currentUserId, stored);
                    helper.syncCommentToRealtimeDb(postId, c.getImageIndex(), c);
                    return;
                }
            }
        }
    }

    public boolean reportPost(int postId, int currentUserId, String reason) {
        return true;
    }

    public boolean reportComment(int commentId, int currentUserId) {
        try {
            for (Map.Entry<Integer, List<Comment>> entry : commentsCache.entrySet()) {
                synchronized (entry.getValue()) {
                    for (Comment c : entry.getValue()) {
                        if (c.getId() == commentId) {
                            c.setReportCount(c.getReportCount() + 1);
                            Context ctx = context != null ? context : contextStatic;
                            if (ctx != null) {
                                saveCachedComments(ctx, entry.getKey(), entry.getValue());
                            }
                            break;
                        }
                    }
                }
            }
            FirebaseHelper.getInstance().getRealtimeDb().getReference("comment_reports")
                    .child(String.valueOf(commentId))
                    .child(String.valueOf(currentUserId))
                    .setValue(true);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Efface tous les caches mémoire des commentaires.
     */
    public static void clearCaches() {
        commentsCache.clear();
        commentListenersMap.clear();
    }
}
