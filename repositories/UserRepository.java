package td.teladoum.baobab.repositories;

import android.content.Context;
import android.content.SharedPreferences;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.ValueEventListener;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

import javax.inject.Inject;
import javax.inject.Singleton;
import dagger.hilt.android.qualifiers.ApplicationContext;

import td.teladoum.baobab.firebase.FirebaseHelper;
import td.teladoum.baobab.models.User;


/**
 * Repository 100% Cloud-Native pour la gestion des utilisateurs via Firebase Auth, Firestore et Realtime Database.
 */
@Singleton
public class UserRepository {

    private static final Map<String, User> userCache = new ConcurrentHashMap<>();
    private static final Map<Integer, User> userIdCache = new ConcurrentHashMap<>();
    private static volatile Context contextStatic;

    @Inject
    public UserRepository(@ApplicationContext Context context) {
        if (context != null) {
            contextStatic = context.getApplicationContext();
        }
    }

    public UserRepository(Object dbHelper) {
    }

    public UserRepository() {
    }

    public static void cacheUser(User user) {
        cacheUser(user, true);
    }

    public static void cacheUser(User user, boolean isSynced) {
        if (user == null) return;
        User existing = user.getId() > 0 ? userIdCache.get(user.getId()) : (user.getEmail() != null ? userCache.get(user.getEmail().toLowerCase(java.util.Locale.ROOT)) : null);
        if (existing != null) {
            if ((user.getProfileImage() == null || user.getProfileImage().trim().isEmpty()) && existing.getProfileImage() != null && !existing.getProfileImage().trim().isEmpty()) {
                user.setProfileImage(existing.getProfileImage());
            }
            if ((user.getName() == null || user.getName().trim().isEmpty() || "Utilisateur".equalsIgnoreCase(user.getName())) && existing.getName() != null && !existing.getName().trim().isEmpty()) {
                user.setName(existing.getName());
            }
        }
        if (user.getId() <= 0) return; // Pas de profil sans identifiant coherent.
        user.setPassword(null); // Jamais de secret dans le cache ou les documents du profil.
        if (existing != null && existing.getEmail() != null
                && (user.getEmail() == null || !existing.getEmail().equalsIgnoreCase(user.getEmail()))) {
            userCache.remove(existing.getEmail().toLowerCase(java.util.Locale.ROOT), existing);
        }
        if (user.getEmail() != null && !user.getEmail().trim().isEmpty()) {
            userCache.put(user.getEmail().toLowerCase(java.util.Locale.ROOT), user);
        }
        userIdCache.put(user.getId(), user);
    }

    private static volatile int cachedPrimarySuperAdminId = -1;
    private static final java.util.Set<Integer> superAdminsSet = java.util.Collections.synchronizedSet(new java.util.HashSet<>());

    public void syncSuperAdminIdFromCloud(Runnable onComplete) {
        FirebaseHelper.getInstance().getRealtimeDb().getReference("super_admin_id")
                .addValueEventListener(new ValueEventListener() {
                    @Override
                    public void onDataChange(@androidx.annotation.NonNull DataSnapshot snapshot) {
                        Integer val = snapshot.getValue(Integer.class);
                        if (val != null && val > 0) {
                            cachedPrimarySuperAdminId = val;
                            superAdminsSet.add(val);
                            User superAdmin = getUserById(val);
                            if (superAdmin != null) {
                                refreshFounderAndAdminFlags(superAdmin);
                            }
                        }
                        if (onComplete != null) onComplete.run();
                    }

                    @Override
                    public void onCancelled(@androidx.annotation.NonNull DatabaseError error) {
                        if (onComplete != null) onComplete.run();
                    }
                });

        FirebaseHelper.getInstance().getRealtimeDb().getReference("super_admins")
                .addValueEventListener(new ValueEventListener() {
                    @Override
                    public void onDataChange(@androidx.annotation.NonNull DataSnapshot snapshot) {
                        for (DataSnapshot snap : snapshot.getChildren()) {
                            try {
                                if (snap.getKey() != null) {
                                    int id = Integer.parseInt(snap.getKey());
                                    Boolean val = snap.getValue(Boolean.class);
                                    if (Boolean.TRUE.equals(val)) {
                                        superAdminsSet.add(id);
                                    } else if (!Objects.equals(id, cachedPrimarySuperAdminId)) {
                                        superAdminsSet.remove(id);
                                    }
                                }
                            } catch (Exception ignored) {}
                        }
                    }

                    @Override
                    public void onCancelled(@androidx.annotation.NonNull DatabaseError error) {}
                });
    }

