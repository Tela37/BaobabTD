package td.teladoum.baobab.ui.notifications;

import android.app.Application;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.util.ArrayList;
import java.util.List;

import td.teladoum.baobab.models.AppNotification;
import td.teladoum.baobab.repositories.NotificationRepository;

/**
 * Source de donnees de l'ecran de notifications.
 * Compatible avec NotificationRepository.loadNotificationsFromCloud(userId, callback).
 */
public class NotificationViewModel extends AndroidViewModel {

    private static final String TAG = "NotificationViewModel";
    private final NotificationRepository notificationRepository;
    private final MutableLiveData<List<AppNotification>> notificationsLiveData =
            new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<Boolean> loadingLiveData = new MutableLiveData<>(false);
    private int currentUserId = -1;
    private boolean cleared = false;

    public NotificationViewModel(@NonNull Application application) {
        super(application);
        notificationRepository = new NotificationRepository(application);
    }

    public LiveData<List<AppNotification>> getNotificationsLiveData() {
        return notificationsLiveData;
    }

    public LiveData<Boolean> getLoadingLiveData() {
        return loadingLiveData;
    }

    /**
     * Affiche d'abord le cache, puis les donnees Firebase et leurs modifications.
     * Le callback du repository est appele a chaque changement distant.
     */
    public void loadNotifications(int userId) {
        if (cleared) return;

        if (userId <= 0) {
            if (currentUserId > 0) {
                notificationRepository.stopListening(currentUserId);
            }
            currentUserId = -1;
            notificationsLiveData.setValue(new ArrayList<>());
            loadingLiveData.setValue(false);
            Log.w(TAG, "Chargement ignore : identifiant utilisateur invalide");
            return;
        }

        if (currentUserId > 0 && currentUserId != userId) {
            notificationRepository.stopListening(currentUserId);
        }
        currentUserId = userId;

        // Copie distincte : ne pas exposer directement la liste du cache.
        notificationsLiveData.setValue(
                new ArrayList<>(notificationRepository.getNotificationsForUser(userId))
        );
        loadingLiveData.setValue(true);

        notificationRepository.loadNotificationsFromCloud(userId, () -> {
            if (cleared || currentUserId != userId) return;

            List<AppNotification> updated =
                    notificationRepository.getNotificationsForUser(userId);
            notificationsLiveData.postValue(new ArrayList<>(updated));
            loadingLiveData.postValue(false);
        });
    }

    /** Marque les notifications lues, sans creer un nouveau listener. */
    public void markAllAsRead(int userId) {
        if (cleared || userId <= 0) return;
        notificationRepository.markAllAsRead(userId);
        if (currentUserId == userId) {
            notificationsLiveData.setValue(
                    new ArrayList<>(notificationRepository.getNotificationsForUser(userId))
            );
        }
    }

    /** Detache les listeners Firebase quand le ViewModel est detruit. */
    @Override
    protected void onCleared() {
        cleared = true;
        notificationRepository.stopAllListening();
        super.onCleared();
    }
}
