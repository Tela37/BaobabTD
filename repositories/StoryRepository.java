package td.teladoum.baobab.repositories;

import android.content.Context;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.DataSnapshot;
import td.teladoum.baobab.firebase.FirebaseHelper;
import td.teladoum.baobab.models.Story;
import td.teladoum.baobab.models.User;
import td.teladoum.baobab.models.UserStoryGroup;
import td.teladoum.baobab.utils.TimeUtils;

/**
 * Repository 100% Cloud-Native (Firebase Realtime Database), sans stockage local Room/SQLite.
 */
public class StoryRepository {

    private final Map<Integer, Story> storiesCache = new ConcurrentHashMap<>();
    private final Map<Integer, Set<Integer>> storyViewsMap = new ConcurrentHashMap<>();
    private final Map<Integer, Map<String, td.teladoum.baobab.models.StoryView>> storyViewDetailsMap = new ConcurrentHashMap<>();
    private final Map<Integer, android.os.Handler> viewDelayHandlers = new ConcurrentHashMap<>();
    private com.google.firebase.database.ValueEventListener liveStoriesListener;
    private final Context context;
    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final Runnable friendshipObserver = this::notifyStoryChanges;

    public StoryRepository(Context context) {
 
        this.context = context != null
                ? context.getApplicationContext()
                : null;
 
        this.notificationRepository =
                new NotificationRepository(context);
 
        this.userRepository =
                new UserRepository(context);
 
        FriendRepository.addFriendshipObserver(friendshipObserver);
    }

    public boolean createStory(int userId, String imagePath, String caption) {
        return createStory(userId, imagePath, caption, null, null, "FRIENDS");
    }

    public boolean createStory(int userId, String imagePath, String caption, String musicTitle, String musicUrl) {
        return createStory(userId, imagePath, caption, musicTitle, musicUrl, "FRIENDS");
    }

    public boolean createStory(int userId, String imagePath, String caption, String musicTitle, String musicUrl, String privacy) {
        int id = Math.abs((userId + "_" + System.currentTimeMillis()).hashCode());
        String createdAt = TimeUtils.getCurrentLocalDateTime();

        User user = userRepository.getUserById(userId);
        String userName = (user != null && user.getName() != null && !user.getName().trim().isEmpty()) ? user.getName() : "Utilisateur";
        String userAvatar = user != null ? user.getProfileImage() : null;

        Story story = new Story(id, userId, userName, userAvatar, imagePath, caption != null ? caption.trim() : "", createdAt);
        story.setMusicTitle(musicTitle);
        story.setMusicUrl(musicUrl);
        story.setPrivacy(privacy != null ? privacy : "FRIENDS");

        FriendRepository friendRepo = new FriendRepository(context);
        List<Integer> friends = friendRepo.getFriendIds(userId);
        story.setAllowedUserIds(friends);

        if (user != null && user.getFirebaseUid() != null && !user.getFirebaseUid().isEmpty()) {
            story.setFirebaseUid(user.getFirebaseUid());
        } else {
            try {
                if (FirebaseHelper.getInstance().getAuth().getCurrentUser() != null) {
                    story.setFirebaseUid(FirebaseHelper.getInstance().getAuth().getCurrentUser().getUid());
                }
            } catch (Exception ignored) {}
        }
        storiesCache.put(id, story);

        // Sync to Firebase Realtime Database exclusively
        FirebaseHelper.getInstance().syncStoryToRealtimeDb(story);

        return true;
    }

    private final List<Runnable> storyChangeCallbacks = new java.util.concurrent.CopyOnWriteArrayList<>();