    private static volatile int cachedFounderId = -1;

    public void syncFounderIdFromCloud(Runnable onComplete) {
        FirebaseHelper.getInstance().getRealtimeDb().getReference("founder_id")
                .addValueEventListener(new ValueEventListener() {
                    @Override
                    public void onDataChange(@androidx.annotation.NonNull DataSnapshot snapshot) {
                        Integer val = snapshot.getValue(Integer.class);
                        if (val != null && val > 0) {
                            cachedFounderId = val;
                            User founder = getUserById(val);
                            if (founder != null) {
                                refreshFounderAndAdminFlags(founder);
                            }
                        }
                        if (onComplete != null) onComplete.run();
                    }

                    @Override
                    public void onCancelled(@androidx.annotation.NonNull DatabaseError error) {
                        if (onComplete != null) onComplete.run();
                    }
                });
    }

    public boolean isFondateur(int userId) {
        if (userId <= 0) return false;
        if (cachedFounderId > 0 && userId == cachedFounderId) return true;
        User user = getUserById(userId);
        return user != null && user.isFondateur();
    }

    /**
     * Lecture seule : les roles proviennent de donnees autorisees par le serveur.
     * Ne jamais re-ecrire les privileges depuis une application cliente.
     */
    public void refreshFounderAndAdminFlags(User user) {
        if (user == null || user.getId() <= 0) return;
        user.setFondateur(user.getId() == cachedFounderId);
        boolean superAdmin = user.getId() == cachedPrimarySuperAdminId
                || superAdminsSet.contains(user.getId());
        user.setSuperAdmin(superAdmin);
        // Le statut admin simple et la verification ne sont pas attribues ici.
        cacheUser(user);
    }

    /**
     * L'attribution du role fondateur/super-admin doit passer par un chemin
     * d'administration serveur, jamais par l'inscription Android.
     */
    @Deprecated
    private void checkAndInitializeSuperAdmin(User user) {
        // Intentionnellement sans effet.
    }

    /** Identifiant temporaire positif; reserve pour un identifiant serveur stable. */
    private static int newLocalUserId() {
        java.security.SecureRandom random = new java.security.SecureRandom();
        int id;
        do {
            id = random.nextInt(Integer.MAX_VALUE - 1) + 1;
        } while (userIdCache.containsKey(id));
        return id;
    }

    public boolean insertUser(String name, String phone, String email, String password) {
        return insertUser(name, phone, email, password, null);
    }

    public boolean insertUser(String name, String phone, String email, String password, String profileImage) {
        User user = new User();
        int generatedId = newLocalUserId();
        user.setId(generatedId);
        user.setName(name);
        user.setPhone(phone);
        user.setEmail(email);
        if (FirebaseHelper.getInstance()
                .getAuth()
                .getCurrentUser() != null) {
            user.setFirebaseUid(
                    FirebaseHelper.getInstance()
                            .getAuth()
                            .getCurrentUser()
                            .getUid()
            );
        }
        user.setPassword(null); // Les identifiants sont geres par Firebase Auth.
        user.setProfileImage(profileImage);
        user.setAdmin(false);

        cacheUser(user);
        FirebaseHelper.getInstance().syncUserProfileToFirestore(user);
        FirebaseHelper.getInstance().syncUserToRealtimeDb(user);
        return true;
    }

    public boolean insertFullUser(
            String firstName,
            String lastName,
            String email,
            String password,
            String dob,
            String neighborhood,
            String city,
            String country,
            String profileImage) {
        return insertFullUser(firstName, lastName, email, password, dob, neighborhood, city, country, profileImage, null, null, null, null, null, null);
    }

    public boolean insertFullUser(
            String firstName,
            String lastName,
            String email,
            String password,
            String dob,
            String neighborhood,
            String city,
            String country,
            String profileImage,
            String profession,
            String relationshipStatus,
            String gender,
            String phone) {
        return insertFullUser(firstName, lastName, email, password, dob, neighborhood, city, country, profileImage, profession, relationshipStatus, gender, phone, null, null);
    }

    public boolean insertFullUser(
            String firstName,
            String lastName,
            String email,
            String password,
            String dob,
            String neighborhood,
            String city,
            String country,
            String profileImage,
            String profession,
            String relationshipStatus,
            String gender,
            String phone,
            String bio) {
        return insertFullUser(firstName, lastName, email, password, dob, neighborhood, city, country, profileImage, profession, relationshipStatus, gender, phone, bio, null);
    }

