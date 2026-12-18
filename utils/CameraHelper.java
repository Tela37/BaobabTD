package td.teladoum.baobab.utils;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;

import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

/**
 * Utilitaire pour vérifier et demander automatiquement l'autorisation de la caméra
 * pour toutes les fonctionnalités nécessitant de prendre une photo ou filmer (KYC, Chat, Profil, etc.).
 */
public class CameraHelper {

    public static final int REQUEST_CAMERA_PERMISSION = 1002;

    /**
     * Vérifie si la permission de la caméra est accordée.
     * Si non, demande automatiquement l'autorisation à l'utilisateur.
     * @param activity L'activité en cours
     * @return true si la permission est déjà accordée, false si elle est en cours de demande.
     */
    public static boolean checkAndRequestCameraPermission(Activity activity) {
        if (activity == null) return false;

        if (ContextCompat.checkSelfPermission(activity, Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED) {

            // Demande automatique de l'autorisation
            ActivityCompat.requestPermissions(
                    activity,
                    new String[]{Manifest.permission.CAMERA},
                    REQUEST_CAMERA_PERMISSION
            );

            ToastUtils.showWarning(activity, "L'accès à la caméra est requis pour prendre des photos (KYC / Caméra). Veuillez autoriser l'accès.");
            return false;
        }
        return true;
    }

    /**
     * Gère le résultat de la demande de permission dans onRequestPermissionsResult de l'activité.
     */
    public static boolean onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults, Runnable onGranted) {
        if (requestCode == REQUEST_CAMERA_PERMISSION) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                if (onGranted != null) {
                    onGranted.run();
                }
                return true;
            }
        }
        return false;
    }
}
