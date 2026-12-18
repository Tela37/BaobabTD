package td.teladoum.baobab.utils;

import android.content.Context;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;

public class NotificationSoundManager {

    public static void playMessageSound(Context context) {
        try {
            Uri notificationUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
            if (notificationUri != null) {
                Ringtone ringtone = RingtoneManager.getRingtone(context, notificationUri);
                if (ringtone != null) {
                    ringtone.play();
                }
            }
        } catch (Exception ignored) {
        }
    }
}