    public boolean insertFullUser(
            String firstName,
            String lastName,
            String email,
            String password,
            String dob,
            String neighborhood,
            String city,
            String country,
            String profileImage,
            String profession,
            String relationshipStatus,
            String gender,
            String phone,
            String bio,
            String firebaseUid) {

        User user = new User();
        int generatedId = newLocalUserId();
        user.setId(generatedId);
        String fullName = ((lastName != null ? lastName : "") + " " + (firstName != null ? firstName : "")).trim();
        user.setName(fullName.isEmpty() ? "Utilisateur" : fullName);
        user.setFirstName(firstName);
        user.setLastName(lastName);
        user.setEmail(email);
        user.setFirebaseUid(firebaseUid != null && !firebaseUid.isEmpty() ? firebaseUid : (FirebaseHelper.getInstance().getAuth().getCurrentUser() != null ? FirebaseHelper.getInstance().getAuth().getCurrentUser().getUid() : ""));
        user.setPassword(null);
        user.setDob(dob);
        user.setNeighborhood(neighborhood);
        user.setCity(city);
        user.setCountry(country);
        user.setProfileImage(profileImage);
        user.setProfession(profession);
        user.setRelationshipStatus(relationshipStatus);
        user.setGender(gender);
        user.setPhone(phone);
        user.setBio(bio);
        user.setAdmin(false);

        cacheUser(user);
        FirebaseHelper.getInstance().syncUserProfileToFirestore(user);
        FirebaseHelper.getInstance().syncUserToRealtimeDb(user);
        return true;
    }

    public static boolean isEmailInput(String input) {
        if (input == null) return false;
        return input.contains("@");
    }

    public static String cleanPhone(String phone) {
        if (phone == null) return "";
        return phone.replaceAll("[^0-9]", "");
    }

    public User getUserByIdentifier(String identifier) {
        if (identifier == null || identifier.trim().isEmpty()) return null;
        String clean = identifier.trim();
        if (isEmailInput(clean)) {
            User u = getUserByEmail(clean);
            if (u != null) return u;
        }
        String cleanDigits = cleanPhone(clean);
        for (User u : userIdCache.values()) {
            if (u.getPhone() != null && !cleanPhone(u.getPhone()).isEmpty() && cleanPhone(u.getPhone()).equals(cleanDigits)) {
                return u;
            }
            if (u.getEmail() != null && u.getEmail().equalsIgnoreCase(clean)) {
                return u;
            }
        }
        return getUserByEmail(clean);
    }

    public boolean identifierExists(String identifier) {
        return getUserByIdentifier(identifier) != null;
    }

    public boolean emailExists(String email) {
        return identifierExists(email);
    }

    /**
     * Ne doit pas etre utilise pour authentifier : le cache peut etre incomplet
     * et ne represente pas une preuve Firebase Auth.
     * Utiliser AuthRepository.login et son resultat de connexion.
     */
    @Deprecated
    public User getUser(String identifier, String rawPasswordOrHash) {
        return null;
    }

    public User getUserByEmail(String email) {
        if (email == null) return null;
        return userCache.get(email.trim().toLowerCase(java.util.Locale.ROOT));
    }

    public User findOrCreateSocialUser(String email, String name, String profileImage) {
        User existing = getUserByEmail(email);
        if (existing != null) {
            return existing;
        }
        insertUser(name, "", email, null, profileImage);
        return getUserByEmail(email);
    }

    public User getUserById(int userId) {
        User cached = userIdCache.get(userId);
        return cached;
    }

    public String getUserName(int userId) {
        User user = getUserById(userId);
        return user != null && user.getName() != null ? user.getName() : "Utilisateur";
    }

    public String getUserProfileImage(int userId) {
        User user = getUserById(userId);
        return user != null ? user.getProfileImage() : null;
    }

    public boolean updateUserProfileImage(int userId, String imagePath) {
        User user = getUserById(userId);
        if (user != null) {
            user.setProfileImage(imagePath);
            cacheUser(user);
            FirebaseHelper.getInstance().syncUserProfileToFirestore(user);
            FirebaseHelper.getInstance().syncUserToRealtimeDb(user);
            return true;
        }
        return false;
    }

    public boolean updateUserCoverImage(int userId, String coverPath) {
        User user = getUserById(userId);
        if (user != null) {
            user.setCoverImage(coverPath);
            cacheUser(user);
            FirebaseHelper.getInstance().syncUserProfileToFirestore(user);
            FirebaseHelper.getInstance().syncUserToRealtimeDb(user);
            return true;
        }
        return false;
    }