    /** Charge les amities avant les stories et notifie les ecrans a chaque changement. */
    public void loadStoriesFromCloud(Runnable onComplete) {
        if (onComplete != null && !storyChangeCallbacks.contains(onComplete)) {
            storyChangeCallbacks.add(onComplete);
        }
        FriendRepository.syncFriendDataFromCloud(() -> {
            if (liveStoriesListener == null) {
                liveStoriesListener = new com.google.firebase.database.ValueEventListener() {
                    @Override
                    public void onDataChange(@androidx.annotation.NonNull com.google.firebase.database.DataSnapshot snapshot) {
                        storiesCache.clear();
                        for (com.google.firebase.database.DataSnapshot snap : snapshot.getChildren()) {
                            Story story = snap.getValue(Story.class);
                            if (story != null && story.getId() > 0) {
                                storiesCache.put(story.getId(), story);
                                syncStoryViewsFromCloud(story.getId());
                            }
                        }
                        notifyStoryChanges();
                    }
                    @Override
                    public void onCancelled(@androidx.annotation.NonNull com.google.firebase.database.DatabaseError error) {
                        android.util.Log.e("STORIES", "Lecture des stories impossible", error.toException());
                        storiesCache.clear();
                        notifyStoryChanges();
                    }
                };
                FirebaseHelper.getInstance().getRealtimeDb().getReference("stories")
                        .addValueEventListener(liveStoriesListener);
            } else {
                notifyStoryChanges();
            }
        });
    }

