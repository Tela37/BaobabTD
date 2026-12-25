package td.teladoum.baobab.viewmodels;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.util.ArrayList;
import java.util.List;

import td.teladoum.baobab.models.Post;
import td.teladoum.baobab.models.User;
import td.teladoum.baobab.models.UserStoryGroup;
import td.teladoum.baobab.repositories.NotificationRepository;
import td.teladoum.baobab.repositories.PostRepository;
import td.teladoum.baobab.repositories.StoryRepository;
import td.teladoum.baobab.repositories.SystemRepository;
import td.teladoum.baobab.repositories.UserRepository;

/**
 * ViewModel pour l'écran d'accueil (AcceuilActivity) suivant l'architecture MVVM.
 * Gère l'état UI réactif pour les publications, stories, notifications et annonces système.
 */
public class AcceuilViewModel extends AndroidViewModel {

    private final PostRepository postRepository;
    private final StoryRepository storyRepository;
    private final UserRepository userRepository;
    private final NotificationRepository notificationRepository;
    private final SystemRepository systemRepository;

    private final MutableLiveData<List<Post>> postsLiveData = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<List<UserStoryGroup>> storiesLiveData = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<UserStoryGroup> currentUserStoryGroupLiveData = new MutableLiveData<>();
    private final MutableLiveData<Integer> unreadNotificationsCountLiveData = new MutableLiveData<>(0);
    private final MutableLiveData<String> systemAnnouncementLiveData = new MutableLiveData<>();
    private final MutableLiveData<String> currentUserAvatarLiveData = new MutableLiveData<>();

    public AcceuilViewModel(@NonNull Application application) {
        super(application);
        this.postRepository = new PostRepository(application);
        this.storyRepository = new StoryRepository(application);
        this.userRepository = new UserRepository(application);
        this.notificationRepository = new NotificationRepository(application);
        this.systemRepository = new SystemRepository(application);
    }

    public LiveData<List<Post>> getPostsLiveData() {
        return postsLiveData;
    }

    public LiveData<List<UserStoryGroup>> getStoriesLiveData() {
        return storiesLiveData;
    }

    public LiveData<UserStoryGroup> getCurrentUserStoryGroupLiveData() {
        return currentUserStoryGroupLiveData;
    }

    public LiveData<Integer> getUnreadNotificationsCountLiveData() {
        return unreadNotificationsCountLiveData;
    }

    public LiveData<String> getSystemAnnouncementLiveData() {
        return systemAnnouncementLiveData;
    }

    public LiveData<String> getCurrentUserAvatarLiveData() {
        return currentUserAvatarLiveData;
    }

    public void loadFeed(int currentUserId) {
        loadPosts(currentUserId);
        loadStories(currentUserId);
        updateNotificationCount(currentUserId);
        loadUserAvatar(currentUserId);
        listenToSystemAnnouncements();

        notificationRepository.loadNotificationsFromCloud(currentUserId, () -> updateNotificationCount(currentUserId));
        td.teladoum.baobab.repositories.ConversationRepository convRepo = new td.teladoum.baobab.repositories.ConversationRepository(getApplication());
        convRepo.syncConversationsFromCloud(currentUserId, () -> updateNotificationCount(currentUserId));

        PostRepository.loadAllPostsFromCloud(getApplication(), () -> loadPosts(currentUserId));
        storyRepository.loadStoriesFromCloud(() -> loadStories(currentUserId));
        userRepository.syncAllUsersFromCloud(() -> loadStories(currentUserId));
    }

    public void loadPosts(int currentUserId) {
        List<Post> posts = postRepository.getAllPosts(currentUserId);
        postsLiveData.postValue(posts != null ? posts : new ArrayList<>());
    }

    public void loadStories(int currentUserId) {
        List<UserStoryGroup> allGroups = storyRepository.getGroupedRecentStories(currentUserId);
        List<UserStoryGroup> friendGroups = new ArrayList<>();
        UserStoryGroup ownGroup = null;

        if (allGroups != null) {
            for (UserStoryGroup group : allGroups) {
                if (group.getUserId() == currentUserId) {
                    ownGroup = group;
                } else {
                    friendGroups.add(group);
                }
            }
        }

        friendGroups.sort((a, b) -> {
            boolean aUnseen = storyRepository.userHasUnseenStory(a.getUserId(), currentUserId);
            boolean bUnseen = storyRepository.userHasUnseenStory(b.getUserId(), currentUserId);
            if (aUnseen == bUnseen) {
                return 0;
            }
            return aUnseen ? -1 : 1;
        });

        currentUserStoryGroupLiveData.postValue(ownGroup);
        storiesLiveData.postValue(friendGroups);
    }

    public void updateNotificationCount(int currentUserId) {
        if (currentUserId <= 0) return;
        int count = notificationRepository.getUnreadCount(currentUserId);
        unreadNotificationsCountLiveData.postValue(count);
    }