    public boolean updateUserName(int userId, String name) {
        User user = getUserById(userId);
        if (user != null) {
            user.setName(name);
            cacheUser(user);
            FirebaseHelper.getInstance().syncUserProfileToFirestore(user);
            FirebaseHelper.getInstance().syncUserToRealtimeDb(user);
            return true;
        }
        return false;
    }

    public boolean updateUserProfile(
            int userId,
            String firstName,
            String lastName,
            String dob,
            String neighborhood,
            String city,
            String country,
            String profileImage) {
        return updateUserProfile(userId, firstName, lastName, dob, neighborhood, city, country, profileImage, null, null, null, null, null);
    }

    public boolean updateUserProfile(
            int userId,
            String firstName,
            String lastName,
            String dob,
            String neighborhood,
            String city,
            String country,
            String profileImage,
            String profession,
            String relationshipStatus,
            String gender,
            String phone) {
        return updateUserProfile(userId, firstName, lastName, dob, neighborhood, city, country, profileImage, profession, relationshipStatus, gender, phone, null);
    }

    public boolean updateUserProfile(
            int userId,
            String firstName,
            String lastName,
            String dob,
            String neighborhood,
            String city,
            String country,
            String profileImage,
            String profession,
            String relationshipStatus,
            String gender,
            String phone,
            String bio) {

        if (userId <= 0 || firstName == null || firstName.trim().isEmpty()
                || lastName == null || lastName.trim().isEmpty()) {
            return false;
        }
        User user = getUserById(userId);
        if (user == null) {
            // Evite d'ecraser dans Firebase une fiche existante avec un objet partiel.
            return false;
        }

        String fullName = ((lastName != null ? lastName : "") + " " + (firstName != null ? firstName : "")).trim();
        if (!fullName.isEmpty()) user.setName(fullName);
        user.setFirstName(firstName);
        user.setLastName(lastName);
        user.setDob(dob);
        user.setNeighborhood(neighborhood);
        user.setCity(city);
        user.setCountry(country);
        user.setProfession(profession);
        user.setRelationshipStatus(relationshipStatus);
        user.setGender(gender);
        user.setPhone(phone);
        user.setBio(bio);
        if (profileImage != null) user.setProfileImage(profileImage);

        cacheUser(user);
        // Compatibilite : ces appels restent asynchrones.
        // true signifie seulement que le cache a accepte la mise a jour.
        // La confirmation du cloud necessite un callback dedie dans FirebaseHelper.
        FirebaseHelper.getInstance().syncUserProfileToFirestore(user);
        FirebaseHelper.getInstance().syncUserToRealtimeDb(user);
        return true;
    }

    /** @deprecated Utiliser FirebaseAuth.updatePassword() apres re-authentification. */
    @Deprecated
    public boolean updateUserPassword(int userId, String newHashedPassword) {
        android.util.Log.w("UserRepository", "Mot de passe : utiliser Firebase Authentication");
        return false;
    }

    public boolean updateUserOnlineStatus(int userId, boolean isOnline) {
        User user = getUserById(userId);
        if (user != null) {
            user.setOnline(isOnline);
            cacheUser(user);
            FirebaseHelper.getInstance().syncUserProfileToFirestore(user);
            FirebaseHelper.getInstance().syncUserToRealtimeDb(user);
            return true;
        }
        return false;
    }

    public boolean updateUserBadge(int userId, String badge) {
        User user = getUserById(userId);
        if (user != null) {
            user.setBadge(badge);
            cacheUser(user);
            FirebaseHelper.getInstance().syncUserProfileToFirestore(user);
            FirebaseHelper.getInstance().syncUserToRealtimeDb(user);
            return true;
        }
        return false;
    }

    public boolean updateUserPrivacy(int userId, boolean hideEmail, boolean hideDob, boolean hideLocation) {
        User user = getUserById(userId);
        if (user != null) {
            user.setHideEmail(hideEmail);
            user.setHideDob(hideDob);
            user.setHideLocation(hideLocation);
            cacheUser(user);
            FirebaseHelper.getInstance().syncUserProfileToFirestore(user);
            FirebaseHelper.getInstance().syncUserToRealtimeDb(user);
            return true;
        }
        return false;
    }

    /** @deprecated L'email de connexion doit etre modifie via Firebase Authentication. */
    @Deprecated
    public boolean updateUserEmail(int userId, String newEmail) {
        android.util.Log.w("UserRepository", "Modifier l'email via Firebase Authentication d'abord");
        return false;
    }

