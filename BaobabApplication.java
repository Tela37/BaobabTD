package td.teladoum.baobab;

import android.app.Application;
import android.content.SharedPreferences;
import android.util.Log;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import com.google.firebase.crashlytics.FirebaseCrashlytics;
import com.google.firebase.database.FirebaseDatabase;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import dagger.hilt.android.HiltAndroidApp;
import td.teladoum.baobab.helpers.AnalyticsHelper;
import td.teladoum.baobab.helpers.PresenceManager;
import td.teladoum.baobab.models.User;
import td.teladoum.baobab.repositories.UserRepository;
import td.teladoum.baobab.utils.AppForegroundManager;
import td.teladoum.baobab.utils.SessionManager;

/**
 * Classe Application globale pour initialiser les préférences et services de l'application.
 */
@HiltAndroidApp
public class BaobabApplication extends Application {

    private static final String TAG = "BaobabApplication";
    private final ExecutorService executorService = Executors.newSingleThreadExecutor();

    private android.content.res.Resources mSafeResources;

    @Override
    public android.content.res.Resources getResources() {
        if (mSafeResources == null) {
            mSafeResources = new td.teladoum.baobab.utils.SafeResources(super.getResources());
        }
        return mSafeResources;
    }

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(td.teladoum.baobab.helpers.LocaleHelper.onAttach(base));
    }

    @Override
    public void onCreate() {
        super.onCreate();
        registerActivityLifecycleCallbacks(new AppForegroundManager());

        try {
            FirebaseDatabase.getInstance().setPersistenceEnabled(true);
            UserRepository userRepository = new UserRepository(this);
            userRepository.syncFounderIdFromCloud(null);
            userRepository.syncSuperAdminIdFromCloud(null);
        } catch (Exception e) {
            Log.e(TAG, "Failed to enable Firebase database persistence or sync founder/admin", e);
            FirebaseCrashlytics.getInstance().recordException(e);
        }

        try {
            long appID = BuildConfig.ZEGO_APP_ID;
            String appSign = BuildConfig.ZEGO_APP_SIGN;
            SessionManager sessionManager = new SessionManager(this);
            if (sessionManager.isLoggedIn()) {
                int uid = sessionManager.getUserId();
                if (uid > 0) {
                    String userId = String.valueOf(uid);
                    String userName = sessionManager.getName() != null && !sessionManager.getName().trim().isEmpty() ? sessionManager.getName() : "User " + userId;
                    com.zegocloud.uikit.prebuilt.call.ZegoUIKitPrebuiltCallService.init(
                            this, appID, appSign, userId, userName,
                            new com.zegocloud.uikit.prebuilt.call.invite.ZegoUIKitPrebuiltCallInvitationConfig()
                    );
                    if (com.zegocloud.uikit.ZegoUIKit.getLocalUser() != null) {
                        com.zegocloud.uikit.ZegoUIKit.getLocalUser().avatar = sessionManager.getProfileImage();
                    }
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Failed to initialize ZegoCloud", e);
            FirebaseCrashlytics.getInstance().recordException(e);
        }

        try {
            com.google.android.gms.ads.MobileAds.initialize(this, initializationStatus -> {});
        } catch (Exception e) {
            Log.e(TAG, "Failed to initialize AdMob", e);
            FirebaseCrashlytics.getInstance().recordException(e);
        }

        try {
            SharedPreferences prefs = getSharedPreferences("MessagesSession", MODE_PRIVATE);
            boolean darkMode = prefs.getBoolean("dark_mode", false);
            int targetMode = darkMode ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO;
            if (AppCompatDelegate.getDefaultNightMode() != targetMode) {
                AppCompatDelegate.setDefaultNightMode(targetMode);
            }
        } catch (Exception e) {
            Log.e(TAG, "Failed to initialize Dark Mode preference", e);
            FirebaseCrashlytics.getInstance().recordException(e);
        }

        try {
            PresenceManager.init(this);
            AnalyticsHelper.logAppOpen(this);

            // Enregistrement du Worker de synchronisation en arrière-plan (WorkManager)
            Constraints constraints = new Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build();
            PeriodicWorkRequest syncRequest = new PeriodicWorkRequest.Builder(
                    td.teladoum.baobab.workers.BaobabSyncWorker.class,
                    15, TimeUnit.MINUTES
            ).setConstraints(constraints).build();
            WorkManager.getInstance(this).enqueueUniquePeriodicWork(
                    "BaobabCloudSync",
                    ExistingPeriodicWorkPolicy.KEEP,
                    syncRequest
            );

            executorService.execute(() -> {
                try {
                    SessionManager sessionManager = new SessionManager(this);
                    if (sessionManager.isLoggedIn()) {
                        UserRepository userRepo = new UserRepository(this);
                        User currentUser = userRepo.getUserById(sessionManager.getUserId());
                        String email = currentUser != null && currentUser.getEmail() != null ? currentUser.getEmail() : sessionManager.getEmail();
                        AnalyticsHelper.setCrashlyticsUserContext(sessionManager.getUserId(), email);

                        td.teladoum.baobab.firebase.FirebaseHelper.getInstance().subscribeToFcmTopics();
                        com.google.firebase.messaging.FirebaseMessaging.getInstance().getToken()
                                .addOnCompleteListener(task -> {
                                    if (task.isSuccessful() && task.getResult() != null) {
                                        td.teladoum.baobab.firebase.FirebaseHelper.getInstance().syncFcmToken(sessionManager.getUserId(), task.getResult());
                                    }
                                });
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Background initialization task failed", e);
                    FirebaseCrashlytics.getInstance().recordException(e);
                }
            });
        } catch (Exception e) {
            Log.e(TAG, "Failed to initialize background services", e);
            FirebaseCrashlytics.getInstance().recordException(e);
        }
    }
}
