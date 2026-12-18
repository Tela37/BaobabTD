package td.teladoum.baobab.workers;

import android.content.Context;
import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.google.firebase.crashlytics.FirebaseCrashlytics;

import td.teladoum.baobab.firebase.FirebaseHelper;
import td.teladoum.baobab.repositories.PostRepository;
import td.teladoum.baobab.repositories.UserRepository;
import td.teladoum.baobab.utils.SessionManager;

/**
 * 📚 [GUIDE PÉDAGOGIQUE - BaobabSyncWorker]
 * Un Worker WorkManager qui s'exécute en arrière-plan lorsque la connexion Internet est rétablie.
 * Il permet de synchroniser automatiquement les publications, le profil et les données locales
 * de l'utilisateur avec Firebase.
 */
public class BaobabSyncWorker extends Worker {

    private final Context context;

    public BaobabSyncWorker(@NonNull Context context, @NonNull WorkerParameters workerParams) {
        super(context, workerParams);
        this.context = context.getApplicationContext();
    }

    @NonNull
    @Override
    public Result doWork() {
        try {
            SessionManager sessionManager = new SessionManager(context);
            int userId = sessionManager.getUserId();
            if (userId <= 0) {
                return Result.success();
            }

            // Vérification réseau explicite
            if (!PostRepository.isNetworkAvailable(context)) {
                return Result.retry();
            }

            // Synchronisation de l'utilisateur connecté
            UserRepository userRepository = new UserRepository(context);
            td.teladoum.baobab.models.User user = userRepository.getUserById(userId);
            if (user != null) {
                FirebaseHelper.getInstance().syncUserProfileToFirestore(user);
                FirebaseHelper.getInstance().syncUserToRealtimeDb(user);
            } else {
                // Si l'utilisateur n'est pas encore en cache, on retente plus tard
                return Result.retry();
            }

            // Synchronisation légère des derniers posts en arrière-plan
            PostRepository.loadPostsPage(context, 10, null);

            return Result.success();
        } catch (Exception e) {
            android.util.Log.e("BaobabSyncWorker", "Background sync failed: " + e.getMessage(), e);
            FirebaseCrashlytics.getInstance().recordException(e);
            return Result.retry();
        }
    }
}