    /**
     * Suppression de compte sensible : requiert un traitement serveur authentifie
     * et une confirmation de toutes les suppressions distantes.
     */
    @Deprecated
    public boolean deleteUser(int userId) {
        android.util.Log.w("UserRepository", "Suppression refusee : endpoint serveur requis");
        return false;
    }

    public boolean scheduleAccountDeletion(int userId) {
        User user = getUserById(userId);
        if (user != null) {
            user.setScheduledForDeletion(true);
            user.setDeletionScheduledAt(System.currentTimeMillis() + (30L * 24 * 60 * 60 * 1000L));
            cacheUser(user);
            FirebaseHelper.getInstance().syncUserProfileToFirestore(user);
            FirebaseHelper.getInstance().syncUserToRealtimeDb(user);
            return true;
        }
        return false;
    }

    public boolean cancelAccountDeletion(int userId) {
        User user = getUserById(userId);
        if (user != null) {
            user.setScheduledForDeletion(false);
            user.setDeletionScheduledAt(0);
            cacheUser(user);
            FirebaseHelper.getInstance().syncUserProfileToFirestore(user);
            FirebaseHelper.getInstance().syncUserToRealtimeDb(user);
            return true;
        }
        return false;
    }

    private static void loadUsersFromRoomIfNeeded() {
    }

    public List<User> getAllUsers() {
        loadUsersFromRoomIfNeeded();
        return new ArrayList<>(userIdCache.values());
    }

    /** @deprecated Action reservee au backend autorise. */
    @Deprecated
    public boolean suspendUser(int userId, boolean suspend, String reason) {
        return false;
    }

    /** @deprecated Action reservee au backend autorise. */
    @Deprecated
    public boolean limitUserSharing(int userId, String untilDateTime) {
        return false;
    }

    public int getPrimarySuperAdminId() {
        if (cachedPrimarySuperAdminId > 0) {
            return cachedPrimarySuperAdminId;
        }
        return -1;
    }

    public int getSuperAdminId() {
        return getPrimarySuperAdminId();
    }

    public boolean isSuperAdmin(int userId) {
        if (userId <= 0) return false;
        if (getPrimarySuperAdminId() > 0 && userId == getPrimarySuperAdminId()) return true;
        return superAdminsSet.contains(userId);
    }

    public boolean isPrimarySuperAdmin(int userId) {
        if (userId <= 0) return false;
        return getPrimarySuperAdminId() > 0 && userId == getPrimarySuperAdminId();
    }

    /** @deprecated Les privileges ne doivent etre attribues que cote serveur. */
    @Deprecated
    public void appointSuperAdmin(int newSuperAdminId) {
        android.util.Log.w("UserRepository", "Nomination refusee : backend requis");
    }

    /** @deprecated Les privileges ne doivent etre transferes que cote serveur. */
    @Deprecated
    public void transferPrimarySuperAdmin(int newPrimarySuperAdminId) {
        android.util.Log.w("UserRepository", "Transfert refuse : backend requis");
    }

    /** @deprecated Les privileges ne doivent etre modifies que cote serveur. */
    @Deprecated
    public boolean removeSuperAdmin(int targetSuperAdminId, int operatorUserId) {
        return false;
    }

    /** @deprecated Suppression reservee a un backend autorise. */
    @Deprecated
    public boolean deleteUser(int userId, int operatorUserId) {
        return false;
    }

    private void setAdminInternal(int userId, boolean isAdmin) {
        // Intentionnellement sans effet : le client ne peut attribuer ces droits.
    }

    /** @deprecated Privileges a modifier exclusivement cote serveur. */
    @Deprecated
    public boolean setAdmin(int userId, boolean isAdmin) {
        return false;
    }

    /** @deprecated Privileges a modifier exclusivement cote serveur. */
    @Deprecated
    public boolean setSimpleAdmin(int userId, boolean isAdmin) {
        return false;
    }

    /** @deprecated Verification a approuver exclusivement cote serveur. */
    @Deprecated
    public boolean setUserVerified(int userId, boolean isVerified) {
        return false;
    }

    private static final String PREF_BLOCKED_USERS = "baobab_blocked_users_pref";

    public int getBlockedCount(int userId) {
        List<Integer> blockedIds = getBlockedUserIds(userId);
        return blockedIds != null ? blockedIds.size() : 0;
    }

