package td.teladoum.baobab.firebase;

import android.util.Log;

import com.google.android.gms.tasks.OnCompleteListener;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.messaging.FirebaseMessaging;

import java.util.HashMap;
import java.util.Map;

import td.teladoum.baobab.models.User;

/**
 * Couche unique centralisée (FirebaseDataSource) pour :
 * 1. Authentication (FirebaseAuth)
 * 2. Firestore (FirebaseFirestore)
 * 3. Realtime Database (FirebaseDatabase)
 * 4. FCM (FirebaseMessaging)
 */
public class FirebaseDataSource {

    private static final String TAG = "FirebaseDataSource";
    private static volatile FirebaseDataSource instance;

    private final FirebaseAuth auth;
    private final FirebaseFirestore firestore;
    private final FirebaseDatabase realtimeDb;
    private final FirebaseMessaging messaging;

    /**
     * Constructeur privé du Singleton FirebaseDataSource.
     */
    private FirebaseDataSource() {
        this.auth = FirebaseAuth.getInstance();
        this.firestore = FirebaseFirestore.getInstance();
        this.realtimeDb = FirebaseDatabase.getInstance();
        this.messaging = FirebaseMessaging.getInstance();
        try {
            realtimeDb.setPersistenceEnabled(true);
        } catch (Exception ignored) {}
    }

    /**
     * Retourne l'instance unique (Singleton) de FirebaseDataSource.
     */
    public static synchronized FirebaseDataSource getInstance() {
        if (instance == null) {
            instance = new FirebaseDataSource();
        }
        return instance;
    }

    // --- 1. Authentication ---

    /**
     * Retourne l'instance de FirebaseAuth.
     */
    public FirebaseAuth getAuth() {
        return auth;
    }

    /**
     * Retourne l'utilisateur actuellement connecté dans Firebase Auth.
     */
    public FirebaseUser getCurrentUser() {
        return auth.getCurrentUser();
    }

    /**
     * Connecte un utilisateur avec son email et mot de passe via Firebase Auth.
     */
    public void loginUser(String email, String password, OnCompleteListener<AuthResult> listener) {
        if (email == null || password == null) return;
        auth.signInWithEmailAndPassword(email, password).addOnCompleteListener(listener);
    }

    /**
     * Enregistre un nouvel utilisateur avec son email et mot de passe via Firebase Auth.
     */
    public void registerUser(String email, String password, OnCompleteListener<AuthResult> listener) {
        if (email == null || password == null) return;
        auth.createUserWithEmailAndPassword(email, password).addOnCompleteListener(listener);
    }

    /**
     * Déconnecte l'utilisateur actuel de Firebase Auth.
     */
    public void signOut() {
        try {
            auth.signOut();
        } catch (Exception ignored) {}
    }

    // --- 2. Firestore ---

    /**
     * Retourne l'instance de FirebaseFirestore.
     */
    public FirebaseFirestore getFirestore() {
        return firestore;
    }

    /**
     * Synchronise le profil utilisateur dans Cloud Firestore.
     */
    public void syncUserProfileToFirestore(User user) {
        if (user == null || user.getId() <= 0) return;
        Map<String, Object> map = new HashMap<>();
        map.put("id", user.getId());
        map.put("name", user.getName());
        map.put("first_name", user.getFirstName());
        map.put("last_name", user.getLastName());
        map.put("email", user.getEmail());
        map.put("phone", user.getPhone());
        map.put("dob", user.getDob());
        map.put("neighborhood", user.getNeighborhood());
        map.put("city", user.getCity());
        map.put("country", user.getCountry());
        map.put("profile_image", user.getProfileImage());
        map.put("profession", user.getProfession());
        map.put("relationship_status", user.getRelationshipStatus());
        map.put("gender", user.getGender());
        map.put("bio", user.getBio());
        map.put("is_admin", user.isAdmin());
        map.put("is_super_admin", user.isSuperAdmin());
        map.put("is_verified", user.isVerified());
        map.put("is_fondateur", user.isFondateur());
        map.put("firebaseUid", user.getFirebaseUid());

        firestore.collection("users").document(String.valueOf(user.getId())).set(map)
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful() && task.getException() != null) {
                        Log.e(TAG, "Firestore user sync failed: " + task.getException().getMessage());
                    }
                });
    }

    /**
     * Enregistre un badge de récompense utilisateur dans Firestore.
     */
    public void saveRewardBadgeToFirestore(int userId, int activeBadges, long timestamp) {
        Map<String, Object> map = new HashMap<>();
        map.put("userId", userId);
        map.put("activeBadges", activeBadges);
        map.put("timestamp", timestamp);
        firestore.collection("rewards").document(userId + "_" + timestamp).set(map);
    }

    // --- 3. Realtime Database ---

    /**
     * Retourne l'instance de FirebaseDatabase (Realtime Database).
     */
    public FirebaseDatabase getRealtimeDb() {
        return realtimeDb;
    }

    // --- 4. FCM (Firebase Cloud Messaging) ---

    /**
     * Retourne l'instance de FirebaseMessaging.
     */
    public FirebaseMessaging getMessaging() {
        return messaging;
    }

    /**
     * Synchronise le jeton FCM de l'appareil pour les notifications push.
     */
    public void syncFcmToken(int userId, String token) {
        if (userId <= 0 || token == null || token.isEmpty()) return;
        try {
            realtimeDb.getReference("users").child(String.valueOf(userId)).child("fcmToken").setValue(token);
            Map<String, Object> map = new HashMap<>();
            map.put("fcmToken", token);
            firestore.collection("users").document(String.valueOf(userId)).set(map, com.google.firebase.firestore.SetOptions.merge());
        } catch (Exception ignored) {}
    }

    /**
     * Abonne l'appareil aux topics de notification Firebase Cloud Messaging.
     */
    public void subscribeToFcmTopics() {
        try {
            messaging.subscribeToTopic("announcements");
            messaging.subscribeToTopic("updates");
        } catch (Exception ignored) {}
    }
}
