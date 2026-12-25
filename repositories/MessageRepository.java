package td.teladoum.baobab.repositories;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import td.teladoum.baobab.firebase.FirebaseHelper;
import td.teladoum.baobab.models.Message;
import td.teladoum.baobab.utils.SessionManager;
import td.teladoum.baobab.utils.TimeUtils;


/**
 * Repository Cloud-Native pour la gestion des messages exclusivement via Realtime Database avec mise en cache locale.
 */
public class MessageRepository {

    private static final Map<Integer, List<Message>> messageCache = new ConcurrentHashMap<>();
    private static final java.util.Set<Integer> pendingMessageIds =
            java.util.Collections.newSetFromMap(new ConcurrentHashMap<Integer, Boolean>());
    private final Context context;

    private static final String PREF_OFFLINE_MESSAGES = "baobab_offline_messages_pref";
    private static final String KEY_OFFLINE_MESSAGES_JSON = "offline_messages_json";

    private static final String PREF_CACHED_MESSAGES = "baobab_cached_messages_pref";
    private static final String KEY_CACHED_MESSAGES_MAP_JSON = "cached_messages_map_json";

    public MessageRepository(Context context) {
        this.context = context != null ? context.getApplicationContext() : null;
        if (this.context != null) {
            loadAllCachedMessages(this.context);
        }
    }

    public MessageRepository(Object unused) {
        this.context = null;
    }

    private String getSenderFirebaseUid(int senderId) {
        try {
            UserRepository uRepo = new UserRepository(context);
            td.teladoum.baobab.models.User u = uRepo.getUserById(senderId);
            if (u != null && u.getFirebaseUid() != null && !u.getFirebaseUid().isEmpty()) {
                return u.getFirebaseUid();
            }
        } catch (Exception ignored) {}
        try {
            if (FirebaseHelper.getInstance().getAuth().getCurrentUser() != null) {
                return FirebaseHelper.getInstance().getAuth().getCurrentUser().getUid();
            }
        } catch (Exception ignored) {}
        return null;
    }

    public static void saveCachedMessages(Context context) {
        if (context == null) return;
        try {
            SharedPreferences prefs = context.getSharedPreferences(PREF_CACHED_MESSAGES, Context.MODE_PRIVATE);
            JSONObject mapObj = new JSONObject();
            for (Map.Entry<Integer, List<Message>> entry : messageCache.entrySet()) {
                JSONArray array = new JSONArray();
                List<Message> list = entry.getValue();
                if (list != null) {
                    synchronized (list) {
                        for (Message m : list) {
                            JSONObject obj = messageToJson(m);
                            if (obj != null) {
                                array.put(obj);
                            }
                        }
                    }
                }
                mapObj.put(String.valueOf(entry.getKey()), array);
            }
            prefs.edit().putString(KEY_CACHED_MESSAGES_MAP_JSON, mapObj.toString()).apply();
        } catch (Exception ignored) {}
    }

    public static void loadAllCachedMessages(Context context) {
        if (context == null) return;
        try {
            SharedPreferences prefs = context.getSharedPreferences(PREF_CACHED_MESSAGES, Context.MODE_PRIVATE);
            String jsonStr = prefs.getString(KEY_CACHED_MESSAGES_MAP_JSON, "{}");
            JSONObject mapObj = new JSONObject(jsonStr);
            java.util.Iterator<String> keys = mapObj.keys();
            while (keys.hasNext()) {
                String convIdStr = keys.next();
                try {
                    int convId = Integer.parseInt(convIdStr);
                    JSONArray array = mapObj.getJSONArray(convIdStr);
                    List<Message> list = Collections.synchronizedList(new ArrayList<>());
                    for (int i = 0; i < array.length(); i++) {
                        JSONObject obj = array.getJSONObject(i);
                        Message m = jsonToMessage(obj);
                        if (m != null) {
                            list.add(m);
                        }
                    }
                    sortMessagesChronologically(list);
                    messageCache.put(convId, list);
                } catch (Exception ignored) {}
            }
        } catch (Exception ignored) {}
    }

