package td.teladoum.baobab.utils;

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** Suit l'activite reprise au premier plan, sans retenir une Activity en memoire. */
public final class AppForegroundManager implements Application.ActivityLifecycleCallbacks {
    private static final Object LOCK = new Object();
    private static int startedActivities;
    private static volatile boolean foreground;
    private static volatile boolean changingConfiguration;
    private static volatile String resumedActivityName;
    private static volatile int resumedActivityIdentity;

    public static boolean isAppForeground() { return foreground; }
    public static boolean isChangingConfiguration() { return changingConfiguration; }
    @Nullable public static String getCurrentActivityName() {
        return foreground ? resumedActivityName : null;
    }
    public static boolean isMessageActivityVisible() { return isVisible("MessageActivity"); }
    public static boolean isChatActivityVisible() { return isVisible("ChatActivity"); }
    public static boolean isGroupChatActivityVisible() { return isVisible("GroupChatActivity"); }
    public static boolean isMessagingScreenVisible() {
        return isMessageActivityVisible() || isChatActivityVisible() || isGroupChatActivityVisible();
    }
    private static boolean isVisible(String name) {
        return foreground && name.equals(resumedActivityName);
    }
    @Override public void onActivityCreated(@NonNull Activity a, @Nullable Bundle b) {}
    @Override public void onActivityStarted(@NonNull Activity a) {
        synchronized (LOCK) {
            startedActivities++;
            foreground = true;
            changingConfiguration = false;
        }
    }
    @Override public void onActivityResumed(@NonNull Activity a) {
        synchronized (LOCK) {
            resumedActivityName = a.getClass().getSimpleName();
            resumedActivityIdentity = System.identityHashCode(a);
            foreground = true;
            changingConfiguration = false;
        }
    }
    @Override public void onActivityPaused(@NonNull Activity a) {
        synchronized (LOCK) {
            if (resumedActivityIdentity == System.identityHashCode(a)) {
                resumedActivityName = null;
                resumedActivityIdentity = 0;
            }
        }
    }
    @Override public void onActivityStopped(@NonNull Activity a) {
        synchronized (LOCK) {
            startedActivities = Math.max(0, startedActivities - 1);
            foreground = startedActivities > 0;
            changingConfiguration = a.isChangingConfigurations();
            if (resumedActivityIdentity == System.identityHashCode(a)) {
                resumedActivityName = null;
                resumedActivityIdentity = 0;
            }
        }
    }
    @Override public void onActivitySaveInstanceState(@NonNull Activity a,@NonNull Bundle b) {}
    @Override public void onActivityDestroyed(@NonNull Activity a) {}
}
