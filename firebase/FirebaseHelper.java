package td.teladoum.baobab.firebase;

import androidx.annotation.NonNull;

import com.google.android.gms.tasks.OnCompleteListener;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.android.gms.tasks.OnFailureListener;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.firestore.EventListener;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QuerySnapshot;

import java.util.HashMap;
import java.util.Map;

import td.teladoum.baobab.models.AppNotification;
import td.teladoum.baobab.models.Comment;
import td.teladoum.baobab.models.Conversation;
import td.teladoum.baobab.models.Group;
import td.teladoum.baobab.models.GroupMessage;
import td.teladoum.baobab.models.Message;
import td.teladoum.baobab.models.Post;
import td.teladoum.baobab.models.Story;
import td.teladoum.baobab.models.User;
import td.teladoum.baobab.repositories.UserRepository;

/**
 * 📚 [GUIDE PÉDAGOGIQUE - FirebaseHelper]
 * Cette classe centralise toutes les interactions avec les services Firebase :
 * 1. FirebaseAuth : Gestion de la connexion, inscription et authentification des utilisateurs.
 * 2. Cloud Firestore : Stockage sécurisé des profils utilisateurs et données d'administration.
 * 3. Realtime Database : Stockage en temps réel des publications (posts), messages, stories, groupes et notifications.
 */
public class FirebaseHelper {

    // Instance unique (Design Pattern Singleton) pour éviter les connexions multiples redondantes
    private static FirebaseHelper instance;
    private final FirebaseAuth auth;
    private final FirebaseFirestore firestore;
    private final FirebaseDatabase realtimeDb;

    /**
     * Constructeur privé (Singleton) : initialise les instances de Firebase et active la persistance hors-ligne.
     */
    private FirebaseHelper() {
        auth = FirebaseAuth.getInstance();
        firestore = FirebaseFirestore.getInstance();
        realtimeDb = FirebaseDatabase.getInstance();
        try {
            // La persistance doit normalement etre configuree avant toute utilisation RTDB.
            realtimeDb.setPersistenceEnabled(true);
        } catch (Exception error) {
            android.util.Log.w("FirebaseHelper",
                    "Persistance RTDB non activee (peut deja etre configuree)", error);
        }
        try {
            realtimeDb.getReference("conversations").keepSynced(true);
            realtimeDb.getReference("messages").keepSynced(true);
        } catch (Exception error) {
            android.util.Log.e("FirebaseHelper", "Echec de keepSynced", error);
        }
    }

    /**
     * Récupère l'instance unique de FirebaseHelper de manière thread-safe.
     */
    /**
     * Retourne l'instance unique (Singleton) de FirebaseHelper.
     */
    public static synchronized FirebaseHelper getInstance() {
        if (instance == null) {
            instance = new FirebaseHelper();
        }
        return instance;
    }

    /**
     * Retourne l'instance de FirebaseAuth.
     */
    public FirebaseAuth getAuth() {
        return auth;
    }

    /**
     * Retourne l'instance de FirebaseFirestore.
     */
    public FirebaseFirestore getFirestore() {
        return firestore;
    }

    /**
     * Retourne l'instance de FirebaseDatabase.
     */
    public FirebaseDatabase getRealtimeDb() {
        return realtimeDb;
    }

    /**
     * Connexion d'un utilisateur avec son email et son mot de passe via Firebase Auth.
     */
    /**
     * Connecte un utilisateur via Firebase Auth.
     */
    public void loginUser(String email, String password, OnCompleteListener<AuthResult> listener) {
        if (listener == null) return;
        if (email == null || email.trim().isEmpty() || password == null || password.isEmpty()) {
            listener.onComplete(Tasks.forException(new IllegalArgumentException("Identifiants requis")));
            return;
        }
        auth.signInWithEmailAndPassword(email.trim(), password).addOnCompleteListener(listener);
    }

    /**
     * Inscription d'un nouvel utilisateur avec email et mot de passe via Firebase Auth.
     */
    /**
     * Enregistre un utilisateur via Firebase Auth.
     */
    public void registerUser(String email, String password, OnCompleteListener<AuthResult> listener) {
        if (listener == null) return;
        if (email == null || email.trim().isEmpty() || password == null || password.isEmpty()) {
            listener.onComplete(Tasks.forException(new IllegalArgumentException("Identifiants requis")));
            return;
        }
        auth.createUserWithEmailAndPassword(email.trim(), password).addOnCompleteListener(listener);
    }

    /**
     * Écoute en temps réel les messages d'une conversation spécifique sur Firestore.
     */
    /**
     * Écoute les messages d'une conversation en temps réel depuis Firestore.
     */
    public ListenerRegistration listenToMessages(int conversationId, EventListener<QuerySnapshot> listener) {
        return firestore.collection("conversations")
                .document(String.valueOf(conversationId))
                .collection("messages")
                .orderBy("createdAt")
                .addSnapshotListener(listener);
    }

    /**
     * Enregistre un badge de récompense utilisateur dans Firestore.
     */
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

