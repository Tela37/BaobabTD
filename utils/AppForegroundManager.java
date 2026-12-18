package td.teladoum.baobab.utils;

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

public class AppForegroundManager implements Application.ActivityLifecycleCallbacks {

    private static int startedActivities = 0;
    private static boolean foreground = false;
    private static boolean changingConfiguration = false;

    @Override
    public void onActivityStarted(@NonNull Activity activity) {
        startedActivities++;
        if (startedActivities == 1 && !changingConfiguration) {
            foreground = true;
        }
    }

    @Override
    public void onActivityStopped(@NonNull Activity activity) {
        changingConfiguration = activity.isChangingConfigurations();
        startedActivities--;
        if (startedActivities == 0 && !changingConfiguration) {
            foreground = false;
        }
    }

    public static boolean isAppForeground() {
        return foreground;
    }

    public static boolean isChangingConfiguration() {
        return changingConfiguration;
    }

    @Override public void onActivityCreated(@NonNull Activity activity, @Nullable Bundle savedInstanceState) {}
    @Override public void onActivityResumed(@NonNull Activity activity) {}
    @Override public void onActivityPaused(@NonNull Activity activity) {}
    @Override public void onActivitySaveInstanceState(@NonNull Activity activity, @NonNull Bundle outState) {}
    @Override public void onActivityDestroyed(@NonNull Activity activity) {}
}