    public void loadUserAvatar(int currentUserId) {
        if (currentUserId <= 0) return;
        User user = userRepository.getUserById(currentUserId);
        if (user != null && user.getProfileImage() != null) {
            currentUserAvatarLiveData.postValue(user.getProfileImage());
        }
    }

    public void listenToSystemAnnouncements() {
        systemRepository.listenToAppAnnouncement((text, active) -> {
            if (active && text != null && !text.trim().isEmpty()) {
                systemAnnouncementLiveData.postValue(text.trim());
            } else {
                systemAnnouncementLiveData.postValue(null);
            }
        });
    }

    private final MutableLiveData<Boolean> postPublishLoadingLiveData = new MutableLiveData<>(false);
    private final MutableLiveData<PostPublishResult> postPublishResultLiveData = new MutableLiveData<>();

    public static class PostPublishResult {
        public final boolean success;
        public final boolean isOffline;
        public final String errorMessage;

        public PostPublishResult(boolean success, boolean isOffline, String errorMessage) {
            this.success = success;
            this.isOffline = isOffline;
            this.errorMessage = errorMessage;
        }
    }

    public LiveData<Boolean> getPostPublishLoadingLiveData() {
        return postPublishLoadingLiveData;
    }

    public LiveData<PostPublishResult> getPostPublishResultLiveData() {
        return postPublishResultLiveData;
    }

    public void toggleLikePost(int postId, int currentUserId) {
        postRepository.toggleLikePost(postId, currentUserId);
        loadPosts(currentUserId);
    }

    public void setPostReaction(int postId, int currentUserId, String reactionType) {
        postRepository.setPostReaction(postId, currentUserId, reactionType);
        loadPosts(currentUserId);
    }

    public boolean publishPost(int userId, String content, String imagePath, String videoPath, boolean isSensitive) {
        boolean success = postRepository.createPost(userId, content, imagePath, videoPath, isSensitive);
        if (success) {
            loadPosts(userId);
        }
        return success;
    }

    private String uploadVideoToFirebaseStorage(android.net.Uri videoUri) {
        if (videoUri == null) return null;
        try {
            com.google.firebase.storage.StorageReference storageRef = com.google.firebase.storage.FirebaseStorage.getInstance().getReference()
                    .child("post_videos/video_" + System.currentTimeMillis() + "_" + java.util.UUID.randomUUID().toString() + ".mp4");
            
            com.google.android.gms.tasks.Task<com.google.firebase.storage.UploadTask.TaskSnapshot> uploadTask = storageRef.putFile(videoUri);
            com.google.android.gms.tasks.Tasks.await(uploadTask);
            
            com.google.android.gms.tasks.Task<android.net.Uri> urlTask = storageRef.getDownloadUrl();
            android.net.Uri downloadUri = com.google.android.gms.tasks.Tasks.await(urlTask);
            return downloadUri != null ? downloadUri.toString() : null;
        } catch (Exception e) {
            android.util.Log.e("AcceuilViewModel", "Failed to upload video to Firebase Storage", e);
            return null;
        }
    }

    public void publishNewPost(int userId, String content, List<android.net.Uri> imageUris, android.net.Uri singleImageUri, android.net.Uri videoUri, boolean isSensitive) {
        postPublishLoadingLiveData.postValue(true);

        new Thread(() -> {
            String videoPath = null;
            if (videoUri != null) {
                if (PostRepository.isNetworkAvailable(getApplication())) {
                    videoPath = uploadVideoToFirebaseStorage(videoUri);
                }
                if (videoPath == null) {
                    videoPath = td.teladoum.baobab.utils.ImageUtils.saveVideoToInternalStorage(getApplication(), videoUri);
                }
            }

            String imagePath = null;
            if (imageUris != null && !imageUris.isEmpty()) {
                StringBuilder base64Builder = new StringBuilder();
                for (android.net.Uri uri : imageUris) {
                    String base64 = td.teladoum.baobab.utils.ImageUtils.uriToBase64(getApplication(), uri);
                    if (base64 != null && !base64.trim().isEmpty()) {
                        if (base64Builder.length() > 0) base64Builder.append("||");
                        base64Builder.append(base64);
                    }
                }
                imagePath = base64Builder.toString();
            } else if (singleImageUri != null) {
                String base64Image = td.teladoum.baobab.utils.ImageUtils.uriToBase64(getApplication(), singleImageUri);
                if (base64Image != null && !base64Image.trim().isEmpty()) {
                    imagePath = base64Image;
                } else {
                    imagePath = td.teladoum.baobab.utils.ImageUtils.saveImageToInternalStorage(getApplication(), singleImageUri);
                }
            }

            boolean success = postRepository.createPost(userId, content, imagePath, videoPath, isSensitive);
            boolean isOffline = !PostRepository.isNetworkAvailable(getApplication());

            postPublishLoadingLiveData.postValue(false);
            if (success) {
                loadPosts(userId);
                postPublishResultLiveData.postValue(new PostPublishResult(true, isOffline, null));
            } else {
                postPublishResultLiveData.postValue(new PostPublishResult(false, false, "Erreur lors de la publication"));
            }
        }).start();
    }
}
