package td.teladoum.baobab.helpers;

import android.app.AlertDialog;
import android.content.Context;
import android.widget.Toast;

import com.google.firebase.auth.FirebaseUser;

import td.teladoum.baobab.R;
import td.teladoum.baobab.firebase.FirebaseDataSource;
import td.teladoum.baobab.models.User;
import td.teladoum.baobab.repositories.UserRepository;
import td.teladoum.baobab.utils.SessionManager;

public class SecurityVerificationHelper {

    /**
     * Vérifie si le compte utilisateur actuel a son e-mail et son téléphone vérifiés.
     * Si non vérifié, affiche une alerte explicative et retourne false.
     */
    public static boolean checkAccountVerified(Context context, Runnable onVerified) {
        if (context == null) return true;

        SessionManager sessionManager = new SessionManager(context);
        if (!sessionManager.isLoggedIn()) {
            Toast.makeText(context, context.getString(R.string.toast_login_required), Toast.LENGTH_SHORT).show();
            return false;
        }

        int userId = sessionManager.getUserId();
        UserRepository userRepo = new UserRepository(context);
        User user = userRepo.getUserById(userId);

        boolean isEmailVerified = false;
        boolean isPhoneVerified = false;

        FirebaseUser fbUser = FirebaseDataSource.getInstance().getCurrentUser();
        if (fbUser != null) {
            isEmailVerified = fbUser.isEmailVerified();
        }

        if (user != null) {
            if (user.getPhone() != null && !user.getPhone().trim().isEmpty()) {
                isPhoneVerified = true;
            }
        }

        // Si non vérifié, alerte de sécurité
        if (!isEmailVerified || !isPhoneVerified) {
            new AlertDialog.Builder(context)
                    .setTitle(context.getString(R.string.security_verification_title))
                    .setMessage(context.getString(R.string.security_verification_msg))
                    .setPositiveButton(context.getString(R.string.btn_verify), (dialog, which) -> {
                        Toast.makeText(context, context.getString(R.string.toast_verify_email_phone_settings), Toast.LENGTH_LONG).show();
                    })
                    .setNegativeButton(context.getString(R.string.cancel), null)
                    .show();
            return false;
        }

        if (onVerified != null) {
            onVerified.run();
        }
        return true;
    }
}
