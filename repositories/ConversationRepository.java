package td.teladoum.baobab.repositories;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import td.teladoum.baobab.firebase.FirebaseHelper;
import td.teladoum.baobab.models.ConversationItem;


/**
 * Repository 100% Cloud-Native pour la gestion des conversations avec mise en cache locale SharedPreferences.
 */
public class ConversationRepository {

    private static final Map<String, Integer> convPairCache = new ConcurrentHashMap<>();
    private static final Map<Integer, ConversationData> convCache = new ConcurrentHashMap<>();
    private final UserRepository userRepository;
    private final MessageRepository messageRepository;
    private final Context context;

    private static final String PREF_CONVERSATIONS = "baobab_conversations_pref";
    private static final String KEY_CONVERSATIONS_JSON = "conversations_json";
    private static Context contextStatic;

    public static class ConversationData {
        public int id;
        public int user1Id;
        public int user2Id;
        public boolean isPrivate;
        public boolean isPinned;
    }

    public ConversationRepository(Context context) {
        this.context = context != null ? context.getApplicationContext() : null;
        if (this.context != null) {
            contextStatic = this.context;
            loadCachedConversations(contextStatic);
        }
        this.userRepository = new UserRepository(context);
        this.messageRepository = new MessageRepository(context);
    }

    public ConversationRepository(Object dbHelper, UserRepository userRepository, MessageRepository messageRepository) {
        this.context = null;
        this.userRepository = userRepository != null ? userRepository : new UserRepository();
        this.messageRepository = messageRepository != null ? messageRepository : new MessageRepository((Context) null);
    }

    /**
     * Enregistre les conversations en cache local (SharedPreferences).
     */
    public static void saveCachedConversations(Context context) {
        if (context == null) return;
        try {
            SharedPreferences prefs = context.getSharedPreferences(PREF_CONVERSATIONS, Context.MODE_PRIVATE);
            JSONArray array = new JSONArray();
            for (ConversationData data : convCache.values()) {
                JSONObject obj = new JSONObject();
                obj.put("id", data.id);
                obj.put("user1Id", data.user1Id);
                obj.put("user2Id", data.user2Id);
                obj.put("isPrivate", data.isPrivate);
                obj.put("isPinned", data.isPinned);
                array.put(obj);
            }
            prefs.edit().putString(KEY_CONVERSATIONS_JSON, array.toString()).apply();
        } catch (Exception ignored) {}
    }

