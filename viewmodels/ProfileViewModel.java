package td.teladoum.baobab.viewmodels;

import android.app.Application;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import td.teladoum.baobab.models.Post;
import td.teladoum.baobab.models.User;
import td.teladoum.baobab.repositories.FriendRepository;
import td.teladoum.baobab.repositories.PostRepository;
import td.teladoum.baobab.repositories.UserRepository;

/**
 * Profil utilisateur. Affiche d'abord le cache, puis les donnees synchronisees.
 * Les callbacks tardifs ne doivent jamais remplacer un autre profil ouvert.
 * Les callbacks Firebase disponibles n'indiquent pas tous les echecs distants.
 */
public class ProfileViewModel extends AndroidViewModel {

    private static final String TAG = "ProfileViewModel";
    private static final long SYNC_TIMEOUT_MS = 15000L;

    private final UserRepository userRepository;
    private final PostRepository postRepository;
    private final FriendRepository friendRepository;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private final MutableLiveData<User> userLiveData = new MutableLiveData<>();
    private final MutableLiveData<List<Post>> userPostsLiveData =
            new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<Integer> friendsCountLiveData =
            new MutableLiveData<>(0);
    private final MutableLiveData<Integer> postsCountLiveData =
            new MutableLiveData<>(0);
    private final MutableLiveData<Boolean> loadingLiveData =
            new MutableLiveData<>(false);
    private final MutableLiveData<String> errorLiveData = new MutableLiveData<>();

    private int generation = 0;
    private int currentProfileId = -1;
    private int currentViewerId = -1;
    private Runnable timeoutRunnable;
    private boolean cleared;

    public ProfileViewModel(@NonNull Application application) {
        super(application);
        userRepository = new UserRepository(application);
        postRepository = new PostRepository(application);
        friendRepository = new FriendRepository(application);
    }

    public LiveData<User> getUserLiveData() { return userLiveData; }
    public LiveData<List<Post>> getUserPostsLiveData() { return userPostsLiveData; }
    public LiveData<Integer> getFriendsCountLiveData() { return friendsCountLiveData; }
    public LiveData<Integer> getPostsCountLiveData() { return postsCountLiveData; }
    public LiveData<Boolean> getLoadingLiveData() { return loadingLiveData; }
    public LiveData<String> getErrorLiveData() { return errorLiveData; }

    public void loadProfile(int userId, int currentUserId) {
        mainHandler.post(() -> beginLoad(userId, currentUserId));
    }

    public void loadUserProfile(int userId, int currentUserId) {
        loadProfile(userId, currentUserId);
    }

    public void refreshProfile(int userId, int currentUserId) {
        loadProfile(userId, currentUserId);
    }

    /** Rafraichit le dernier profil demande. */
    public void refreshProfile() {
        mainHandler.post(() -> {
            if (currentProfileId > 0) beginLoad(currentProfileId, currentViewerId);
        });
    }

    private void beginLoad(int userId, int viewerId) {
        if (cleared) return;
        final int request = ++generation;
        currentProfileId = userId;
        currentViewerId = viewerId;
        cancelTimeout();
        errorLiveData.setValue(null);
        userLiveData.setValue(null);
        userPostsLiveData.setValue(new ArrayList<>());
        friendsCountLiveData.setValue(0);
        loadingLiveData.setValue(false);

        if (userId <= 0) {
            errorLiveData.setValue("Identifiant du profil invalide.");
            return;
        }

        // Premier affichage local, sans attendre Firebase.
        publishCache(request, userId, viewerId);
        loadingLiveData.setValue(true);

        final AtomicBoolean finished = new AtomicBoolean(false);
        timeoutRunnable = () -> {
            if (!isCurrent(request) || !finished.compareAndSet(false, true)) return;
            publishCache(request, userId, viewerId);
            loadingLiveData.setValue(false);
            errorLiveData.setValue("Synchronisation non confirmée. Données du cache affichées.");
        };
        mainHandler.postDelayed(timeoutRunnable, SYNC_TIMEOUT_MS);

        try {
            // UserRepository rassemble Firestore et Realtime Database avant onComplete.
            userRepository.syncAllUsersFromCloud(() -> mainHandler.post(() -> {
                if (!isCurrent(request) || finished.get()) return;
                publishCache(request, userId, viewerId);
                startPostsAndFriendsSync(request, userId, viewerId, finished);
            }));
        } catch (Exception e) {
            failLoad(request, finished, "Impossible de lancer la synchronisation.", e);
        }
    }

    private void startPostsAndFriendsSync(int request, int userId, int viewerId,
                                          AtomicBoolean finished) {
        final AtomicBoolean postsDone = new AtomicBoolean(false);
        final AtomicBoolean friendsDone = new AtomicBoolean(false);

        Runnable maybeComplete = () -> mainHandler.post(() -> {
            if (!isCurrent(request) || finished.get()) return;
            if (postsDone.get() && friendsDone.get() && finished.compareAndSet(false, true)) {
                cancelTimeout();
                publishCache(request, userId, viewerId);
                loadingLiveData.setValue(false);
            }
        });

        try {
            // Cette API installe un listener persistant. Ignorer ses callbacks suivants.
            PostRepository.loadAllPostsFromCloud(getApplication(), () -> {
                if (postsDone.compareAndSet(false, true)) maybeComplete.run();
            });
        } catch (Exception e) {
            Log.e(TAG, "Chargement des publications", e);
            postsDone.set(true);
            maybeComplete.run();
        }

        try {
            FriendRepository.syncFriendDataFromCloud(() -> {
                if (friendsDone.compareAndSet(false, true)) maybeComplete.run();
            });
        } catch (Exception e) {
            Log.e(TAG, "Chargement des relations", e);
            friendsDone.set(true);
            maybeComplete.run();
        }
    }

    private void publishCache(int request, int userId, int viewerId) {
        if (!isCurrent(request)) return;
        try {
            User user = userRepository.getUserById(userId);
            List<Post> posts = postRepository.getPostsByUserId(userId, viewerId);
            int friendCount = friendRepository.getFriendIds(userId).size();
            userLiveData.setValue(user);
            userPostsLiveData.setValue(posts == null ? new ArrayList<>() : new ArrayList<>(posts));
            postsCountLiveData.setValue(posts == null ? 0 : posts.size());
            friendsCountLiveData.setValue(Math.max(0, friendCount));
        } catch (Exception e) {
            Log.e(TAG, "Lecture du cache de profil", e);
            errorLiveData.setValue("Impossible de lire les données du profil.");
        }
    }

    private void failLoad(int request, AtomicBoolean finished, String message, Exception e) {
        Log.e(TAG, message, e);
        mainHandler.post(() -> {
            if (!isCurrent(request) || !finished.compareAndSet(false, true)) return;
            cancelTimeout();
            loadingLiveData.setValue(false);
            errorLiveData.setValue(message);
        });
    }

    private boolean isCurrent(int request) {
        return !cleared && request == generation;
    }

    private void cancelTimeout() {
        if (timeoutRunnable != null) {
            mainHandler.removeCallbacks(timeoutRunnable);
            timeoutRunnable = null;
        }
    }

    @Override
    protected void onCleared() {
        cleared = true;
        ++generation;
        cancelTimeout();
        super.onCleared();
    }
}