    /**
     * Synchronise le jeton FCM (Cloud Messaging) pour les notifications push.
     */
    /**
     * Synchronise le jeton FCM de l'utilisateur.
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
     * Supprime le jeton FCM lors de la déconnexion.
     */
    /**
     * Supprime le jeton FCM de l'utilisateur.
     */
    public void clearFcmToken(int userId) {
        if (userId <= 0) return;

        try {
            realtimeDb.getReference("users").child(String.valueOf(userId)).child("fcmToken").removeValue();
            Map<String, Object> map = new HashMap<>();
            map.put("fcmToken", null);
            firestore.collection("users").document(String.valueOf(userId)).set(map, com.google.firebase.firestore.SetOptions.merge());
        } catch (Exception ignored) {}
    }

    /**
     * Abonne l'appareil aux sujets de notification globaux (annonces et mises à jour).
     */
    /**
     * Abonne l'appareil aux topics de notification FCM.
     */
    public void subscribeToFcmTopics() {
        try {
            com.google.firebase.messaging.FirebaseMessaging.getInstance().subscribeToTopic("announcements");
            com.google.firebase.messaging.FirebaseMessaging.getInstance().subscribeToTopic("updates");
        } catch (Exception ignored) {}
    }

    // =========================================================================
    // --- COMPTES UTILISATEURS (Synchronisation Firestore + Realtime DB) ---
    // =========================================================================

    /**
     * [MÉTHODE CLÉ - MAP UTILISATEUR]
     * Crée une Map universelle contenant toutes les informations d'un utilisateur.
     * Fournit à la fois les formats snake_case (`is_admin`, `is_super_admin`, `is_verified`, `is_fondateur`)
     * et les formats courts (`admin`, `superAdmin`, `verified`, `fondateur`) pour assurer
     * une compatibilité à 100% entre Firestore et Realtime Database, quelles que soient les requêtes.
     */
    private Map<String, Object> createUserMap(User user) {
        Map<String, Object> map = new HashMap<>();
        if (user == null) return map;
        map.put("id", user.getId());
        putIfNotNull(map, "name", user.getName());
        putIfNotNull(map, "first_name", user.getFirstName());
        putIfNotNull(map, "last_name", user.getLastName());
        putIfNotNull(map, "email", user.getEmail());
        putIfNotNull(map, "phone", user.getPhone());
        putIfNotNull(map, "dob", user.getDob());
        putIfNotNull(map, "neighborhood", user.getNeighborhood());
        putIfNotNull(map, "city", user.getCity());
        putIfNotNull(map, "country", user.getCountry());
        putIfNotNull(map, "profile_image", user.getProfileImage());
        putIfNotNull(map, "profession", user.getProfession());
        putIfNotNull(map, "relationship_status", user.getRelationshipStatus());
        putIfNotNull(map, "gender", user.getGender());
        putIfNotNull(map, "bio", user.getBio());

        // Récupération des rôles et statuts
        boolean isAdmin = user.isAdmin();
        boolean isSuperAdmin = user.isSuperAdmin();
        boolean isVerified = user.isVerified();
        boolean isFondateur = user.isFondateur();

        // Double formatage pour éviter toute divergence de clés entre les bases de données
        map.put("admin", isAdmin);
        map.put("is_admin", isAdmin);

        map.put("superAdmin", isSuperAdmin);
        map.put("is_super_admin", isSuperAdmin);

        map.put("verified", isVerified);
        map.put("is_verified", isVerified);

        map.put("fondateur", isFondateur);
        map.put("is_fondateur", isFondateur);

        putIfNotNull(map, "firebaseUid", user.getFirebaseUid());
        return map;
    }

    /** Evite d'effacer un champ distant lorsqu'un User partiel contient null. */
    private static void putIfNotNull(Map<String, Object> map, String field, Object value) {
        if (value != null) map.put(field, value);
    }

    /**
     * Ecrit les memes donnees dans Firestore puis Realtime Database.
     * Un succes signifie que les deux Tasks ont reussi. Il ne s'agit pas
     * d'une transaction atomique entre les deux bases : un echec RTDB peut
     * laisser l'ecriture Firestore deja appliquee.
     *
     * Les autorisations et roles doivent etre controles par les regles Firebase.
     */
    public Task<Void> syncUserProfileToBothDatabases(User user) {
        if (user == null || user.getId() <= 0) {
            return Tasks.forException(new IllegalArgumentException("Utilisateur ou ID invalide"));
        }
        final Map<String, Object> map = createUserMap(user);
        final String id = String.valueOf(user.getId());
        try {
            return firestore.collection("users").document(id)
                    .set(map, com.google.firebase.firestore.SetOptions.merge())
                    .onSuccessTask(ignored -> realtimeDb.getReference("users")
                            .child(id).updateChildren(map));
        } catch (Exception e) {
            return Tasks.forException(e);
        }
    }