    /**
     * Charge les conversations depuis le cache local.
     */
    public static void loadCachedConversations(Context context) {
        if (context == null) return;
        try {
            SharedPreferences prefs = context.getSharedPreferences(PREF_CONVERSATIONS, Context.MODE_PRIVATE);
            String jsonStr = prefs.getString(KEY_CONVERSATIONS_JSON, "[]");
            JSONArray array = new JSONArray(jsonStr);
            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.getJSONObject(i);
                int id = obj.optInt("id");
                int u1 = obj.optInt("user1Id");
                int u2 = obj.optInt("user2Id");
                boolean isPriv = obj.optBoolean("isPrivate");
                boolean isPin = obj.optBoolean("isPinned");

                if (id != 0 && u1 != 0 && u2 != 0) {
                    String key = Math.min(u1, u2) + "_" + Math.max(u1, u2);
                    convPairCache.put(key, id);
                    if (!convCache.containsKey(id)) {
                        ConversationData data = new ConversationData();
                        data.id = id;
                        data.user1Id = u1;
                        data.user2Id = u2;
                        data.isPrivate = isPriv;
                        data.isPinned = isPin;
                        convCache.put(id, data);
                    }
                }
            }
        } catch (Exception ignored) {}
    }

    private int generateDeterministicConvId(String key) {
        try {
            java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(key.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            int val = 0;
            for (int i = 0; i < 4; i++) {
                val = (val << 8) + (hash[i] & 0xff);
            }
            return val & 0x7FFFFFFF;
        } catch (Exception e) {
            // Fallback deterministic polynomial hash instead of insecure hashCode()
            int h = 17;
            for (int i = 0; i < key.length(); i++) {
                h = 31 * h + key.charAt(i);
            }
            return h & 0x7FFFFFFF;
        }
    }

    /**
     * Crée une nouvelle conversation entre deux utilisateurs.
     */
    public long createConversation(int user1Id, int user2Id) {
        int u1 = Math.min(user1Id, user2Id);
        int u2 = Math.max(user1Id, user2Id);
        String key = u1 + "_" + u2;

        if (convPairCache.containsKey(key)) {
            return convPairCache.get(key);
        }

        int convId = generateDeterministicConvId(key);
        ConversationData data = new ConversationData();
        data.id = convId;
        data.user1Id = u1;
        data.user2Id = u2;

        convPairCache.put(key, convId);
        convCache.put(convId, data);
        saveCachedConversations(context != null ? context : contextStatic);

        FirebaseHelper.getInstance().syncConversationToRealtimeDb(convId, u1, u2);
        return convId;
    }

    /**
     * Retourne l'ID d'une conversation existante entre deux utilisateurs.
     */
    public int getConversationId(int user1Id, int user2Id) {
        if (user1Id <= 0 || user2Id <= 0) return -1;
        int u1 = Math.min(user1Id, user2Id);
        int u2 = Math.max(user1Id, user2Id);
        String key = u1 + "_" + u2;
        if (convPairCache.containsKey(key)) {
            int cachedId = convPairCache.get(key);
            FirebaseHelper.getInstance().syncConversationToRealtimeDb(cachedId, u1, u2);
            return cachedId;
        }
        int convId = generateDeterministicConvId(key);
        convPairCache.put(key, convId);
        if (!convCache.containsKey(convId)) {
            ConversationData data = new ConversationData();
            data.id = convId;
            data.user1Id = u1;
            data.user2Id = u2;
            convCache.put(convId, data);
            saveCachedConversations(context != null ? context : contextStatic);
        }
        return convId;
    }

    /**
     * Vérifie si une conversation existe entre deux utilisateurs.
     */
    public boolean hasConversation(int user1Id, int user2Id) {
        int convId = getConversationId(user1Id, user2Id);
        if (convId == -1) return false;
        List<td.teladoum.baobab.models.Message> msgs = messageRepository.getMessages(convId);
        return msgs != null && !msgs.isEmpty();
    }

    private static final Map<Integer, com.google.firebase.database.ValueEventListener> conversationListenersMap = new ConcurrentHashMap<>();

    public int getLastMessageId(int conversationId) {
        return messageRepository != null ? messageRepository.getLastMessageId(conversationId) : -1;
    }

    public static void clearConversationListeners() {
        com.google.firebase.database.FirebaseDatabase db = com.google.firebase.database.FirebaseDatabase.getInstance();
        for (Map.Entry<Integer, com.google.firebase.database.ValueEventListener> entry : conversationListenersMap.entrySet()) {
            db.getReference("user_conversations")
                    .child(String.valueOf(entry.getKey()))
                    .removeEventListener(entry.getValue());
        }
        conversationListenersMap.clear();
    }

    /**
     * Synchronise les conversations depuis le cloud Firebase.
     */
    public void syncConversationsFromCloud(int currentUserId, Runnable onComplete) {
        if (currentUserId <= 0) {
            if (onComplete != null) onComplete.run();
            return;
        }

        if (conversationListenersMap.containsKey(currentUserId)) {
            if (onComplete != null) {
                onComplete.run();
            }
            return;
        }

        com.google.firebase.database.DatabaseReference userConvRef = FirebaseHelper.getInstance().getRealtimeDb()
                .getReference("user_conversations")
                .child(String.valueOf(currentUserId));

        com.google.firebase.database.ValueEventListener listener = new com.google.firebase.database.ValueEventListener() {
            @Override
            public void onDataChange(@androidx.annotation.NonNull com.google.firebase.database.DataSnapshot snapshot) {
                boolean updated = false;
                for (com.google.firebase.database.DataSnapshot snap : snapshot.getChildren()) {
                    try {
                        Integer id = snap.child("id").getValue(Integer.class);
                        Integer u1 = snap.child("user1Id").getValue(Integer.class);
                        Integer u2 = snap.child("user2Id").getValue(Integer.class);

                        if (id != null && u1 != null && u2 != null) {
                            String key = u1 + "_" + u2;
                            convPairCache.put(key, id);
                            if (!convCache.containsKey(id)) {
                                ConversationData data = new ConversationData();
                                data.id = id;
                                data.user1Id = u1;
                                data.user2Id = u2;
                                convCache.put(id, data);
                                updated = true;
                            }
                            messageRepository.loadMessagesFromCloud(id, onComplete);
                        }
                    } catch (Exception ignored) {}
                }
                if (updated) {
                    saveCachedConversations(context != null ? context : contextStatic);
                }
                if (onComplete != null) {
                    onComplete.run();
                }
            }

            @Override
            public void onCancelled(@androidx.annotation.NonNull com.google.firebase.database.DatabaseError error) {
                if (onComplete != null) {
                    onComplete.run();
                }
            }
        };

        conversationListenersMap.put(currentUserId, listener);
        userConvRef.addValueEventListener(listener);
    }

    public int createConversationIfNotExists(int user1Id, int user2Id) {
        if (user1Id <= 0 || user2Id <= 0 || user1Id == user2Id) return -1;
        int u1 = Math.min(user1Id, user2Id);
        int u2 = Math.max(user1Id, user2Id);
        int convId = getConversationId(u1, u2);
        // IMPORTANT : getConversationId() cree deja un ID local deterministe.
        // L'ancien code retournait aussitot et ne publiait JAMAIS la conversation.
        // Re-publier est idempotent si FirebaseHelper met a jour les memes cles.
        FirebaseHelper.getInstance().syncConversationToRealtimeDb(convId, u1, u2);
        return convId;
    }

    public int getOtherUserId(int conversationId, int currentUserId) {
        ConversationData data = convCache.get(conversationId);
        if (data != null) {
            if (data.user1Id == currentUserId) return data.user2Id;
            if (data.user2Id == currentUserId) return data.user1Id;
            return -1;
        }
        return -1;
    }

    public static void saveConversationsToRoom(Context context, List<ConversationItem> items) {
    }

    /**
     * Récupère la liste des conversations formatées pour l'affichage (UI).
     */
    public List<ConversationItem> getConversations(int currentUserId) {
        Map<Integer, ConversationItem> uniqueMap = new java.util.LinkedHashMap<>();

        for (ConversationData data : convCache.values()) {
            if (data.user1Id != currentUserId && data.user2Id != currentUserId) continue;
            int otherUserId = data.user1Id == currentUserId ? data.user2Id : data.user1Id;
            if (otherUserId <= 0) continue;

            ConversationItem item = new ConversationItem(
                    data.id,
                    otherUserId,
                    userRepository.getUserName(otherUserId),
                    messageRepository.getLastMessage(data.id),
                    userRepository.getUserProfileImage(otherUserId),
                    messageRepository.getUnreadCount(data.id, currentUserId),
                    data.isPrivate,
                    data.isPinned,
                    messageRepository.getLastMessageTimestamp(data.id)
            );

            if (!uniqueMap.containsKey(otherUserId)) {
                uniqueMap.put(otherUserId, item);
            } else {
                ConversationItem existing = uniqueMap.get(otherUserId);
                String tExisting = existing != null ? existing.getLastMessageTime() : null;
                String tNew = item.getLastMessageTime();
                if (tNew != null && (tExisting == null || tNew.compareTo(tExisting) > 0)) {
                    uniqueMap.put(otherUserId, item);
                }
            }
        }

        List<ConversationItem> result = new ArrayList<>(uniqueMap.values());

        result.sort((c1, c2) -> {
            if (c1.isPinned() != c2.isPinned()) {
                return Boolean.compare(c2.isPinned(), c1.isPinned());
            }
            String t1 = messageRepository.getLastMessageTimestamp(c1.getConversationId());
            String t2 = messageRepository.getLastMessageTimestamp(c2.getConversationId());
            if (t1 == null) t1 = "";
            if (t2 == null) t2 = "";
            return t2.compareTo(t1);
        });

        return result;
    }

    /**
     * Calcule le nombre total de messages non lus pour l'utilisateur.
     */
    public int getTotalUnreadCount(int currentUserId) {
        int total = 0;
        for (ConversationData data : convCache.values()) {
            if (data.user1Id == currentUserId || data.user2Id == currentUserId) {
                total += messageRepository.getUnreadCount(data.id, currentUserId);
            }
        }
        return total;
    }

    /**
     * Définit l'état privé (verrouillé/sécurisé) d'une conversation.
     */
    public boolean setConversationPrivate(int conversationId, boolean isPrivate) {
        ConversationData data = convCache.get(conversationId);
        if (data != null) {
            data.isPrivate = isPrivate;
            saveCachedConversations(context != null ? context : contextStatic);
            return true;
        }
        return false;
    }

    /**
     * Épingle ou désépingle une conversation.
     */
    public boolean setConversationPinned(int conversationId, boolean isPinned) {
        ConversationData data = convCache.get(conversationId);
        if (data != null) {
            data.isPinned = isPinned;
            saveCachedConversations(context != null ? context : contextStatic);
            return true;
        }
        return false;
    }

    /**
     * Vérifie si une conversation est privée (sécurisée).
     */
    public boolean isConversationPrivate(int conversationId) {
        ConversationData data = convCache.get(conversationId);
        return data != null && data.isPrivate;
    }

    /**
     * Supprime une conversation.
     */
    public boolean deleteConversation(int conversationId) {
        convCache.remove(conversationId);
        saveCachedConversations(context != null ? context : contextStatic);
        messageRepository.clearConversationMessages(conversationId);
        return true;
    }

    /**
     * Efface tous les caches mémoire des conversations.
     */
    public static void clearCaches() {
        convPairCache.clear();
        convCache.clear();
    }
}