    public boolean blockUser(int blockerId, int blockedId) {
        if (blockerId <= 0 || blockedId <= 0 || blockerId == blockedId || contextStatic == null) return false;
        try {
            SharedPreferences prefs = contextStatic.getSharedPreferences(PREF_BLOCKED_USERS, Context.MODE_PRIVATE);
            String key = "blocked_" + blockerId;
            String json = prefs.getString(key, "[]");
            JSONArray array = new JSONArray(json);

            boolean exists = false;
            for (int i = 0; i < array.length(); i++) {
                if (array.getInt(i) == blockedId) {
                    exists = true;
                    break;
                }
            }
            if (!exists) {
                array.put(blockedId);
                prefs.edit().putString(key, array.toString()).apply();
            }
            FirebaseHelper.getInstance().syncBlockToRealtimeDb(blockerId, blockedId);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public boolean unblockUser(int blockerId, int blockedId) {
        if (blockerId <= 0 || blockedId <= 0 || blockerId == blockedId || contextStatic == null) return false;
        try {
            SharedPreferences prefs = contextStatic.getSharedPreferences(PREF_BLOCKED_USERS, Context.MODE_PRIVATE);
            String key = "blocked_" + blockerId;
            String json = prefs.getString(key, "[]");
            JSONArray array = new JSONArray(json);
            JSONArray newArray = new JSONArray();
            for (int i = 0; i < array.length(); i++) {
                int id = array.getInt(i);
                if (id != blockedId) {
                    newArray.put(id);
                }
            }
            prefs.edit().putString(key, newArray.toString()).apply();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public boolean isUserBlocked(int blockerId, int blockedId) {
        if (blockerId <= 0 || blockedId <= 0 || blockerId == blockedId || contextStatic == null) return false;
        try {
            SharedPreferences prefs = contextStatic.getSharedPreferences(PREF_BLOCKED_USERS, Context.MODE_PRIVATE);
            String key = "blocked_" + blockerId;
            String json = prefs.getString(key, "[]");
            JSONArray array = new JSONArray(json);
            for (int i = 0; i < array.length(); i++) {
                if (array.getInt(i) == blockedId) {
                    return true;
                }
            }
        } catch (Exception ignored) {}
        return false;
    }

    public List<Integer> getBlockedUserIds(int blockerId) {
        List<Integer> list = new ArrayList<>();
        if (contextStatic == null) return list;
        try {
            SharedPreferences prefs = contextStatic.getSharedPreferences(PREF_BLOCKED_USERS, Context.MODE_PRIVATE);
            String key = "blocked_" + blockerId;
            String json = prefs.getString(key, "[]");
            JSONArray array = new JSONArray(json);
            for (int i = 0; i < array.length(); i++) {
                list.add(array.getInt(i));
            }
        } catch (Exception ignored) {}
        return list;
    }

    private static final String PREF_USER_BADGES = "baobab_user_badges_pref";

    public boolean addRewardBadge(int userId, String rewardType) {
        if (contextStatic == null) return false;
        try {
            SharedPreferences prefs = contextStatic.getSharedPreferences(PREF_USER_BADGES, Context.MODE_PRIVATE);
            String key = "badges_" + userId;
            String json = prefs.getString(key, "[]");
            JSONArray array = new JSONArray(json);

            JSONObject badge = new JSONObject();
            badge.put("id", System.currentTimeMillis());
            badge.put("type", rewardType != null ? rewardType : "BADGE");
            badge.put("timestamp", System.currentTimeMillis());
            array.put(badge);

            prefs.edit().putString(key, array.toString()).apply();
            FirebaseHelper.getInstance().syncUserRewardToRealtimeDb(userId, rewardType != null ? rewardType : "BADGE");
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public int getActiveRewardBadgesCount(int userId) {
        if (contextStatic == null) return 0;
        try {
            SharedPreferences prefs = contextStatic.getSharedPreferences(PREF_USER_BADGES, Context.MODE_PRIVATE);
            String key = "badges_" + userId;
            String json = prefs.getString(key, "[]");
            JSONArray array = new JSONArray(json);

            long now = System.currentTimeMillis();
            long thirtyDaysMs = 30L * 24 * 3600 * 1000;
            int activeCount = 0;

            JSONArray validArray = new JSONArray();
            for (int i = 0; i < array.length(); i++) {
                JSONObject badge = array.getJSONObject(i);
                long ts = badge.optLong("timestamp", 0);
                if (now - ts <= thirtyDaysMs) {
                    activeCount++;
                    validArray.put(badge);
                }
            }

            if (validArray.length() != array.length()) {
                prefs.edit().putString(key, validArray.toString()).apply();
            }

            return activeCount;
        } catch (Exception e) {
            return 0;
        }
    }

    public List<User> getAllUsersExcept(int currentUserId) {
        loadUsersFromRoomIfNeeded();
        List<User> result = new ArrayList<>();
        for (User user : userIdCache.values()) {
            if (user.getId() != currentUserId) {
                result.add(user);
            }
        }
        return result;
    }

    public interface OnUserPresenceListener {
        void onPresenceChanged(boolean isOnline, String lastSeen);
    }

    public ValueEventListener listenToUserPresence(int userId, OnUserPresenceListener listener) {
        if (userId <= 0 || listener == null) return null;
        DatabaseReference ref = FirebaseHelper.getInstance().getRealtimeDb()
                .getReference("users").child(String.valueOf(userId));

        ValueEventListener valueEventListener = new ValueEventListener() {
            @Override
            public void onDataChange(@androidx.annotation.NonNull DataSnapshot snapshot) {
                if (snapshot.exists()) {
                    Boolean isOnlineObj = snapshot.child("isOnline").getValue(Boolean.class);
                    if (isOnlineObj == null) {
                        isOnlineObj = snapshot.child("online").getValue(Boolean.class);
                    }
                    boolean online = isOnlineObj != null && isOnlineObj;
                    String lastSeen = snapshot.child("lastSeen").getValue(String.class);

                    User user = getUserById(userId);
                    if (user != null) {
                        user.setOnline(online);
                        if (lastSeen != null) user.setLastSeen(lastSeen);
                        cacheUser(user);
                    }

                    listener.onPresenceChanged(online, lastSeen);
                }
            }

            @Override
            public void onCancelled(@androidx.annotation.NonNull DatabaseError error) {}
        };

        ref.addValueEventListener(valueEventListener);
        return valueEventListener;
    }

    public void syncAllUsersFromCloud(Runnable onComplete) {
        FirebaseHelper.getInstance().getFirestore().collection("users")
                .get()
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful() && task.getResult() != null) {
                        for (com.google.firebase.firestore.DocumentSnapshot doc : task.getResult().getDocuments()) {
                            saveDocUserToLocalCache(doc);
                        }
                    }
                    FirebaseHelper.getInstance().getRealtimeDb().getReference("users")
                            .get()
                            .addOnCompleteListener(rtTask -> {
                                if (rtTask.isSuccessful() && rtTask.getResult() != null) {
                                    for (DataSnapshot snap : rtTask.getResult().getChildren()) {
                                        try {
                                            User u = snap.getValue(User.class);
                                            if (u != null) {
                                                if (u.getProfileImage() == null || u.getProfileImage().trim().isEmpty()) {
                                                    String img = snap.child("profile_image").getValue(String.class);
                                                    if (img != null) u.setProfileImage(img);
                                                }
                                                if (u.getCoverImage() == null || u.getCoverImage().trim().isEmpty()) {
                                                    String cover = snap.child("cover_image").getValue(String.class);
                                                    if (cover == null) cover = snap.child("coverImage").getValue(String.class);
                                                    if (cover != null) u.setCoverImage(cover);
                                                }
                                                Boolean isVerified = snap.child("is_verified").getValue(Boolean.class);
                                                if (isVerified == null) isVerified = snap.child("isVerified").getValue(Boolean.class);
                                                if (isVerified != null) u.setVerified(isVerified);
                                                cacheUser(u);
                                            }
                                        } catch (Exception e) {
                                            // fallback
                                        }
                                    }
                                }
                                if (onComplete != null) {
                                    onComplete.run();
                                }
                            });
                });
    }

    private void saveDocUserToLocalCache(com.google.firebase.firestore.DocumentSnapshot doc) {
        if (doc == null) return;
        String email = doc.getString("email");
        if (email == null || email.trim().isEmpty()) return;

        Long idLong = doc.getLong("id");
        int id = idLong != null ? idLong.intValue() : Math.abs(email.toLowerCase().hashCode());

        User user = new User();
        user.setId(id);
        user.setName(doc.getString("name"));
        user.setFirstName(doc.getString("first_name"));
        user.setLastName(doc.getString("last_name"));
        user.setEmail(email);
        user.setPhone(doc.getString("phone"));
        user.setDob(doc.getString("dob"));
        user.setNeighborhood(doc.getString("neighborhood"));
        user.setCity(doc.getString("city"));
        user.setCountry(doc.getString("country"));
        String profileImg = doc.getString("profile_image");
        if (profileImg == null || profileImg.trim().isEmpty()) {
            profileImg = doc.getString("profileImage");
        }
        user.setProfileImage(profileImg);
        String coverImg = doc.getString("cover_image");
        if (coverImg == null || coverImg.trim().isEmpty()) {
            coverImg = doc.getString("coverImage");
        }
        user.setCoverImage(coverImg);
        user.setProfession(doc.getString("profession"));
        user.setRelationshipStatus(doc.getString("relationship_status"));
        user.setGender(doc.getString("gender"));
        user.setBio(doc.getString("bio"));
        Boolean isAdmin = doc.getBoolean("is_admin");
        if (isAdmin != null) user.setAdmin(isAdmin);
        Boolean isSuperAdmin = doc.getBoolean("is_super_admin");
        if (isSuperAdmin == null) isSuperAdmin = doc.getBoolean("isSuperAdmin");
        if (isSuperAdmin != null) user.setSuperAdmin(isSuperAdmin);
        Boolean isVerified = doc.getBoolean("is_verified");
        if (isVerified == null) isVerified = doc.getBoolean("isVerified");
        if (isVerified != null) user.setVerified(isVerified);
        Boolean isFondateur = doc.getBoolean("is_fondateur");
        if (isFondateur == null) isFondateur = doc.getBoolean("isFondateur");
        if (isFondateur != null) user.setFondateur(isFondateur);

        cacheUser(user);
    }

    public boolean updateUserFirebaseUid(int userId, String firebaseUid) {
        User user = getUserById(userId);
        if (user != null) {
            user.setFirebaseUid(firebaseUid);
            cacheUser(user);
            FirebaseHelper.getInstance().syncUserProfileToFirestore(user);
            FirebaseHelper.getInstance().syncUserToRealtimeDb(user);
            return true;
        }
        return false;
    }

    public void migrateFirebaseUid() {
        if (FirebaseHelper.getInstance().getAuth().getCurrentUser() == null) return;
        String uid = FirebaseHelper.getInstance()
                .getAuth()
                .getCurrentUser()
                .getUid();
        String email = FirebaseHelper.getInstance()
                .getAuth()
                .getCurrentUser()
                .getEmail();
        if (email == null) return;
        User user = getUserByEmail(email);
        if (user != null &&
                (user.getFirebaseUid() == null ||
                        user.getFirebaseUid().isEmpty())) {
            user.setFirebaseUid(uid);
            FirebaseHelper.getInstance()
                    .syncUserToRealtimeDb(user);
            FirebaseHelper.getInstance().syncUserProfileToFirestore(user);
        }
    }

    public void fetchAndSyncUserFromFirestore(String email, String password, Runnable onSuccess, Runnable onFailure) {
        if (email == null) {
            if (onFailure != null) onFailure.run();
            return;
        }

        syncAllUsersFromCloud(() -> {
            if (emailExists(email)) {
                if (onSuccess != null) onSuccess.run();
            } else {
                if (onFailure != null) onFailure.run();
            }
        });
    }

    public User getUserByFirebaseUid(String firebaseUid) {
        if (firebaseUid == null || firebaseUid.isEmpty()) return null;
        for (User u : userIdCache.values()) {
            if (u != null && firebaseUid.equals(u.getFirebaseUid())) {
                return u;
            }
        }
        for (User u : userCache.values()) {
            if (u != null && firebaseUid.equals(u.getFirebaseUid())) {
                return u;
            }
        }
        return null;
    }

    public List<User> searchUsers(String query) {
        List<User> results = new ArrayList<>();
        if (query == null) return results;
        for (User user : getAllUsers()) {
            if (user != null && user.getName() != null
                    && user.getName()
                    .toLowerCase()
                    .contains(query.toLowerCase())) {
                results.add(user);
            }
        }
        return results;
    }

    public User getUserByUsername(String username) {
        if (username == null) return null;
        for (User user : getAllUsers()) {
            if (user != null && user.getName() != null && user.getName().equalsIgnoreCase(username)) {
                return user;
            }
        }
        return null;
    }

    public int getActiveRewardedInterstitialBadgesCount(int userId) {
        return getActiveRewardBadgesCount(userId);
    }

    public static void clearCaches() {
        userIdCache.clear();
        userCache.clear();
        superAdminsSet.clear();
        cachedPrimarySuperAdminId = -1;
        cachedFounderId = -1;
    }
}