    /**
     * Synchronise le profil utilisateur dans Cloud Firestore.
     */
    /**
     * Synchronise le profil utilisateur dans Firestore.
     */
    public void syncUserProfileToFirestore(User user) {
        if (user == null || user.getId() <= 0) return;
        Map<String, Object> map = createUserMap(user);

        firestore.collection("users").document(String.valueOf(user.getId())).set(map, com.google.firebase.firestore.SetOptions.merge())
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful() && task.getException() != null) {
                        android.util.Log.e("FirebaseHelper", "Firestore user sync failed: " + task.getException().getMessage());
                    }
                });
    }

    /**
     * Synchronise le profil utilisateur dans Realtime Database.
     */
    /**
     * Synchronise les données utilisateur dans Realtime Database.
     */
    public void syncUserToRealtimeDb(User user) {
        if (user == null || user.getId() <= 0) return;
        Map<String, Object> map = createUserMap(user);

        DatabaseReference ref = realtimeDb.getReference("users").child(String.valueOf(user.getId()));
        ref.updateChildren(map).addOnCompleteListener(task -> {
            if (!task.isSuccessful() && task.getException() != null) {
                android.util.Log.e("FirebaseHelper", "RealtimeDB user sync failed: " + task.getException().getMessage());
            }
        });
    }

    /**
     * Synchronise l'utilisateur sur Firestore et Realtime DB avec écouteurs de succès/échec (utilisé lors de l'inscription).
     */
    public void syncUserToRealtimeDbWithListener(
            User user, OnSuccessListener<Void> onSuccess, OnFailureListener onFailure) {
        Task<Void> task = syncUserProfileToBothDatabases(user);
        task.addOnSuccessListener(ignored -> {
            if (onSuccess != null) onSuccess.onSuccess(null);
        }).addOnFailureListener(error -> {
            android.util.Log.e("FirebaseHelper", "Synchronisation utilisateur echouee", error);
            if (onFailure != null) onFailure.onFailure(error);
        });
    }

    /**
     * Supprime toutes les données cloud d'un utilisateur (Firestore et Realtime DB).
     */
    public void deleteUserDataFromCloud(int userId) {
        if (userId <= 0) return;
        firestore.collection("users").document(String.valueOf(userId)).delete();
        realtimeDb.getReference("users").child(String.valueOf(userId)).removeValue();
    }

    /**
     * Enregistre un blocage d'utilisateur dans Realtime Database.
     */
    public void syncBlockToRealtimeDb(int blockerId, int blockedId) {
        realtimeDb.getReference("blocks").child(String.valueOf(blockerId)).child(String.valueOf(blockedId)).setValue(true);
    }

    /**
     * Enregistre une récompense utilisateur.
     */
    public void syncUserRewardToRealtimeDb(int userId, String rewardType) {
        realtimeDb.getReference("rewards").child(String.valueOf(userId)).push().setValue(rewardType);
    }

    // =========================================================================
    // --- AUTRES DONNÉES (Realtime Database exclusivement) ---
    // =========================================================================

    public void syncPostToRealtimeDb(Post post) {
        if (post == null) return;
        realtimeDb.getReference("posts").child(String.valueOf(post.getId())).setValue(post)
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful() && task.getException() != null) {
                        android.util.Log.e("FirebaseHelper", "Post sync failed: " + task.getException().getMessage());
                    }
                });
    }

    public void syncPostToRealtimeDbWithListener(Post post, com.google.android.gms.tasks.OnSuccessListener<Void> onSuccess, com.google.android.gms.tasks.OnFailureListener onFailure) {
        if (post == null) {
            if (onFailure != null) onFailure.onFailure(new IllegalArgumentException("Post is null"));
            return;
        }
        realtimeDb.getReference("posts").child(String.valueOf(post.getId())).setValue(post)
                .addOnSuccessListener(onSuccess)
                .addOnFailureListener(onFailure);
    }

    public void deletePostFromCloud(int postId) {
        realtimeDb.getReference("posts").child(String.valueOf(postId)).removeValue()
                .addOnFailureListener(e -> android.util.Log.e("FirebaseHelper", "Delete post failed: " + e.getMessage()));
    }

    public Task<Void> saveMyPostReaction(
            int postId,
            String reactionType
    ) {
        if (postId <= 0) {
            return Tasks.forException(
                    new IllegalArgumentException(
                            "Identifiant de publication invalide"
                    )
            );
        }

        com.google.firebase.auth.FirebaseUser user =
                auth.getCurrentUser();

        if (user == null) {
            return Tasks.forException(
                    new SecurityException(
                            "Utilisateur non authentifié"
                    )
            );
        }

        String firebaseUid = user.getUid();

        DatabaseReference reactionRef =
                realtimeDb
                        .getReference("post_reactions")
                        .child(String.valueOf(postId))
                        .child(firebaseUid);

        boolean removeReaction =
                reactionType == null
                        || reactionType.trim().isEmpty()
                        || "UNLIKE".equalsIgnoreCase(
                        reactionType
                );

        Task<Void> task;

        if (removeReaction) {
            task = reactionRef.removeValue();
        } else {
            task = reactionRef.setValue(
                    reactionType
            );
        }

        task.addOnFailureListener(error -> {
            android.util.Log.e(
                    "BAOBAB_REACTIONS",
                    "Erreur pendant la synchronisation",
                    error
            );
        });

        return task;
    }

    public void syncPostReactionToRealtimeDb(
            int postId,
            int userId,
            String reactionType
    ) {

        if (postId <= 0 || userId <= 0) {
            return;
        }

        String firebaseUid = null;
        try {
            UserRepository userRepo = new UserRepository();
            User u = userRepo.getUserById(userId);
            if (u != null && u.getFirebaseUid() != null && !u.getFirebaseUid().isEmpty()) {
                firebaseUid = u.getFirebaseUid();
            }
        } catch (Exception ignored) {}
        if (firebaseUid == null || firebaseUid.isEmpty()) {
            try {
                if (auth.getCurrentUser() != null) {
                    firebaseUid = auth.getCurrentUser().getUid();
                }
            } catch (Exception ignored) {}
        }
        if (firebaseUid == null || firebaseUid.isEmpty()) {
            firebaseUid = String.valueOf(userId);
        }

        DatabaseReference ref =
                realtimeDb.getReference("post_reactions")
                        .child(String.valueOf(postId))
                        .child(firebaseUid);

        boolean remove =
                reactionType == null
                        || reactionType.trim().isEmpty()
                        || "UNLIKE".equalsIgnoreCase(reactionType);

        Task<Void> task = remove
                ? ref.removeValue()
                : ref.setValue(reactionType);

        task.addOnCompleteListener(result -> {

            if (result.isSuccessful()) {

                android.util.Log.d(
                        "BAOBAB_REACTIONS",
                        "Synchronisation réussie : " + ref
                );

            } else {

                android.util.Log.e(
                        "BAOBAB_REACTIONS",
                        "Échec de synchronisation",
                        result.getException()
                );
            }
        });
    }

    /** Ecriture asynchrone avec resultat exploitable (succes/erreur serveur). */
    public Task<Void> sendMessageToRealtimeDb(int conversationId, Message msg) {
        if (conversationId <= 0 || msg == null || msg.getId() <= 0
                || msg.getConversationId() != conversationId || msg.getSenderId() <= 0) {
            return Tasks.forException(new IllegalArgumentException("Message ou conversation invalide"));
        }
        try {
            return realtimeDb.getReference("messages")
                    .child(String.valueOf(conversationId))
                    .child(String.valueOf(msg.getId()))
                    .setValue(msg);
        } catch (Exception e) {
            return Tasks.forException(e);
        }
    }

    /** Compatibilite : les autres appelants peuvent garder l'ancienne signature. */
    public void syncMessageToRealtimeDb(int conversationId, Message msg) {
        sendMessageToRealtimeDb(conversationId, msg)
                .addOnFailureListener(error -> android.util.Log.e(
                        "FirebaseHelper", "Echec ecriture message "
                                + (msg != null ? msg.getId() : "null")
                                + " conversation " + conversationId, error));
    }

    public void syncConversationToRealtimeDb(int convId, int user1Id, int user2Id) {
        UserRepository userRepo = new UserRepository();
        User u1 = userRepo.getUserById(user1Id);
        User u2 = userRepo.getUserById(user2Id);

        String uid1 = u1 != null ? u1.getFirebaseUid() : null;
        String uid2 = u2 != null ? u2.getFirebaseUid() : null;

        Map<String, Object> map = new HashMap<>();
        map.put("id", convId);
        map.put("user1Id", user1Id);
        map.put("user2Id", user2Id);
        map.put("participant1", user1Id);
        map.put("participant2", user2Id);
        if (uid1 != null && !uid1.isEmpty()) map.put("participant1FirebaseUid", uid1);
        if (uid2 != null && !uid2.isEmpty()) map.put("participant2FirebaseUid", uid2);

        Map<String, Boolean> participants = new HashMap<>();
        if (user1Id > 0) participants.put(String.valueOf(user1Id), true);
        if (user2Id > 0) participants.put(String.valueOf(user2Id), true);
        if (uid1 != null && !uid1.isEmpty()) participants.put(uid1, true);
        if (uid2 != null && !uid2.isEmpty()) participants.put(uid2, true);
        map.put("participants", participants);

        // Publication atomique des champs sur les trois index.
        // Les chemins de champs evitent d'effacer activity/typing/presence existants.
        Map<String, Object> updates = new HashMap<>();
        putConversationFields(updates, "conversations/" + convId, map);
        if (user1Id > 0) {
            putConversationFields(updates, "user_conversations/" + user1Id + "/" + convId, map);
        }
        if (user2Id > 0) {
            putConversationFields(updates, "user_conversations/" + user2Id + "/" + convId, map);
        }
        realtimeDb.getReference().updateChildren(updates)
                .addOnFailureListener(e -> android.util.Log.e(
                        "FirebaseHelper", "Conversation sync failed", e));
    }

    private static void putConversationFields(Map<String, Object> target,
                                              String prefix, Map<String, Object> fields) {
        for (Map.Entry<String, Object> field : fields.entrySet()) {
            target.put(prefix + "/" + field.getKey(), field.getValue());
        }
    }

    public void syncConversationToRealtimeDb(Conversation conversation) {
        if (conversation == null) return;
        DatabaseReference conversationRef = realtimeDb
                .getReference("conversations")
                .child(String.valueOf(conversation.getId()));

        Map<String, Object> updates = new HashMap<>();
        updates.put("id", conversation.getId());
        updates.put("user1Id", conversation.getUser1Id());
        updates.put("user2Id", conversation.getUser2Id());
        updates.put("participant1", conversation.getUser1Id());
        updates.put("participant2", conversation.getUser2Id());
        updates.put("participant1FirebaseUid", conversation.getParticipant1FirebaseUid());
        updates.put("participant2FirebaseUid", conversation.getParticipant2FirebaseUid());

        Map<String, Boolean> participants = new HashMap<>();
        if (conversation.getUser1Id() > 0) participants.put(String.valueOf(conversation.getUser1Id()), true);
        if (conversation.getUser2Id() > 0) participants.put(String.valueOf(conversation.getUser2Id()), true);
        if (conversation.getParticipant1FirebaseUid() != null && !conversation.getParticipant1FirebaseUid().isEmpty()) {
            participants.put(conversation.getParticipant1FirebaseUid(), true);
        }
        if (conversation.getParticipant2FirebaseUid() != null && !conversation.getParticipant2FirebaseUid().isEmpty()) {
            participants.put(conversation.getParticipant2FirebaseUid(), true);
        }
        if (conversation.getParticipants() != null) {
            for (String p : conversation.getParticipants()) {
                if (p != null && !p.isEmpty()) participants.put(p, true);
            }
        }
        updates.put("participants", participants);

        conversationRef.updateChildren(updates);
        if (conversation.getUser1Id() > 0) {
            realtimeDb.getReference("user_conversations").child(String.valueOf(conversation.getUser1Id())).child(String.valueOf(conversation.getId())).updateChildren(updates);
        }
        if (conversation.getUser2Id() > 0) {
            realtimeDb.getReference("user_conversations").child(String.valueOf(conversation.getUser2Id())).child(String.valueOf(conversation.getId())).updateChildren(updates);
        }
    }

    public void syncMessageReactionToRealtimeDb(int messageId, int userId, String reaction) {
        realtimeDb.getReference("message_reactions").child(String.valueOf(messageId)).child(String.valueOf(userId)).setValue(reaction)
                .addOnFailureListener(e -> android.util.Log.e("FirebaseHelper", "Message reaction sync failed: " + e.getMessage()));
    }

    public void syncCommentToRealtimeDb(int postId, int imageIndex, Comment commentObj) {
        if (commentObj == null) return;
        int finalImageIndex = imageIndex >= 0 ? imageIndex : commentObj.getImageIndex();
        if (finalImageIndex < 0) finalImageIndex = 0;
        realtimeDb.getReference("post_comments")
                .child(String.valueOf(postId))
                .child(String.valueOf(finalImageIndex))
                .child(String.valueOf(commentObj.getId()))
                .setValue(commentObj)
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful() && task.getException() != null) {
                        android.util.Log.e("FirebaseHelper", "Comment sync failed: " + task.getException().getMessage());
                    }
                });
    }

    public void syncCommentToRealtimeDb(int postId, Comment commentObj) {
        if (commentObj == null) return;
        int finalImageIndex = commentObj.getImageIndex();
        if (finalImageIndex < 0) finalImageIndex = 0;
        syncCommentToRealtimeDb(postId, finalImageIndex, commentObj);
    }

    /**
     * N'ecrit que le compteur partage, sans publier les champs personnels
     * likedByCurrentUser et userReactionType du commentaire.
     * Cette ecriture doit etre securisee cote regles, et idealement remplacee
     * par une transaction serveur si plusieurs utilisateurs reagissent ensemble.
     */
    public void syncCommentLikesCountToRealtimeDb(
            int postId, int imageIndex, int commentId, int likesCount) {
        if (postId <= 0 || commentId <= 0) return;
        int finalImageIndex = Math.max(0, imageIndex);
        realtimeDb.getReference("post_comments")
                .child(String.valueOf(postId))
                .child(String.valueOf(finalImageIndex))
                .child(String.valueOf(commentId))
                .child("likesCount")
                .setValue(Math.max(0, likesCount))
                .addOnFailureListener(error -> android.util.Log.e(
                        "FirebaseHelper", "Echec de synchronisation compteur commentaire", error));
    }

    /**
     * Ancienne API de compatibilite. Ne cree plus d'etat parallele dans
     * comment_likes : comment_reactions est la source unique des reactions.
     * Pour retirer un J'aime, appeler syncCommentReactionToRealtimeDb(..., "UNLIKE").
     */
    @Deprecated
    public void syncCommentLikeToRealtimeDb(int commentId, int currentUserId) {
        syncCommentReactionToRealtimeDb(commentId, currentUserId, "LIKE");
    }

    /**
     * Stocke UNE reaction par couple (commentaire, utilisateur).
     * L'annulation efface la reaction au lieu de conserver un marqueur UNLIKE.
     * La synchronisation du compteur partage doit etre traitee separement.
     */
    public void syncCommentReactionToRealtimeDb(int commentId, int userId, String reactionType) {
        if (commentId <= 0 || userId <= 0) {
            android.util.Log.w("FirebaseHelper", "Identifiants reaction commentaire invalides");
            return;
        }
        DatabaseReference ref = realtimeDb.getReference("comment_reactions")
                .child(String.valueOf(commentId))
                .child(String.valueOf(userId));
        boolean remove = reactionType == null || reactionType.trim().isEmpty()
                || "UNLIKE".equalsIgnoreCase(reactionType);
        Task<Void> task = remove ? ref.removeValue() : ref.setValue(reactionType);
        task.addOnFailureListener(error -> android.util.Log.e(
                "FirebaseHelper", "Echec de synchronisation reaction commentaire", error));
    }

    public void syncStoryToRealtimeDb(Story story) {
        syncStoryToRealtimeDb(story, null);
    }

    public void syncStoryToRealtimeDb(
            Story story,
            OnCompleteListener<Void> listener) {

        if (story == null || story.getId() <= 0) {

            IllegalArgumentException exception =
                    new IllegalArgumentException(
                            "Story invalide"
                    );

            android.util.Log.e(
                    "FirebaseHelper",
                    "Publication impossible",
                    exception
            );

            if (listener != null) {
                listener.onComplete(
                        com.google.android.gms.tasks.Tasks
                                .forException(exception)
                );
            }

            return;
        }

        DatabaseReference storyRef =
                realtimeDb.getReference("stories")
                        .child(String.valueOf(story.getId()));

        storyRef.setValue(story)
                .addOnCompleteListener(task -> {

                    if (task.isSuccessful()) {

                        android.util.Log.d(
                                "FirebaseHelper",
                                "Story synchronisee : " + story.getId()
                        );

                    } else {

                        android.util.Log.e(
                                "FirebaseHelper",
                                "Echec de synchronisation de la story",
                                task.getException()
                        );
                    }

                    if (listener != null) {
                        listener.onComplete(task);
                    }
                });
    }
    public void syncStoryReactionToRealtimeDb(int storyId, int userId, String reactionType) {
        syncStoryReactionToRealtimeDb(storyId, userId, reactionType, null);
    }

    public void syncStoryReactionToRealtimeDb(int storyId, int userId, String reactionType, OnCompleteListener<Void> listener) {
        DatabaseReference ref = realtimeDb.getReference("story_reactions").child(String.valueOf(storyId)).child(String.valueOf(userId));
        (reactionType == null || reactionType.isEmpty() ? ref.removeValue() : ref.setValue(reactionType))
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful()) {
                        android.util.Log.e("FirebaseHelper", "Story reaction sync failed", task.getException());
                    }
                    if (listener != null) listener.onComplete(task);
                });
    }

    public void syncStoryCommentToRealtimeDb(int storyId, int userId, String comment) {
        syncStoryCommentToRealtimeDb(storyId, userId, comment, null);
    }

    public void syncStoryCommentToRealtimeDb(int storyId, int userId, String comment, OnCompleteListener<Void> listener) {
        if (comment == null || comment.trim().isEmpty()) {
            if (listener != null) listener.onComplete(com.google.android.gms.tasks.Tasks.forException(new IllegalArgumentException("Commentaire vide")));
            return;
        }
        realtimeDb.getReference("story_comments").child(String.valueOf(storyId)).child(String.valueOf(userId)).push().setValue(comment.trim())
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful()) {
                        android.util.Log.e("FirebaseHelper", "Story comment sync failed", task.getException());
                    }
                    if (listener != null) listener.onComplete(task);
                });
    }

    /** Publication atomique du groupe et de ses index de membres. */
    public Task<Void> syncGroupAndMembersToRealtimeDb(Group group, java.util.List<Integer> members) {
        if (group == null || group.getId() <= 0 || members == null || members.isEmpty()) {
            return Tasks.forException(new IllegalArgumentException("Groupe ou membres invalides"));
        }
        String gid = String.valueOf(group.getId());
        Map<String, Object> updates = new HashMap<>();
        updates.put("groups/" + gid, group);
        for (Integer id : members) {
            if (id == null || id <= 0) continue;
            String uid = String.valueOf(id);
            updates.put("group_members/" + gid + "/" + uid, true);
            updates.put("user_groups/" + uid + "/" + gid, true);
        }
        return realtimeDb.getReference().updateChildren(updates)
                .addOnFailureListener(error -> android.util.Log.e(
                        "FirebaseHelper", "Group + membership sync failed", error));
    }

    /** Mise a jour atomique des deux index d'appartenance. */
    public Task<Void> syncGroupMemberToRealtimeDb(int groupId, int userId, boolean member) {
        if (groupId <= 0 || userId <= 0) {
            return Tasks.forException(new IllegalArgumentException("IDs groupe/membre invalides"));
        }
        String gid = String.valueOf(groupId);
        String uid = String.valueOf(userId);
        Map<String, Object> updates = new HashMap<>();
        updates.put("group_members/" + gid + "/" + uid, member ? true : null);
        updates.put("user_groups/" + uid + "/" + gid, member ? true : null);
        return realtimeDb.getReference().updateChildren(updates)
                .addOnFailureListener(error -> android.util.Log.e(
                        "FirebaseHelper", "Group membership sync failed", error));
    }

    public void syncGroupToRealtimeDb(Group group) {
        if (group == null) return;
        realtimeDb.getReference("groups").child(String.valueOf(group.getId())).setValue(group);
    }

    public void syncGroupMessageToRealtimeDb(int groupId, GroupMessage gMsg) {
        if (gMsg == null) return;
        realtimeDb.getReference("group_messages").child(String.valueOf(groupId)).child(String.valueOf(gMsg.getId())).setValue(gMsg)
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful() && task.getException() != null) {
                        android.util.Log.e("FirebaseHelper", "Group message sync failed: " + task.getException().getMessage());
                    }
                });
    }

    /**
     * Ancienne signature conservee pour les appels existants du repository.
     * La reussite/erreur est journalisee par saveNotificationToRealtimeDb.
     */
    public void syncNotificationToRealtimeDb(AppNotification notif) {
        saveNotificationToRealtimeDb(notif);
    }

    /**
     * Version avec callback facultatif, sans modifier le chemin historique des notifications.
     */
    public void syncNotificationToRealtimeDb(
            AppNotification notif, OnCompleteListener<Void> listener) {
        Task<Void> task = saveNotificationToRealtimeDb(notif);
        if (listener != null) task.addOnCompleteListener(listener);
    }

    /**
     * Chemin commun a NotificationRepository :
     * notifications/{recipientId}/{notificationId}
     *
     * Retourne un Task pour permettre au code appelant d'attendre le resultat.
     */
    public Task<Void> saveNotificationToRealtimeDb(AppNotification notif) {
        if (notif == null) {
            IllegalArgumentException error = new IllegalArgumentException(
                    "Notification nulle");
            android.util.Log.e("FirebaseHelper", "Notification non envoyee", error);
            return Tasks.forException(error);
        }
        if (notif.getRecipientId() <= 0 || notif.getId() <= 0
                || notif.getSenderId() <= 0) {
            IllegalArgumentException error = new IllegalArgumentException(
                    "Identifiants de notification invalides");
            android.util.Log.e("FirebaseHelper", "Notification non envoyee", error);
            return Tasks.forException(error);
        }

        String recipientFirebaseUid = notif.getRecipientFirebaseUid();
        if (recipientFirebaseUid == null || recipientFirebaseUid.isEmpty()) {
            try {
                User u = new UserRepository().getUserById(notif.getRecipientId());
                if (u != null && u.getFirebaseUid() != null && !u.getFirebaseUid().isEmpty()) {
                    recipientFirebaseUid = u.getFirebaseUid();
                }
            } catch (Exception ignored) {}
        }
        if (recipientFirebaseUid == null || recipientFirebaseUid.isEmpty()) {
            try {
                if (auth.getCurrentUser() != null) {
                    recipientFirebaseUid = auth.getCurrentUser().getUid();
                }
            } catch (Exception ignored) {}
        }
        if (recipientFirebaseUid == null || recipientFirebaseUid.isEmpty()) {
            recipientFirebaseUid = String.valueOf(notif.getRecipientId());
        }

        String notificationKey = String.valueOf(notif.getId());
        DatabaseReference ref = realtimeDb.getReference("notifications")
                .child(recipientFirebaseUid)
                .child(notificationKey);
        try {
            return ref.setValue(notif).addOnCompleteListener(task -> {
                if (task.isSuccessful()) {
                    android.util.Log.d("FirebaseHelper",
                            "Notification synchronisee : " + ref.toString());
                } else {
                    android.util.Log.e("FirebaseHelper",
                            "Echec de synchronisation notification : " + ref.toString(),
                            task.getException());
                }
            });
        } catch (Exception error) {
            android.util.Log.e("FirebaseHelper",
                    "Erreur pendant l'ecriture de la notification", error);
            return Tasks.forException(error);
        }
    }

    public void syncFriendRequestToRealtimeDb(int senderId, int receiverId, Object item) {
        syncFriendRequestToRealtimeDb(senderId, receiverId, item, null);
    }

    public void syncFriendRequestToRealtimeDb(int senderId, int receiverId, Object item, OnCompleteListener<Void> listener) {
        String reqKey = senderId + "_" + receiverId;
        realtimeDb.getReference("friend_requests").child(reqKey).setValue(item)
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful()) {
                        android.util.Log.e("FirebaseHelper", "Friend request sync failed", task.getException());
                    }
                    if (listener != null) listener.onComplete(task);
                });
    }

    public void removeFriendRequestFromRealtimeDb(int senderId, int receiverId) {
        removeFriendRequestFromRealtimeDb(senderId, receiverId, null);
    }

    public void removeFriendRequestFromRealtimeDb(int senderId, int receiverId, OnCompleteListener<Void> listener) {
        String reqKey = senderId + "_" + receiverId;
        realtimeDb.getReference("friend_requests").child(reqKey).removeValue()
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful()) {
                        android.util.Log.e("FirebaseHelper", "Remove friend request failed", task.getException());
                    }
                    if (listener != null) listener.onComplete(task);
                });
    }

    public void syncFriendToRealtimeDb(int userId1, int userId2, boolean isFriend) {
        syncFriendToRealtimeDb(userId1, userId2, isFriend, null);
    }

    public void syncFriendToRealtimeDb(int userId1, int userId2, boolean isFriend, OnCompleteListener<Void> listener) {
        if (userId1 <= 0 || userId2 <= 0 || userId1 == userId2) {
            if (listener != null) {
                listener.onComplete(com.google.android.gms.tasks.Tasks.forException(new IllegalArgumentException("IDs de friendship invalides")));
            }
            return;
        }
        int u1 = Math.min(userId1, userId2);
        int u2 = Math.max(userId1, userId2);
        String key = u1 + "_" + u2;
        DatabaseReference ref = realtimeDb.getReference("friends").child(key);
        (isFriend ? ref.setValue(true) : ref.removeValue())
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful()) {
                        android.util.Log.e("FirebaseHelper", "Friend sync failed: " + key, task.getException());
                    }
                    if (listener != null) {
                        listener.onComplete(task);
                    }
                });
    }
    public void syncMessageDeletion(int conversationId, int messageId, long deletedAt) {
        DatabaseReference ref = realtimeDb.getReference("messages")
                .child(String.valueOf(conversationId))
                .child(String.valueOf(messageId));
        Map<String, Object> map = new HashMap<>();
        map.put("deleted", true);
        map.put("deletedAt", deletedAt);
        ref.updateChildren(map);
    }

    public void syncGroupMessageDeletion(int groupId, int messageId, long deletedAt) {
        DatabaseReference ref = realtimeDb.getReference("group_messages")
                .child(String.valueOf(groupId))
                .child(String.valueOf(messageId));
        Map<String, Object> map = new HashMap<>();
        map.put("deleted", true);
        map.put("deletedAt", deletedAt);
        ref.updateChildren(map);
    }

    public void mergeMessageUpdate(
            int conversationId,
            int messageId,
            Message incomingMessage) {

        DatabaseReference ref =
                realtimeDb
                        .getReference("messages")
                        .child(
                                String.valueOf(conversationId)
                        )
                        .child(
                                String.valueOf(messageId)
                        );

        ref.runTransaction(
                new com.google.firebase.database.Transaction.Handler() {

                    @NonNull
                    @Override
                    public com.google.firebase.database.Transaction.Result doTransaction(
                            @NonNull com.google.firebase.database.MutableData currentData) {

                        Message remote =
                                currentData.getValue(
                                        Message.class
                                );

                        if (remote == null) {
                            currentData.setValue(
                                    incomingMessage
                            );
                            return com.google.firebase.database.Transaction.success(
                                    currentData
                            );
                        }

                        Message merged =
                                resolveMessageConflict(
                                        remote,
                                        incomingMessage
                                );

                        currentData.setValue(
                                merged
                        );

                        return com.google.firebase.database.Transaction.success(
                                currentData
                        );
                    }

                    @Override
                    public void onComplete(
                            com.google.firebase.database.DatabaseError error,
                            boolean committed,
                            com.google.firebase.database.DataSnapshot currentData) {
                    }
                }
        );
    }

    private Message resolveMessageConflict(
            Message remote,
            Message local) {

        if (remote.isDeleted()
                || local.isDeleted()) {

            long remoteDelete =
                    remote.getDeletedAt();

            long localDelete =
                    local.getDeletedAt();

            return localDelete
                    >= remoteDelete
                    ? local
                    : remote;
        }

        if (local.getVersion() != remote.getVersion()) {
            return local.getVersion() > remote.getVersion()
                    ? local
                    : remote;
        }

        return local.getLastModifiedAt()
                >= remote.getLastModifiedAt()
                ? local
                : remote;
    }

    public void mergeGroupMessageUpdate(
            int groupId,
            int messageId,
            GroupMessage incomingMessage) {

        DatabaseReference ref =
                realtimeDb
                        .getReference("group_messages")
                        .child(
                                String.valueOf(groupId)
                        )
                        .child(
                                String.valueOf(messageId)
                        );

        ref.runTransaction(
                new com.google.firebase.database.Transaction.Handler() {

                    @NonNull
                    @Override
                    public com.google.firebase.database.Transaction.Result doTransaction(
                            @NonNull com.google.firebase.database.MutableData currentData) {

                        GroupMessage remote =
                                currentData.getValue(
                                        GroupMessage.class
                                );

                        if (remote == null) {
                            currentData.setValue(
                                    incomingMessage
                            );
                            return com.google.firebase.database.Transaction.success(
                                    currentData
                            );
                        }

                        GroupMessage merged =
                                resolveGroupMessageConflict(
                                        remote,
                                        incomingMessage
                                );

                        currentData.setValue(
                                merged
                        );

                        return com.google.firebase.database.Transaction.success(
                                currentData
                        );
                    }

                    @Override
                    public void onComplete(
                            com.google.firebase.database.DatabaseError error,
                            boolean committed,
                            com.google.firebase.database.DataSnapshot currentData) {
                    }
                }
        );
    }

    private GroupMessage resolveGroupMessageConflict(
            GroupMessage remote,
            GroupMessage local) {

        if (remote.isDeleted()
                || local.isDeleted()) {

            long remoteDelete =
                    remote.getDeletedAt();

            long localDelete =
                    local.getDeletedAt();

            return localDelete
                    >= remoteDelete
                    ? local
                    : remote;
        }

        if (local.getVersion() != remote.getVersion()) {
            return local.getVersion() > remote.getVersion()
                    ? local
                    : remote;
        }

        return local.getLastModifiedAt()
                >= remote.getLastModifiedAt()
                ? local
                : remote;
    }
}