package td.teladoum.baobab.repositories;

import android.content.Context;

import com.google.android.gms.tasks.OnCompleteListener;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseUser;

import td.teladoum.baobab.firebase.FirebaseHelper;
import td.teladoum.baobab.helpers.PresenceManager;
import td.teladoum.baobab.utils.SessionManager;

/**
 * Repository dédié à l'authentification des utilisateurs (Firebase Auth & Session Management).
 */
public class AuthRepository {

    private final FirebaseHelper firebaseHelper;
    private final Context context;

    public AuthRepository(Context context) {
        this.context = context != null ? context.getApplicationContext() : null;
        this.firebaseHelper = FirebaseHelper.getInstance();
    }

    /**
     * Retourne l'utilisateur Firebase actuellement authentifié.
     */
    public FirebaseUser getCurrentUser() {
        return firebaseHelper.getAuth().getCurrentUser();
    }

    /**
     * Vérifie si un utilisateur est actuellement connecté.
     */
    public boolean isUserLoggedIn() {
        return getCurrentUser() != null;
    }

    /**
     * Authentifie l'utilisateur avec son email et son mot de passe via Firebase Auth.
     */
    public void login(String email, String password, OnCompleteListener<AuthResult> listener) {
        if (listener == null) return;
        if (email == null || email.trim().isEmpty() || password == null || password.isEmpty()) {
            reportInvalidAuth(listener, "Identifiant et mot de passe obligatoires");
            return;
        }
        String identifier = email.trim();
        if (!identifier.contains("@")) {
            String cleanDigits = identifier.replaceAll("[^0-9]", "");
            if (cleanDigits.isEmpty() || !identifier.matches("[+0-9() .-]+")) {
                reportInvalidAuth(listener, "Numero de telephone invalide");
                return;
            }
            identifier = "phone_" + cleanDigits + "@baobabtd.app";
        }
        firebaseHelper.loginUser(identifier, password, listener);
    }

    /**
     * Crée un nouveau compte utilisateur avec email et mot de passe via Firebase Auth.
     */
    public void register(String email, String password, OnCompleteListener<AuthResult> listener) {
        if (listener == null) return;
        if (email == null || email.trim().isEmpty() || !email.trim().contains("@")
                || password == null || password.isEmpty()) {
            reportInvalidAuth(listener, "Adresse email et mot de passe valides obligatoires");
            return;
        }
        firebaseHelper.registerUser(email.trim(), password, listener);
    }

    private static void reportInvalidAuth(OnCompleteListener<AuthResult> listener, String reason) {
        listener.onComplete(Tasks.<AuthResult>forException(new IllegalArgumentException(reason)));
    }

    private static void reportInvalidVoid(OnCompleteListener<Void> listener, String reason) {
        if (listener != null) {
            listener.onComplete(Tasks.<Void>forException(new IllegalStateException(reason)));
        }
    }

    /**
     * Envoie un e-mail de vérification à l'utilisateur Firebase actuel.
     */
    public void sendEmailVerification(OnCompleteListener<Void> listener) {
        if (listener == null) return;
        FirebaseUser user = getCurrentUser();
        if (user != null) {
            user.sendEmailVerification().addOnCompleteListener(listener);
        } else {
            reportInvalidVoid(listener, "Aucun utilisateur Firebase connecte");
        }
    }

    /**
     * Recharge les données de l'utilisateur Firebase depuis le serveur.
     */
    public void reloadUser(OnCompleteListener<Void> listener) {
        if (listener == null) return;
        FirebaseUser user = getCurrentUser();
        if (user != null) {
            user.reload().addOnCompleteListener(listener);
        } else {
            reportInvalidVoid(listener, "Aucun utilisateur Firebase connecte");
        }
    }

    /**
     * Envoie un e-mail de réinitialisation de mot de passe à l'adresse spécifiée.
     */
    public void sendPasswordResetEmail(String email, OnCompleteListener<Void> listener) {
        if (listener == null) return;
        if (email == null || email.trim().isEmpty() || !email.trim().contains("@")) {
            reportInvalidVoid(listener, "Adresse email invalide");
            return;
        }
        firebaseHelper.getAuth().sendPasswordResetEmail(email.trim()).addOnCompleteListener(listener);
    }

    /**
     * Déconnecte l'utilisateur actuel de Firebase Auth.
     */
    public void signOut() {
        int userId = -1;
        if (context != null) {
            try {
                userId = new SessionManager(context).getUserId();
            } catch (RuntimeException ignored) { }
        }
        performLogoutCleanup(context, userId);
    }

    /**
     * Nettoie les sessions locales et distantes (tokens FCM, etc.) lors de la déconnexion.
     */
    public static void performLogoutCleanup(Context context, int userId) {
        // La methode doit egalement nettoyer Firebase lorsque context est absent.
        // L'etat local est nettoye meme si les appels reseau echouent.
        if (context != null && userId > 0) {
            try {
                PresenceManager.updatePresence(context, false);
            } catch (Exception ignored) {}
            try {
                new NotificationRepository(context).clearNotificationsForUser(userId);
            } catch (Exception ignored) {}
            try {
                FirebaseHelper.getInstance().clearFcmToken(userId);
            } catch (Exception ignored) {}
        }



        if (context != null) {
            try { new SessionManager(context).logout(); } catch (RuntimeException ignored) { }
        }
        try { ConversationRepository.clearCaches(); } catch (Exception ignored) {}
        try { MessageRepository.clearCaches(); } catch (Exception ignored) {}
        try { CommentRepository.clearCaches(); } catch (Exception ignored) {}
        try { FriendRepository.clearCaches(); } catch (Exception ignored) {}
        try { GroupRepository.clearCaches(); } catch (Exception ignored) {}
        try { MarketplaceRepository.clearCaches(); } catch (Exception ignored) {}
        try { NotificationRepository.clearCaches(); } catch (Exception ignored) {}
        try { PostRepository.clearCaches(); } catch (Exception ignored) {}
        try { StudyHelpRepository.clearCaches(); } catch (Exception ignored) {}
        try { UserRepository.clearCaches(); } catch (Exception ignored) {}

        try {
            com.google.firebase.messaging.FirebaseMessaging.getInstance().deleteToken();
        } catch (Exception ignored) {}
        try {
            FirebaseHelper.getInstance().getAuth().signOut();
        } catch (Exception ignored) {}
        try {
            com.facebook.login.LoginManager.getInstance().logOut();
        } catch (Exception ignored) {}
        if (context != null) try {
            com.google.android.gms.auth.api.signin.GoogleSignInOptions gso =
                    new com.google.android.gms.auth.api.signin.GoogleSignInOptions.Builder(
                            com.google.android.gms.auth.api.signin.GoogleSignInOptions.DEFAULT_SIGN_IN).build();
            com.google.android.gms.auth.api.signin.GoogleSignIn.getClient(context, gso).signOut();
        } catch (Exception ignored) {}
    }
}