    private void notifyStoryChanges() {
        new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
            for (Runnable callback : storyChangeCallbacks) {
                if (callback != null) callback.run();
            }
        });
    }

    /** Appeler lors de la destruction de l'ecran qui detient ce repository. */
    public void stopListeningStories() {
        FriendRepository.removeFriendshipObserver(friendshipObserver);
        if (liveStoriesListener != null) {
            FirebaseHelper.getInstance().getRealtimeDb().getReference("stories")
                    .removeEventListener(liveStoriesListener);
            liveStoriesListener = null;
        }
        storyChangeCallbacks.clear();
    }

    private void syncStoryViewsFromCloud(int storyId) {
        try {
            FirebaseHelper.getInstance().getRealtimeDb()
                    .getReference("stories")
                    .child(String.valueOf(storyId))
                    .child("views")
                    .addListenerForSingleValueEvent(new com.google.firebase.database.ValueEventListener() {
                        @Override
                        public void onDataChange(@androidx.annotation.NonNull com.google.firebase.database.DataSnapshot snapshot) {
                            Set<Integer> viewers = storyViewsMap.computeIfAbsent(storyId, k -> java.util.Collections.synchronizedSet(new HashSet<>()));
                            Map<String, td.teladoum.baobab.models.StoryView> detailsMap = storyViewDetailsMap.computeIfAbsent(storyId, k -> new ConcurrentHashMap<>());
                            for (com.google.firebase.database.DataSnapshot snap : snapshot.getChildren()) {
                                try {
                                    td.teladoum.baobab.models.StoryView sv = snap.getValue(td.teladoum.baobab.models.StoryView.class);
                                    if (sv != null) {
                                        viewers.add(sv.getUserId());
                                        detailsMap.put(snap.getKey(), sv);
                                    } else {
                                        String key = snap.getKey();
                                        if (key != null) {
                                            int viewerId = Integer.parseInt(key);
                                            viewers.add(viewerId);
                                        }
                                    }
                                } catch (Exception ignored) {}
                            }
                            Story story = storiesCache.get(storyId);
                            if (story != null) {
                                story.setViews(detailsMap);
                            }
                        }

                        @Override
                        public void onCancelled(@androidx.annotation.NonNull com.google.firebase.database.DatabaseError error) {}
                    });
        } catch (Exception ignored) {}
    }

    public void loadStoriesPage(int limit, Runnable onComplete) {
        FirebaseHelper.getInstance().getRealtimeDb().getReference("stories")
                .orderByKey()
                .limitToLast(limit)
                .addListenerForSingleValueEvent(new com.google.firebase.database.ValueEventListener() {
                    @Override
                    public void onDataChange(@androidx.annotation.NonNull com.google.firebase.database.DataSnapshot snapshot) {
                        for (com.google.firebase.database.DataSnapshot snap : snapshot.getChildren()) {
                            try {
                                Story story = snap.getValue(Story.class);
                                if (story != null) {
                                    storiesCache.put(story.getId(), story);
                                }
                            } catch (Exception ignored) {}
                        }
                        if (onComplete != null) {
                            new android.os.Handler(android.os.Looper.getMainLooper()).post(onComplete);
                        }
                    }

                    @Override
                    public void onCancelled(@androidx.annotation.NonNull com.google.firebase.database.DatabaseError error) {
                        if (onComplete != null) {
                            new android.os.Handler(android.os.Looper.getMainLooper()).post(onComplete);
                        }
                    }
                });
    }

    public List<Story> getAllStories() {
        return new ArrayList<>(storiesCache.values());
    }

    public Story getStoryById(int storyId) {
        return storiesCache.get(storyId);
    }

    public Story getStoryById(String idStr) {
        if (idStr == null) return null;
        try {
            int id = Integer.parseInt(idStr);
            return storiesCache.get(id);
        } catch (Exception e) {
            return null;
        }
    }

    public void deleteStory(int storyId) {
        storiesCache.remove(storyId);
        try {
            FirebaseHelper.getInstance()
                    .getRealtimeDb()
                    .getReference("stories")
                    .child(String.valueOf(storyId))
                    .removeValue();
        } catch (Exception ignored) {}

        StoryHighlightRepository highlightRepository = new StoryHighlightRepository(context);
        highlightRepository.loadHighlightsFromFirebase(() -> {
            highlightRepository.removeStoryFromAllHighlights(String.valueOf(storyId));
        });
    }

    public void deleteStory(String storyIdStr) {
        try {
            int storyId = Integer.parseInt(storyIdStr);
            deleteStory(storyId);
        } catch (Exception ignored) {}
    }

    public void archiveExpiredStories() {
        long now = System.currentTimeMillis();
        for (Story story : getAllStories()) {
            if (story != null && !story.isArchived() && story.getExpireAt() <= now) {
                story.setArchived(true);
                updateStory(story);
                archiveStoryFirebase(story);
            }
        }
    }

    private void archiveStoryFirebase(Story story) {
        if (story == null || story.getId() <= 0) return;
        try {
            FirebaseHelper.getInstance()
                    .getRealtimeDb()
                    .getReference("stories")
                    .child(String.valueOf(story.getId()))
                    .child("archived")
                    .setValue(true);
        } catch (Exception ignored) {}
    }

    public void expireStories() {
        archiveExpiredStories();
    }

    public List<Story> getActiveStories() {
        archiveExpiredStories();
        List<Story> result = new ArrayList<>();
        for (Story story : getAllStories()) {
            if (story != null && !story.isArchived() && !story.isExpired()) {
                result.add(story);
            }
        }
        return result;
    }

    public List<Story> getStoriesVisibleForUser(int currentUserId) {
        archiveExpiredStories();
        List<Story> visibleStories = new ArrayList<>();
        for (Story story : getActiveStories()) {
            if (canViewStory(currentUserId, story.getUserId(), story)) {
                visibleStories.add(story);
            }
        }
        return visibleStories;
    }

    public boolean canAccessArchives(int ownerUserId, int requesterUserId) {
        if (ownerUserId == requesterUserId) {
            return true;
        }
        User requester = userRepository.getUserById(requesterUserId);
        if (requester == null) {
            return false;
        }
        return requester.isAdmin() || requester.isSuperAdmin();
    }

    public List<Story> getArchivedStories(int ownerUserId, int requesterUserId) {
        if (!canAccessArchives(ownerUserId, requesterUserId)) {
            return new ArrayList<>();
        }
        expireStories();
        List<Story> result = new ArrayList<>();
        for (Story story : getAllStories()) {
            if (story != null && story.getUserId() == ownerUserId && story.isArchived()) {
                result.add(story);
            }
        }
        return result;
    }

    public List<Story> getArchivedStories(int userId) {
        return getArchivedStories(userId, userId);
    }



    public void updateStory(Story story) {
        if (story == null) return;
        storiesCache.put(story.getId(), story);
        FirebaseHelper.getInstance().syncStoryToRealtimeDb(story);
    }

    public List<Story> getRecentStories() {
        return getActiveStories();
    }

    public List<Story> getRecentStories(int currentUserId) {
        return getStoriesVisibleForUser(currentUserId);
    }

    public boolean userHasActiveStory(int userId) {
        for (Story story : getRecentStories()) {
            if (story != null && story.getUserId() == userId) {
                return true;
            }
        }
        return false;
    }

    public boolean userHasUnseenStory(int userId, int currentUserId) {
        for (Story story : getRecentStories()) {
            if (story != null && story.getUserId() == userId) {
                Set<Integer> viewers = storyViewsMap.get(story.getId());
                boolean viewed = viewers != null && viewers.contains(currentUserId);
                if (!viewed) {
                    return true;
                }
            }
        }
        return false;
    }

    public List<UserStoryGroup> getGroupedRecentStories() {
        List<Story> allStories = getRecentStories();
        List<UserStoryGroup> groups = new ArrayList<>();

        for (Story story : allStories) {
            User user = userRepository.getUserById(story.getUserId());
            if (user != null) {
                if (user.getProfileImage() != null && !user.getProfileImage().trim().isEmpty()) {
                    story.setUserAvatar(user.getProfileImage());
                }
                if (user.getName() != null && !user.getName().trim().isEmpty()) {
                    story.setUserName(user.getName());
                }
            }

            UserStoryGroup existingGroup = null;
            for (UserStoryGroup group : groups) {
                if (group.getUserId() == story.getUserId()) {
                    existingGroup = group;
                    break;
                }
            }

            if (existingGroup != null) {
                existingGroup.getStories().add(story);
            } else {
                List<Story> userStories = new ArrayList<>();
                userStories.add(story);
                UserStoryGroup newGroup = new UserStoryGroup(
                        story.getUserId(),
                        story.getUserName(),
                        story.getUserAvatar(),
                        userStories
                );
                groups.add(newGroup);
            }
        }

        return groups;
    }

    public boolean setStoryReaction(int storyId, int userId, String reactionType) {
        FirebaseHelper.getInstance().syncStoryReactionToRealtimeDb(storyId, userId, reactionType);
        return true;
    }

    public String getStoryReaction(int storyId, int userId) {
        return null;
    }

    public boolean canViewStory(int viewerId, int ownerId, Story story) {
        if (story == null || story.getUserId() != ownerId) return false;
        if (story.isArchived() || story.isExpired()) return false;
        if (viewerId == ownerId) return true;
        if (viewerId <= 0 || ownerId <= 0) return false;

        String privacy = story.getPrivacy();
        if (privacy == null || "ONLY_ME".equalsIgnoreCase(privacy)) return false;

        FriendRepository friendRepo = new FriendRepository(context);
        User owner = userRepository.getUserById(ownerId);

        boolean friends = friendRepo.isFriend(ownerId, viewerId);
        if (!friends && story.getAllowedUserIds() != null && story.getAllowedUserIds().contains(viewerId)) {
            friends = true;
        }

        if (owner != null && owner.isPrivateProfile() && !friends) return false;

        if ("CLOSE_FRIENDS".equalsIgnoreCase(privacy)) {
            boolean closeFriend = friendRepo.isCloseFriend(ownerId, viewerId);
            if (!closeFriend && story.getAllowedUserIds() != null && story.getAllowedUserIds().contains(viewerId)) {
                closeFriend = true;
            }
            return friends && closeFriend;
        }
        if ("FRIENDS".equalsIgnoreCase(privacy)) return friends;
        if ("PUBLIC".equalsIgnoreCase(privacy)) return true;
        return false;
    }

    public boolean canViewStory(int viewerId, int ownerId) {
        for (Story story : getActiveStories()) {
            if (story.getUserId() == ownerId && canViewStory(viewerId, ownerId, story)) {
                return true;
            }
        }
        return false;
    }

    public void recordStoryView(int storyId, int userId) {
        android.os.Handler existingHandler = viewDelayHandlers.get(storyId);
        if (existingHandler != null) {
            existingHandler.removeCallbacksAndMessages(null);
        }

        android.os.Handler handler = new android.os.Handler(android.os.Looper.getMainLooper());
        viewDelayHandlers.put(storyId, handler);

        handler.postDelayed(() -> {
            Story story = storiesCache.get(storyId);
            if (story == null) {
                return;
            }
            if (!canViewStory(userId, story.getUserId(), story)) {
                return;
            }

            com.google.firebase.database.DatabaseReference ref = FirebaseHelper.getInstance().getRealtimeDb()
                    .getReference("stories")
                    .child(String.valueOf(storyId))
                    .child("views")
                    .child(String.valueOf(userId));

            ref.addListenerForSingleValueEvent(new com.google.firebase.database.ValueEventListener() {
                @Override
                public void onDataChange(@androidx.annotation.NonNull com.google.firebase.database.DataSnapshot snapshot) {
                    if (!snapshot.exists()) {
                        td.teladoum.baobab.models.StoryView storyView = new td.teladoum.baobab.models.StoryView(
                                userId,
                                System.currentTimeMillis()
                        );
                        ref.setValue(storyView);

                        Set<Integer> viewers = storyViewsMap.computeIfAbsent(storyId, k -> java.util.Collections.synchronizedSet(new HashSet<>()));
                        viewers.add(userId);

                        Map<String, td.teladoum.baobab.models.StoryView> detailsMap = storyViewDetailsMap.computeIfAbsent(storyId, k -> new ConcurrentHashMap<>());
                        detailsMap.put(String.valueOf(userId), storyView);

                        if (story != null) {
                            story.setViews(detailsMap);
                        }
                    }
                }

                @Override
                public void onCancelled(@androidx.annotation.NonNull com.google.firebase.database.DatabaseError error) {}
            });
        }, 2000); // 2 secondes de délai (style WhatsApp/Instagram)
    }

    public int getStoryViewsCount(int storyId) {
        Set<Integer> viewers = storyViewsMap.get(storyId);
        return viewers != null ? viewers.size() : 0;
    }

    public boolean addStoryComment(int storyId, int userId, String comment) {
        if (comment == null || comment.trim().isEmpty()) return false;
        FirebaseHelper.getInstance().syncStoryCommentToRealtimeDb(storyId, userId, comment.trim());
        return true;
    }

    public List<UserStoryGroup> getGroupedRecentStories(int currentUserId) {
        List<Story> allStories = getRecentStories();
        List<UserStoryGroup> groups = new ArrayList<>();

        for (Story story : allStories) {
            if (story == null) {
                continue;
            }
            if (!canViewStory(currentUserId, story.getUserId(), story)) {
                continue;
            }

            User user = userRepository.getUserById(story.getUserId());
            if (user != null) {
                if (user.getProfileImage() != null && !user.getProfileImage().trim().isEmpty()) {
                    story.setUserAvatar(user.getProfileImage());
                }
                if (user.getName() != null && !user.getName().trim().isEmpty()) {
                    story.setUserName(user.getName());
                }
            }

            UserStoryGroup existingGroup = null;
            for (UserStoryGroup group : groups) {
                if (group.getUserId() == story.getUserId()) {
                    existingGroup = group;
                    break;
                }
            }

            if (existingGroup != null) {
                existingGroup.getStories().add(story);
            } else {
                List<Story> userStories = new ArrayList<>();
                userStories.add(story);
                UserStoryGroup newGroup = new UserStoryGroup(
                        story.getUserId(),
                        story.getUserName(),
                        story.getUserAvatar(),
                        userStories
                );
                groups.add(newGroup);
            }
        }

        groups.sort((a, b) -> {
            boolean aMine = a.getUserId() == currentUserId;
            boolean bMine = b.getUserId() == currentUserId;
            if (aMine) return -1;
            if (bMine) return 1;
            return 0;
        });

        return groups;
    }

    public List<User> getStoryViewers(int storyId, UserRepository userRepository) {
        List<User> viewersList = new ArrayList<>();
        Set<Integer> viewerIds = storyViewsMap.get(storyId);
        if (viewerIds != null && userRepository != null) {
            for (int uId : viewerIds) {
                User u = userRepository.getUserById(uId);
                if (u != null) viewersList.add(u);
            }
        }
        return viewersList;
    }

    public void getStoryCommentsFromCloud(int storyId, java.util.function.Consumer<List<td.teladoum.baobab.models.StoryCommentItem>> callback) {
        try {
            FirebaseHelper.getInstance().getRealtimeDb()
                    .getReference("story_comments")
                    .child(String.valueOf(storyId))
                    .addListenerForSingleValueEvent(new com.google.firebase.database.ValueEventListener() {
                        @Override
                        public void onDataChange(@androidx.annotation.NonNull com.google.firebase.database.DataSnapshot snapshot) {
                            List<td.teladoum.baobab.models.StoryCommentItem> comments = new ArrayList<>();
                            for (com.google.firebase.database.DataSnapshot userSnap : snapshot.getChildren()) {
                                for (com.google.firebase.database.DataSnapshot commentSnap : userSnap.getChildren()) {
                                    String text = commentSnap.getValue(String.class);
                                    if (text != null) {
                                        td.teladoum.baobab.models.StoryCommentItem item = new td.teladoum.baobab.models.StoryCommentItem();
                                        item.comment = text;
                                        item.userId = 0;
                                        item.userName = "Utilisateur";
                                        comments.add(item);
                                    }
                                }
                            }
                            if (callback != null) callback.accept(comments);
                        }

                        @Override
                        public void onCancelled(@androidx.annotation.NonNull com.google.firebase.database.DatabaseError error) {
                            if (callback != null) callback.accept(new ArrayList<>());
                        }
                    });
        } catch (Exception e) {
            if (callback != null) callback.accept(new ArrayList<>());
        }
    }

    public void deleteStoryAtomically(
            String storyId,
            com.google.android.gms.tasks.OnCompleteListener<Void> listener
    ) {
        DatabaseReference rootRef =
                FirebaseHelper.getInstance().getRealtimeDb().getReference();

        Map<String, Object> updates = new java.util.HashMap<>();

        // suppression de la story
        updates.put(
                "stories/" + storyId,
                null
        );

        // suppression des archives et vues associées
        updates.put(
                "story_archives/" + storyId,
                null
        );
        updates.put(
                "story_views/" + storyId,
                null
        );

        collectHighlightRemovals(
                storyId,
                updates,
                () -> {
                    rootRef.updateChildren(updates)
                            .addOnCompleteListener(task -> {
                                try {
                                    int sId = Integer.parseInt(storyId);
                                    storiesCache.remove(sId);
                                    storyViewsMap.remove(sId);
                                    storyViewDetailsMap.remove(sId);
                                } catch (Exception ignored) {}
                                if (listener != null) {
                                    listener.onComplete(task);
                                }
                            });
                });
    }

    private void collectHighlightRemovals(
            String storyId,
            Map<String, Object> updates,
            Runnable onReady
    ) {
        FirebaseHelper.getInstance()
                .getRealtimeDb()
                .getReference("story_highlights")
                .get()
                .addOnSuccessListener(snapshot -> {
                    for (com.google.firebase.database.DataSnapshot highlight :
                            snapshot.getChildren()) {

                        String highlightId =
                                highlight.getKey();

                        com.google.firebase.database.DataSnapshot storiesNode =
                                highlight.child(
                                        "stories"
                                );

                        if (storiesNode.hasChild(
                                storyId
                        )) {
                            updates.put(
                                    "story_highlights/"
                                            + highlightId
                                            + "/stories/"
                                            + storyId,
                                    null
                            );
                        }
                    }
                    onReady.run();
                })
                .addOnFailureListener(e -> onReady.run());
    }
}