    public static boolean isNetworkAvailable(Context context) {
        if (context == null) return true;
        try {
            ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm != null) {
                NetworkInfo activeNetwork = cm.getActiveNetworkInfo();
                return activeNetwork != null && activeNetwork.isConnected();
            }
        } catch (Exception e) {
            // ignore
        }
        return true;
    }

    public boolean sendMessage(int conversationId, int senderId, String message) {
        return sendMessage(conversationId, senderId, message, null, null, null);
    }

    public boolean sendMessage(int conversationId, int senderId, String message, String imagePath) {
        return sendMessage(conversationId, senderId, message, imagePath, null, null);
    }

    public boolean sendMessage(
            int conversationId,
            int senderId,
            String message,
            String imagePath,
            Integer replyToMessageId,
            String replyToText) {

        boolean hasText = message != null && !message.trim().isEmpty();
        boolean hasImage = imagePath != null && !imagePath.trim().isEmpty();

        if (!hasText && !hasImage) {
            return false;
        }

        int msgId = (int) (Math.abs((long) (conversationId + "_" + senderId + "_" + System.currentTimeMillis() + "_" + System.nanoTime()).hashCode()) % Integer.MAX_VALUE) + 1;
        String createdAt = TimeUtils.getCurrentLocalDateTime();

        Message msg = new Message(
                msgId,
                conversationId,
                senderId,
                hasText ? message.trim() : "",
                imagePath,
                createdAt,
                false,
                true,
                replyToMessageId,
                replyToText,
                null,
                false
        );
        msg.setFirebaseUid(getSenderFirebaseUid(senderId));

        List<Message> list = messageCache.computeIfAbsent(conversationId, k -> Collections.synchronizedList(new ArrayList<>()));
        synchronized (list) { list.add(msg); }
        saveMessagesToRoom(context, list);
        saveCachedMessages(context);

        queueMessageForUpload(msg);
        return true;
    }

    public boolean sendCallMessage(int conversationId, int senderId, String callType, String callStatus, long durationSeconds) {
        int msgId = (int) (Math.abs((long) (conversationId + "_" + senderId + "_" + System.currentTimeMillis() + "_" + System.nanoTime()).hashCode()) % Integer.MAX_VALUE) + 1;
        String createdAt = TimeUtils.getCurrentLocalDateTime();

        Message msg = new Message(msgId, conversationId, senderId, "", createdAt);
        msg.setCallMessage(true);
        msg.setVideoCall("VIDEO".equalsIgnoreCase(callType));
        msg.setCallStatus(callStatus);
        msg.setCallDurationSeconds((int) durationSeconds);
        msg.setFirebaseUid(getSenderFirebaseUid(senderId));

        List<Message> list = messageCache.computeIfAbsent(conversationId, k -> Collections.synchronizedList(new ArrayList<>()));
        synchronized (list) { list.add(msg); }
        sortMessagesChronologically(list);
        saveMessagesToRoom(context, list);
        saveCachedMessages(context);

        if (isNetworkAvailable(context)) {
            try {
                FirebaseHelper.getInstance().syncMessageToRealtimeDb(conversationId, msg);
            } catch (Exception ignored) {}
        }
        return true;
    }

    public boolean sendVideoMessage(int conversationId, int senderId, String videoPath) {
        return sendVideoMessage(conversationId, senderId, videoPath, null, null);
    }

    public boolean sendVideoMessage(int conversationId, int senderId, String videoPath, Integer replyToMessageId, String replyToText) {
        if (videoPath == null || videoPath.trim().isEmpty()) return false;
        int msgId = (int) (Math.abs((long) (conversationId + "_" + senderId + "_" + System.currentTimeMillis() + "_" + System.nanoTime()).hashCode()) % Integer.MAX_VALUE) + 1;
        String createdAt = TimeUtils.getCurrentLocalDateTime();

        Message msg = new Message(msgId, conversationId, senderId, "", createdAt);
        msg.setVideoPath(videoPath);
        msg.setReplyToMessageId(replyToMessageId);
        msg.setReplyToText(replyToText);
        msg.setFirebaseUid(getSenderFirebaseUid(senderId));

        List<Message> list = messageCache.computeIfAbsent(conversationId, k -> Collections.synchronizedList(new ArrayList<>()));
        synchronized (list) { list.add(msg); }
        saveMessagesToRoom(context, list);
        saveCachedMessages(context);

        queueMessageForUpload(msg);
        return true;
    }

    public boolean sendAudioMessage(int conversationId, int senderId, String audioPath) {
        return sendAudioMessage(conversationId, senderId, audioPath, null, null, null);
    }

    public boolean sendAudioMessage(int conversationId, int senderId, String audioPath, Integer replyToMessageId, String replyToText) {
        return sendAudioMessage(conversationId, senderId, audioPath, replyToMessageId, replyToText, null);
    }

    public boolean sendAudioMessage(int conversationId, int senderId, String audioPath, Integer replyToMessageId, String replyToText, List<Integer> waveform) {
        if (audioPath == null || audioPath.trim().isEmpty()) return false;
        int msgId = (int) (Math.abs((long) (conversationId + "_" + senderId + "_" + System.currentTimeMillis() + "_" + System.nanoTime()).hashCode()) % Integer.MAX_VALUE) + 1;
        String createdAt = TimeUtils.getCurrentLocalDateTime();

        Message msg = new Message(msgId, conversationId, senderId, "", createdAt);
        msg.setAudioPath(audioPath);
        msg.setReplyToMessageId(replyToMessageId);
        msg.setReplyToText(replyToText);
        msg.setWaveform(waveform);
        msg.setFirebaseUid(getSenderFirebaseUid(senderId));

        List<Message> list = messageCache.computeIfAbsent(conversationId, k -> Collections.synchronizedList(new ArrayList<>()));
        synchronized (list) { list.add(msg); }
        saveMessagesToRoom(context, list);
        saveCachedMessages(context);

        queueMessageForUpload(msg);
        return true;
    }

    private String uploadMediaToFirebaseStorage(String localPath, String folder) {
        if (localPath == null || localPath.trim().isEmpty()) return null;
        if (localPath.startsWith("http://") || localPath.startsWith("https://") || localPath.startsWith("gs://")) {
            return localPath;
        }
        try {
            android.net.Uri uri;
            if (localPath.startsWith("/")) {
                uri = android.net.Uri.fromFile(new java.io.File(localPath));
            } else {
                uri = android.net.Uri.parse(localPath);
            }
            com.google.firebase.storage.StorageReference storageRef = com.google.firebase.storage.FirebaseStorage.getInstance().getReference()
                    .child(folder + "/" + System.currentTimeMillis() + "_" + java.util.UUID.randomUUID().toString() + (folder.contains("video") ? ".mp4" : ".3gp"));
            
            com.google.android.gms.tasks.Task<com.google.firebase.storage.UploadTask.TaskSnapshot> uploadTask = storageRef.putFile(uri);
            com.google.android.gms.tasks.Tasks.await(uploadTask);
            
            com.google.android.gms.tasks.Task<android.net.Uri> urlTask = storageRef.getDownloadUrl();
            android.net.Uri downloadUri = com.google.android.gms.tasks.Tasks.await(urlTask);
            return downloadUri != null ? downloadUri.toString() : localPath;
        } catch (Exception e) {
            android.util.Log.e("MessageRepository", "Failed to upload media to Firebase Storage", e);
            return localPath;
        }
    }

    /** Suit la confirmation serveur : une mise en cache locale ne veut pas dire livraison. */
    private void queueMessageForUpload(Message msg) {
        if (msg == null) return;
        pendingMessageIds.add(msg.getId());
        if (!isNetworkAvailable(context)) {
            saveOfflineMessage(context, msg);
            return;
        }
        new Thread(() -> {
            try {
                if (msg.getVideoPath() != null && !msg.getVideoPath().startsWith("http")) {
                    String remoteVideo = uploadMediaToFirebaseStorage(msg.getVideoPath(), "chat_videos");
                    if (remoteVideo != null) msg.setVideoPath(remoteVideo);
                }
                if (msg.getAudioPath() != null && !msg.getAudioPath().startsWith("http")) {
                    String remoteAudio = uploadMediaToFirebaseStorage(msg.getAudioPath(), "chat_audios");
                    if (remoteAudio != null) msg.setAudioPath(remoteAudio);
                }
            } catch (Exception ignored) {}

            FirebaseHelper.getInstance().sendMessageToRealtimeDb(msg.getConversationId(), msg)
                    .addOnSuccessListener(unused -> {
                        pendingMessageIds.remove(msg.getId());
                        saveMessagesToRoom(context, messageCache.get(msg.getConversationId()));
                    })
                    .addOnFailureListener(error -> {
                        android.util.Log.e("MessageRepository", "Envoi Firebase rejete", error);
                        saveOfflineMessage(context, msg);
                    });
        }).start();
    }

    public static void saveOfflineMessage(Context context, Message msg) {
        if (context == null || msg == null) return;
        try {
            List<Message> list = getOfflinePendingMessages(context);
            list.add(msg);
            saveAllOfflineMessages(context, list);
        } catch (Exception ignored) {}
    }

    public static List<Message> getOfflinePendingMessages(Context context) {
        List<Message> list = new ArrayList<>();
        if (context == null) return list;
        try {
            SharedPreferences prefs = context.getSharedPreferences(PREF_OFFLINE_MESSAGES, Context.MODE_PRIVATE);
            String jsonStr = prefs.getString(KEY_OFFLINE_MESSAGES_JSON, "[]");
            JSONArray array = new JSONArray(jsonStr);
            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.getJSONObject(i);
                Message m = jsonToMessage(obj);
                if (m != null) {
                    list.add(m);
                }
            }
        } catch (Exception ignored) {}
        return list;
    }

    public static void saveAllOfflineMessages(Context context, List<Message> messages) {
        if (context == null) return;
        try {
            SharedPreferences prefs = context.getSharedPreferences(PREF_OFFLINE_MESSAGES, Context.MODE_PRIVATE);
            JSONArray array = new JSONArray();
            if (messages != null) {
                for (Message m : messages) {
                    JSONObject obj = messageToJson(m);
                    if (obj != null) {
                        array.put(obj);
                    }
                }
            }
            prefs.edit().putString(KEY_OFFLINE_MESSAGES_JSON, array.toString()).apply();
        } catch (Exception ignored) {}
    }

    public static int syncPendingMessages(Context context) {
        if (context == null || !isNetworkAvailable(context)) return 0;
        List<Message> pending = getOfflinePendingMessages(context);
        if (pending.isEmpty()) return 0;

        int syncedCount = 0;
        List<Message> remaining = new ArrayList<>();
        for (Message msg : pending) {
            try {
                FirebaseHelper.getInstance().syncMessageToRealtimeDb(msg.getConversationId(), msg);

                List<Message> list = messageCache.computeIfAbsent(msg.getConversationId(), k -> Collections.synchronizedList(new ArrayList<>()));
                if (!list.contains(msg)) {
                    list.add(msg);
                }
                syncedCount++;
            } catch (Exception e) {
                remaining.add(msg);
            }
        }
        saveAllOfflineMessages(context, remaining);
        saveCachedMessages(context);
        return syncedCount;
    }

    private static JSONObject messageToJson(Message m) {
        try {
            JSONObject obj = new JSONObject();
            obj.put("id", m.getId());
            obj.put("conversationId", m.getConversationId());
            obj.put("senderId", m.getSenderId());
            obj.put("message", m.getMessage());
            obj.put("imagePath", m.getImagePath());
            obj.put("videoPath", m.getVideoPath());
            obj.put("audioPath", m.getAudioPath());
            obj.put("createdAt", m.getCreatedAt());
            obj.put("isRead", m.isRead());
            obj.put("isDelivered", m.isDelivered());
            obj.put("isDeleted", m.isDeleted());
            obj.put("lastModifiedAt", m.getLastModifiedAt());
            obj.put("deletedAt", m.getDeletedAt());
            obj.put("deletionSynced", m.isDeletionSynced());
            if (m.getReplyToMessageId() != null) {
                obj.put("replyToMessageId", m.getReplyToMessageId());
            }
            obj.put("replyToText", m.getReplyToText());
            obj.put("reaction", m.getReaction());
            if (m.getWaveform() != null && !m.getWaveform().isEmpty()) {
                JSONArray wfArray = new JSONArray();
                for (Integer amp : m.getWaveform()) {
                    wfArray.put(amp);
                }
                obj.put("waveform", wfArray);
            }
            return obj;
        } catch (Exception e) {
            return null;
        }
    }

    private static Message jsonToMessage(JSONObject obj) {
        try {
            Message m = new Message();
            m.setId(obj.optInt("id"));
            m.setConversationId(obj.optInt("conversationId"));
            m.setSenderId(obj.optInt("senderId"));
            m.setMessage(obj.optString("message", ""));
            m.setImagePath(obj.optString("imagePath", null));
            m.setVideoPath(obj.optString("videoPath", null));
            m.setAudioPath(obj.optString("audioPath", null));
            m.setCreatedAt(obj.optString("createdAt", ""));
            m.setRead(obj.optBoolean("isRead", false));
            m.setDelivered(obj.optBoolean("isDelivered", false));
            m.setDeleted(obj.optBoolean("isDeleted", false));
            m.setLastModifiedAt(obj.optLong("lastModifiedAt", 0L));
            m.setDeletedAt(obj.optLong("deletedAt", 0L));
            m.setDeletionSynced(obj.optBoolean("deletionSynced", false));
            if (obj.has("replyToMessageId") && !obj.isNull("replyToMessageId")) {
                m.setReplyToMessageId(obj.getInt("replyToMessageId"));
            }
            m.setReplyToText(obj.optString("replyToText", null));
            m.setReaction(obj.optString("reaction", null));
            if (obj.has("waveform") && !obj.isNull("waveform")) {
                JSONArray wfArray = obj.getJSONArray("waveform");
                List<Integer> wfList = new ArrayList<>();
                for (int i = 0; i < wfArray.length(); i++) {
                    wfList.add(wfArray.getInt(i));
                }
                m.setWaveform(wfList);
            }
            return m;
        } catch (Exception e) {
            return null;
        }
    }

    private final Map<Integer, com.google.firebase.database.ValueEventListener> messageListenersMap = new ConcurrentHashMap<>();
    private final Map<Integer, Runnable> messageCallbacks = new ConcurrentHashMap<>();

    public static void sortMessagesChronologically(List<Message> messages) {
        if (messages == null || messages.size() < 2) return;
        synchronized (messages) {
            messages.sort((m1, m2) -> {
                String t1 = m1 != null && m1.getCreatedAt() != null ? m1.getCreatedAt() : "";
                String t2 = m2 != null && m2.getCreatedAt() != null ? m2.getCreatedAt() : "";
                int cmp = t1.compareTo(t2);
                if (cmp != 0) return cmp;
                int id1 = m1 != null ? m1.getId() : 0;
                int id2 = m2 != null ? m2.getId() : 0;
                return Integer.compare(id1, id2);
            });
        }
    }

    private static final Map<Integer, String> oldestMessageKeysMap = new ConcurrentHashMap<>();

    public void loadMessagesPage(int conversationId, int limit, Runnable onComplete) {
        if (conversationId <= 0) {
            if (onComplete != null) onComplete.run();
            return;
        }

        com.google.firebase.database.DatabaseReference ref = FirebaseHelper.getInstance().getRealtimeDb()
                .getReference("messages")
                .child(String.valueOf(conversationId));

        String oldestKey = oldestMessageKeysMap.get(conversationId);
        com.google.firebase.database.Query query;
        if (oldestKey == null) {
            query = ref.orderByKey().limitToLast(limit);
        } else {
            query = ref.orderByKey().endBefore(oldestKey).limitToLast(limit);
        }

        query.addListenerForSingleValueEvent(new com.google.firebase.database.ValueEventListener() {
            @Override
            public void onDataChange(@androidx.annotation.NonNull com.google.firebase.database.DataSnapshot snapshot) {
                List<Message> pageMessages = new ArrayList<>();
                String firstKeyInBatch = null;

                for (com.google.firebase.database.DataSnapshot snap : snapshot.getChildren()) {
                    if (firstKeyInBatch == null) {
                        firstKeyInBatch = snap.getKey();
                    }
                    Message msg = snap.getValue(Message.class);
                    if (msg != null) {
                        pageMessages.add(msg);
                    }
                }

                if (firstKeyInBatch != null) {
                    oldestMessageKeysMap.put(conversationId, firstKeyInBatch);
                }

                List<Message> existing = messageCache.computeIfAbsent(conversationId, k -> Collections.synchronizedList(new ArrayList<>()));
                synchronized (existing) {
                    Map<Integer, Message> existingMap = new java.util.HashMap<>();
                    for (Message e : existing) {
                        existingMap.put(e.getId(), e);
                    }
                    for (Message m : pageMessages) {
                        if (m.isDeleted()) {
                            m.setReaction(null);
                        }
                        Message local = existingMap.get(m.getId());
                        if (local != null) {
                            Message resolved = resolveConflict(local, m);
                            if (resolved.isDeleted()) {
                                resolved.setReaction(null);
                            }
                            existing.remove(local);
                            existing.add(resolved);
                        } else {
                            existing.add(m);
                        }
                    }
                    sortMessagesChronologically(existing);
                }
                saveMessagesToRoom(context, existing);
                saveCachedMessages(context);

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
        });
    }

    public synchronized void loadMessagesFromCloud(int conversationId, Runnable onComplete) {
        if (conversationId <= 0) {
            if (onComplete != null) onComplete.run();
            return;
        }
        stopListeningToMessages(conversationId);
        if (onComplete != null) messageCallbacks.put(conversationId, onComplete);
        com.google.firebase.database.DatabaseReference ref = FirebaseHelper.getInstance()
                .getRealtimeDb().getReference("messages").child(String.valueOf(conversationId));
        com.google.firebase.database.ValueEventListener listener = new com.google.firebase.database.ValueEventListener() {
            @Override public void onDataChange(@androidx.annotation.NonNull com.google.firebase.database.DataSnapshot snapshot) {
                if (messageListenersMap.get(conversationId) != this) return;
                List<Message> existing = getMessages(conversationId);
                Map<Integer, Message> currentById = new java.util.HashMap<>();
                for (Message m : existing) currentById.put(m.getId(), m);
                List<Message> refreshed = Collections.synchronizedList(new ArrayList<>());
                java.util.Set<Integer> seen = new java.util.HashSet<>();
                for (com.google.firebase.database.DataSnapshot child : snapshot.getChildren()) {
                    try {
                        Message remote = child.getValue(Message.class);
                        if (remote == null || !seen.add(remote.getId())) continue;
                        Message local = currentById.get(remote.getId());
                        Message chosen = local == null ? remote : resolveConflict(local, remote);
                        if (chosen.isDeleted()) chosen.setReaction(null);
                        refreshed.add(chosen);
                    } catch (Exception e) {
                        android.util.Log.e("MessageRepository", "Message Firebase illisible", e);
                    }
                }
                // Messages sortants pas encore confirmes par Firebase : conserver temporairement
                // les messages locaux qui n'apparaissent pas dans le snapshot.
                for (Message local : existing) {
                    if (!seen.contains(local.getId()) && pendingMessageIds.contains(local.getId())) refreshed.add(local);
                }
                sortMessagesChronologically(refreshed);
                messageCache.put(conversationId, refreshed);
                saveMessagesToRoom(context, refreshed);
                saveCachedMessages(context);
                Runnable callback = messageCallbacks.get(conversationId);
                if (callback != null) callback.run();
            }
            @Override public void onCancelled(@androidx.annotation.NonNull com.google.firebase.database.DatabaseError error) {
                android.util.Log.e("MessageRepository", "Ecoute messages Firebase refusee", error.toException());
            }
        };
        messageListenersMap.put(conversationId, listener);
        ref.addValueEventListener(listener);
    }

    public synchronized void stopListeningToMessages(int conversationId) {
        com.google.firebase.database.ValueEventListener listener = messageListenersMap.remove(conversationId);
        messageCallbacks.remove(conversationId);
        if (listener != null) FirebaseHelper.getInstance().getRealtimeDb()
                .getReference("messages").child(String.valueOf(conversationId))
                .removeEventListener(listener);
    }

    public void stopAllMessageListeners() {
        for (Integer id : new ArrayList<>(messageListenersMap.keySet())) {
            stopListeningToMessages(id);
        }
    }

    public static void saveMessagesToRoom(Context context, List<Message> messages) {
        if (context == null || messages == null) return;
        try {
            List<td.teladoum.baobab.database.MessageEntity> entities = new ArrayList<>();
            for (Message m : messages) {
                if (m == null) continue;
                td.teladoum.baobab.database.MessageEntity e = new td.teladoum.baobab.database.MessageEntity();
                e.id = m.getId();
                e.conversationId = m.getConversationId();
                e.senderId = m.getSenderId();
                e.message = m.getMessage();
                e.imagePath = m.getImagePath();
                e.videoPath = m.getVideoPath();
                e.audioPath = m.getAudioPath();
                e.createdAt = m.getCreatedAt();
                e.isRead = m.isRead();
                e.isDelivered = m.isDelivered();
                e.isDeleted = m.isDeleted();
                e.isPinned = m.isPinned();
                e.isCallMessage = m.isCallMessage();
                e.isVideoCall = m.isVideoCall();
                e.callStatus = m.getCallStatus();
                e.callDurationSeconds = m.getCallDurationSeconds();
                e.replyToMessageId = m.getReplyToMessageId();
                e.replyToText = m.getReplyToText();
                e.reaction = m.getReaction();
                e.lastModifiedAt = m.getLastModifiedAt();
                e.deletedAt = m.getDeletedAt();
                e.deletionSynced = m.isDeletionSynced();
                entities.add(e);
            }
            new Thread(() -> {
                try {
                    td.teladoum.baobab.database.BaobabDatabase.getInstance(context).messageDao().insertMessages(entities);
                } catch (Exception ignored) {}
            }).start();
        } catch (Exception ignored) {}
    }

    public List<Message> getMessages(int conversationId) {
        List<Message> list = messageCache.get(conversationId);
        if (list == null) return new ArrayList<>();
        synchronized (list) {
            List<Message> copy = new ArrayList<>(list);
            sortMessagesChronologically(copy);
            return copy;
        }
    }

    public Message getMessageById(int conversationId, int messageId) {
        List<Message> messages = getMessages(conversationId);
        for (Message message : messages) {
            if (message.getId() == messageId) {
                return message;
            }
        }
        return null;
    }

    public boolean setMessageReaction(int messageId, int userId, String reaction) {
        for (List<Message> list : messageCache.values()) {
            synchronized (list) {
                for (Message msg : list) {
                    if (msg.getId() == messageId) {
                        if (msg.isDeleted()) {
                            msg.setReaction(null);
                        } else {
                            msg.setReaction(reaction);
                        }
                        msg.setLastModifiedAt(System.currentTimeMillis());
                        msg.setVersion(msg.getVersion() + 1);
                        saveMessagesToRoom(context, list);
                        saveCachedMessages(context);
                        if (isNetworkAvailable(context)) {
                            FirebaseHelper.getInstance().syncMessageReactionToRealtimeDb(messageId, userId, reaction);
                            FirebaseHelper.getInstance().mergeMessageUpdate(msg.getConversationId(), msg.getId(), msg);
                        }
                        return true;
                    }
                }
            }
        }
        return false;
    }

    public boolean setMessageReaction(int messageId, String reaction) {
        return setMessageReaction(messageId, 0, reaction);
    }

    public boolean deleteMessageForMe(int conversationId, int messageId) {
        List<Message> list = messageCache.get(conversationId);
        if (list != null) {
            synchronized (list) {
                list.removeIf(m -> m.getId() == messageId);
            }
            saveMessagesToRoom(context, list);
            saveCachedMessages(context);
            return true;
        }
        for (List<Message> l : messageCache.values()) {
            synchronized (l) {
                l.removeIf(m -> m.getId() == messageId);
            }
        }
        saveCachedMessages(context);
        return true;
    }

    public boolean deleteMessageForEveryone(int messageId) {
        for (List<Message> list : messageCache.values()) {
            synchronized (list) {
                for (Message msg : list) {
                    if (msg.getId() == messageId) {
                        if (msg.isDeleted()) {
                            return true;
                        }
                        msg.setDeleted(true);
                        long deletedAt = System.currentTimeMillis();
                        msg.setDeletedAt(deletedAt);
                        msg.setVersion(msg.getVersion() + 1);
                        msg.setDeletionSynced(false);
                        msg.setMessage("Ce message a été supprimé 🚫");
                        msg.setImagePath(null);
                        msg.setVideoPath(null);
                        msg.setAudioPath(null);
                        msg.setReaction(null);
                        saveMessagesToRoom(context, list);
                        saveCachedMessages(context);
                        if (isNetworkAvailable(context)) {
                            FirebaseHelper.getInstance().syncMessageDeletion(msg.getConversationId(), messageId, deletedAt);
                            msg.setDeletionSynced(true);
                        }
                        return true;
                    }
                }
            }
        }
        return false;
    }

    public boolean deleteMessage(int messageId) {
        return deleteMessageForEveryone(messageId);
    }

    public void markMessagesAsRead(int conversationId, int currentUserId) {
        boolean syncRemote = true;
        if (context != null) {
            android.content.SharedPreferences prefs = context.getSharedPreferences("ChatSettings", android.content.Context.MODE_PRIVATE);
            syncRemote = prefs.getBoolean("read_receipts_enabled_" + conversationId, true);
        }
        List<Message> list = messageCache.get(conversationId);
        if (list != null) {
            boolean changed = false;
            synchronized (list) {
                for (Message msg : list) {
                    if (msg.getSenderId() != currentUserId && !msg.isRead()) {
                        msg.setRead(true);
                        changed = true;
                        if (syncRemote) {
                            FirebaseHelper.getInstance().syncMessageToRealtimeDb(conversationId, msg);
                        }
                    }
                }
            }
            if (changed) {
                saveCachedMessages(context);
            }
        }
    }

    public String getLastMessage(int conversationId) {
        List<Message> list = messageCache.get(conversationId);
        if (list == null || list.isEmpty()) {
            list = getMessages(conversationId);
        }
        if (list == null || list.isEmpty()) return "Aucun message";
        synchronized (list) {
            Message last = list.get(list.size() - 1);
            if (last == null) return "Aucun message";
            if (last.isDeleted()) return "Ce message a été supprimé 🚫";
            if (last.isCallMessage()) {
                return last.isVideoCall() ? "Appel vidéo" : "Appel vocal";
            }
            String imgPath = last.getImagePath();
            if (imgPath != null && !imgPath.trim().isEmpty() && !imgPath.equalsIgnoreCase("null")) {
                int currentUserId = -1;
                if (context != null) {
                    SessionManager sessionManager = new SessionManager(context);
                    currentUserId = sessionManager.getUserId();
                }
                if (last.getSenderId() == currentUserId) {
                    return "Vous avez envoyé une image";
                } else {
                    return "Image reçue";
                }
            }
            String vidPath = last.getVideoPath();
            if (vidPath != null && !vidPath.trim().isEmpty() && !vidPath.equalsIgnoreCase("null")) {
                int currentUserId = -1;
                if (context != null) {
                    SessionManager sessionManager = new SessionManager(context);
                    currentUserId = sessionManager.getUserId();
                }
                if (last.getSenderId() == currentUserId) {
                    return "Vous avez envoyé une vidéo";
                } else {
                    return "Vidéo reçue";
                }
            }
            String audPath = last.getAudioPath();
            if (audPath != null && !audPath.trim().isEmpty() && !audPath.equalsIgnoreCase("null")) {
                int currentUserId = -1;
                if (context != null) {
                    SessionManager sessionManager = new SessionManager(context);
                    currentUserId = sessionManager.getUserId();
                }
                if (last.getSenderId() == currentUserId) {
                    return "Vous avez envoyé un message vocal";
                } else {
                    return "Vous avez un message vocal";
                }
            }
            String text = last.getMessage();
            if (text != null && !text.trim().isEmpty()) {
                return text;
            }
            return "Aucun message";
        }
    }

    public String getLastMessageTimestamp(int conversationId) {
        List<Message> list = messageCache.get(conversationId);
        if (list == null || list.isEmpty()) {
            list = getMessages(conversationId);
        }
        if (list == null || list.isEmpty()) return "";
        synchronized (list) {
            Message last = list.get(list.size() - 1);
            return last != null && last.getCreatedAt() != null ? last.getCreatedAt() : "";
        }
    }

    public int getLastMessageId(int conversationId) {
        List<Message> list = messageCache.get(conversationId);
        if (list == null || list.isEmpty()) {
            list = getMessages(conversationId);
        }
        if (list == null || list.isEmpty()) return -1;
        synchronized (list) {
            Message last = list.get(list.size() - 1);
            return last != null ? last.getId() : -1;
        }
    }

    public boolean clearConversationMessages(int conversationId) {
        messageCache.remove(conversationId);
        saveCachedMessages(context);
        return true;
    }

    public boolean updateMessage(int messageId, String newText) {
        if (newText == null || newText.trim().isEmpty()) return false;
        for (List<Message> list : messageCache.values()) {
            synchronized (list) {
                for (Message msg : list) {
                    if (msg.getId() == messageId) {
                        if (!TimeUtils.isWithinHours(msg.getCreatedAt(), 1)) {
                            return false;
                        }
                        msg.setMessage(newText.trim());
                        msg.setLastModifiedAt(System.currentTimeMillis());
                        msg.setVersion(msg.getVersion() + 1);
                        saveCachedMessages(context);
                        if (isNetworkAvailable(context)) {
                            FirebaseHelper.getInstance().mergeMessageUpdate(msg.getConversationId(), msg.getId(), msg);
                        }
                        return true;
                    }
                }
            }
        }
        return false;
    }

    public static Message resolveConflict(Message local, Message remote) {
        if (local == null) {
            return remote;
        }
        if (remote == null) {
            return local;
        }

        /*
         * Suppression gagne toujours
         */
        if (local.isDeleted() || remote.isDeleted()) {
            long localDelete = local.getDeletedAt();
            long remoteDelete = remote.getDeletedAt();
            return localDelete >= remoteDelete ? local : remote;
        }

        /*
         * Sinon dernière modification
         */
        return local.getLastModifiedAt() > remote.getLastModifiedAt() ? local : remote;
    }

    public int getUnreadCount(int conversationId, int currentUserId) {
        List<Message> list = messageCache.get(conversationId);
        if (list == null) return 0;
        int unread = 0;
        synchronized (list) {
            for (Message msg : list) {
                if (msg.getSenderId() != currentUserId && !msg.isRead() && !msg.isDeleted()) {
                    unread++;
                }
            }
        }
        return unread;
    }

    public static void clearCaches() {
        messageCache.clear();
        oldestMessageKeysMap.clear();
        pendingMessageIds.clear();
    }
}
