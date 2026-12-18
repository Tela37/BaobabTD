package td.teladoum.baobab.repositories;

import android.content.Context;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import td.teladoum.baobab.firebase.FirebaseHelper;
import td.teladoum.baobab.models.Group;
import td.teladoum.baobab.models.GroupMessage;
import td.teladoum.baobab.models.User;
import td.teladoum.baobab.utils.TimeUtils;


/**
 * Repository Cloud-Native pour la gestion des groupes de discussion exclusivement via Realtime Database.
 */
public class GroupRepository {

    private static final Map<Integer, Group> groupsCache = new ConcurrentHashMap<>();
    private static final Map<Integer, List<GroupMessage>> groupMessagesCache = new ConcurrentHashMap<>();
    private static final Map<Integer, List<Integer>> groupMembersCache = new ConcurrentHashMap<>();
    private final Context context;

    public GroupRepository(Context context) {
        this.context = context != null ? context.getApplicationContext() : null;
    }

    public GroupRepository(Object unused) {
        this.context = null;
    }

    private void enrichGroupMessage(GroupMessage gMsg, int senderId) {
        gMsg.setSenderId(senderId);
        String senderName = "Utilisateur";
        String senderAvatar = null;
        String senderFirebaseUid = null;
        if (context != null) {
            try {
                UserRepository userRepo = new UserRepository(context);
                User u = userRepo.getUserById(senderId);
                if (u != null) {
                    if (u.getName() != null && !u.getName().isEmpty()) {
                        senderName = u.getName();
                    }
                    senderAvatar = u.getProfileImage();
                    senderFirebaseUid = u.getFirebaseUid();
                }
            } catch (Exception ignored) {}
        }
        if (senderFirebaseUid == null || senderFirebaseUid.isEmpty()) {
            try {
                if (FirebaseHelper.getInstance().getAuth().getCurrentUser() != null) {
                    senderFirebaseUid = FirebaseHelper.getInstance().getAuth().getCurrentUser().getUid();
                }
            } catch (Exception ignored) {}
        }
        gMsg.setSenderName(senderName);
        gMsg.setSenderAvatar(senderAvatar);
        gMsg.setFirebaseUid(senderFirebaseUid);
    }

    public long createGroup(String name, String icon, int creatorId, List<Integer> selectedFriendIds) {
        int groupId = (int) (Math.abs((long) (name + "_" + creatorId + "_" + System.currentTimeMillis()).hashCode()) % Integer.MAX_VALUE) + 1;
        String createdAt = TimeUtils.getCurrentLocalDateTime();

        Group group = new Group();
        group.setId(groupId);
        group.setName(name);
        group.setIcon(icon);
        group.setCreatorId(creatorId);
        group.setLocked(false);
        group.setVoiceEnabled(true);
        group.setCreatedAt(createdAt);

        List<Integer> members = Collections.synchronizedList(new ArrayList<>());
        members.add(creatorId);
        if (selectedFriendIds != null) {
            for (int fId : selectedFriendIds) {
                if (fId != creatorId && !members.contains(fId)) {
                    members.add(fId);
                }
            }
        }
        group.setMemberCount(members.size());

        groupsCache.put(groupId, group);
        groupMembersCache.put(groupId, members);

        FirebaseHelper.getInstance().syncGroupToRealtimeDb(group);

        return groupId;
    }

    public List<Group> getUserGroups(int userId) {
        List<Group> list = new ArrayList<>();
        for (Map.Entry<Integer, List<Integer>> entry : groupMembersCache.entrySet()) {
            if (entry.getValue().contains(userId)) {
                Group g = groupsCache.get(entry.getKey());
                if (g != null) list.add(g);
            }
        }
        return list;
    }

    /** Recharge les groupes d'un membre depuis Firebase, puis avertit l'interface. */
    public void syncUserGroupsFromCloud(int userId, Runnable onComplete) {
        if (userId <= 0) {
            if (onComplete != null) onComplete.run();
            return;
        }
        FirebaseHelper.getInstance().getRealtimeDb().getReference("user_groups")
                .child(String.valueOf(userId)).get().addOnCompleteListener(indexTask -> {
                    if (!indexTask.isSuccessful()) {
                        android.util.Log.e("GroupRepository", "Lecture user_groups echouee", indexTask.getException());
                        if (onComplete != null) onComplete.run();
                        return;
                    }
                    java.util.List<com.google.android.gms.tasks.Task<com.google.firebase.database.DataSnapshot>> tasks = new ArrayList<>();
                    java.util.List<com.google.android.gms.tasks.Task<com.google.firebase.database.DataSnapshot>> memberTasks = new ArrayList<>();
                    java.util.List<Integer> groupIds = new ArrayList<>();
                    for (com.google.firebase.database.DataSnapshot item : indexTask.getResult().getChildren()) {
                        Boolean active = item.getValue(Boolean.class);
                        if (!Boolean.TRUE.equals(active)) continue;
                        String key = item.getKey();
                        if (key == null) continue;
                        try {
                            int gid = Integer.parseInt(key);
                            groupIds.add(gid);
                            tasks.add(FirebaseHelper.getInstance().getRealtimeDb()
                                    .getReference("groups").child(key).get());
                            memberTasks.add(FirebaseHelper.getInstance().getRealtimeDb()
                                    .getReference("group_members").child(key).get());
                        } catch (NumberFormatException ignored) { }
                    }
                    java.util.List<com.google.android.gms.tasks.Task<?>> allTasks = new ArrayList<>();
                    allTasks.addAll(tasks);
                    allTasks.addAll(memberTasks);
                    com.google.android.gms.tasks.Tasks.whenAllComplete(allTasks).addOnCompleteListener(done -> {
                        for (int i = 0; i < tasks.size(); i++) {
                            com.google.android.gms.tasks.Task<com.google.firebase.database.DataSnapshot> task = tasks.get(i);
                            if (task.isSuccessful()) {
                                Group group = task.getResult().getValue(Group.class);
                                if (group != null) groupsCache.put(group.getId(), group);
                            } else {
                                android.util.Log.e("GroupRepository", "Lecture groupe echouee", task.getException());
                            }
                            com.google.android.gms.tasks.Task<com.google.firebase.database.DataSnapshot> mt = memberTasks.get(i);
                            if (mt.isSuccessful()) {
                                List<Integer> members = Collections.synchronizedList(new ArrayList<>());
                                for (com.google.firebase.database.DataSnapshot snap : mt.getResult().getChildren()) {
                                    if (Boolean.TRUE.equals(snap.getValue(Boolean.class))) {
                                        try { members.add(Integer.parseInt(snap.getKey())); }
                                        catch (Exception ignored) { }
                                    }
                                }
                                groupMembersCache.put(groupIds.get(i), members);
                            } else {
                                android.util.Log.e("GroupRepository", "Lecture membres echouee", mt.getException());
                            }
                        }
                        if (onComplete != null) onComplete.run();
                    });
                });
    }

    public Group getGroupById(int groupId) {
        return groupsCache.get(groupId);
    }

    public boolean setGroupVoiceEnabled(int groupId, boolean isVoiceEnabled) {
        Group g = groupsCache.get(groupId);
        if (g != null) {
            g.setVoiceEnabled(isVoiceEnabled);
            FirebaseHelper.getInstance().syncGroupToRealtimeDb(g);
            return true;
        }
        return false;
    }

    public boolean isUserAdmin(int groupId, int userId) {
        Group g = groupsCache.get(groupId);
        return g != null && g.getCreatorId() == userId;
    }

    public boolean updateGroupName(int groupId, String newName) {
        Group g = groupsCache.get(groupId);
        if (g != null) {
            g.setName(newName);
            FirebaseHelper.getInstance().syncGroupToRealtimeDb(g);
            return true;
        }
        return false;
    }

    public boolean setGroupLocked(int groupId, boolean isLocked) {
        Group g = groupsCache.get(groupId);
        if (g != null) {
            g.setLocked(isLocked);
            FirebaseHelper.getInstance().syncGroupToRealtimeDb(g);
            return true;
        }
        return false;
    }

    public boolean setGroupBlocked(int groupId, boolean isBlocked) {
        Group g = groupsCache.get(groupId);
        if (g != null) {
            g.setBlocked(isBlocked);
            FirebaseHelper.getInstance().syncGroupToRealtimeDb(g);
            return true;
        }
        return false;
    }

    public boolean setGroupRules(int groupId, String rules) {
        Group g = groupsCache.get(groupId);
        if (g != null) {
            g.setGroupRules(rules);
            FirebaseHelper.getInstance().syncGroupToRealtimeDb(g);
            return true;
        }
        return false;
    }

    public boolean leaveGroup(int groupId, int userId) {
        return removeMemberFromGroup(groupId, userId);
    }

    public boolean reportGroup(int groupId, int userId, String reason) {
        try {
            android.util.Log.d("GroupRepository", "Group " + groupId + " reported by user " + userId + " for reason: " + reason);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public td.teladoum.baobab.models.GroupInfo getGroupInfo(int groupId, int userId) {
        Group g = groupsCache.get(groupId);
        if (g == null) return null;
        List<Integer> members = groupMembersCache.get(groupId);
        int totalMembers = members != null ? members.size() : g.getMemberCount();
        boolean isAdmin = isUserAdmin(groupId, userId);
        return new td.teladoum.baobab.models.GroupInfo(
                groupId,
                totalMembers,
                g.getGroupRules(),
                g.isLocked(),
                g.isBlocked(),
                g.isVoiceEnabled(),
                isAdmin
        );
    }

    public boolean addMemberToGroup(int groupId, int userId) {
        List<Integer> members = groupMembersCache.computeIfAbsent(groupId, k -> Collections.synchronizedList(new ArrayList<>()));
        if (!members.contains(userId)) {
            members.add(userId);
            Group g = groupsCache.get(groupId);
            if (g != null) g.setMemberCount(members.size());
            FirebaseHelper.getInstance().syncGroupMemberToRealtimeDb(groupId, userId, true);
            if (g != null) FirebaseHelper.getInstance().syncGroupToRealtimeDb(g);
            return true;
        }
        return false;
    }

    public boolean removeMemberFromGroup(int groupId, int userId) {
        List<Integer> members = groupMembersCache.get(groupId);
        if (members != null) {
            boolean removed = members.remove(Integer.valueOf(userId));
            Group g = groupsCache.get(groupId);
            if (removed) {
                if (g != null) g.setMemberCount(members.size());
                FirebaseHelper.getInstance().syncGroupMemberToRealtimeDb(groupId, userId, false);
                if (g != null) FirebaseHelper.getInstance().syncGroupToRealtimeDb(g);
            }
            return removed;
        }
        return false;
    }

    public List<User> getGroupMembers(int groupId) {
        List<User> result = new ArrayList<>();
        List<Integer> ids = groupMembersCache.get(groupId);
        if (ids == null || context == null) return result;
        UserRepository users = new UserRepository(context);
        synchronized (ids) {
            for (Integer userId : ids) {
                if (userId == null || userId <= 0) continue;
                User user = users.getUserById(userId);
                if (user != null) result.add(user);
            }
        }
        return result;
    }

    public boolean sendGroupMessage(int groupId, int senderId, String message, String imagePath, Integer replyToMessageId, String replyToText) {
        boolean hasText = message != null && !message.trim().isEmpty();
        boolean hasImage = imagePath != null && !imagePath.trim().isEmpty();
        if (!hasText && !hasImage) return false;

        int msgId = (int) (Math.abs((long) (groupId + "_" + senderId + "_" + System.currentTimeMillis() + "_" + System.nanoTime()).hashCode()) % Integer.MAX_VALUE) + 1;
        String createdAt = TimeUtils.getCurrentLocalDateTime();

        GroupMessage gMsg = new GroupMessage();
        gMsg.setId(msgId);
        gMsg.setGroupId(groupId);
        enrichGroupMessage(gMsg, senderId);
        gMsg.setMessage(hasText ? message.trim() : "");
        gMsg.setImagePath(imagePath);
        gMsg.setCreatedAt(createdAt);
        gMsg.setReplyToMessageId(replyToMessageId);
        gMsg.setReplyToText(replyToText);

        List<GroupMessage> list = groupMessagesCache.computeIfAbsent(groupId, k -> Collections.synchronizedList(new ArrayList<>()));
        list.add(gMsg);

        FirebaseHelper.getInstance().syncGroupMessageToRealtimeDb(groupId, gMsg);

        return true;
    }

    public boolean sendGroupMessage(int groupId, int senderId, String message, String imagePath) {
        return sendGroupMessage(groupId, senderId, message, imagePath, null, null);
    }

    public boolean sendGroupVideoMessage(int groupId, int senderId, String videoPath, Integer replyToMessageId, String replyToText) {
        if (videoPath == null || videoPath.trim().isEmpty()) return false;
        int msgId = (int) (Math.abs((long) (groupId + "_" + senderId + "_" + System.currentTimeMillis() + "_" + System.nanoTime()).hashCode()) % Integer.MAX_VALUE) + 1;
        String createdAt = TimeUtils.getCurrentLocalDateTime();

        GroupMessage gMsg = new GroupMessage();
        gMsg.setId(msgId);
        gMsg.setGroupId(groupId);
        enrichGroupMessage(gMsg, senderId);
        gMsg.setVideoPath(videoPath);
        gMsg.setCreatedAt(createdAt);
        gMsg.setReplyToMessageId(replyToMessageId);
        gMsg.setReplyToText(replyToText);

        List<GroupMessage> list = groupMessagesCache.computeIfAbsent(groupId, k -> Collections.synchronizedList(new ArrayList<>()));
        list.add(gMsg);

        FirebaseHelper.getInstance().syncGroupMessageToRealtimeDb(groupId, gMsg);
        return true;
    }

    public boolean sendGroupVideoMessage(int groupId, int senderId, String videoPath) {
        return sendGroupVideoMessage(groupId, senderId, videoPath, null, null);
    }

    public boolean sendGroupAudioMessage(int groupId, int senderId, String audioPath, Integer replyToMessageId, String replyToText) {
        return sendGroupAudioMessage(groupId, senderId, audioPath, replyToMessageId, replyToText, null);
    }

    public boolean sendGroupAudioMessage(int groupId, int senderId, String audioPath, Integer replyToMessageId, String replyToText, List<Integer> waveform) {
        if (audioPath == null || audioPath.trim().isEmpty()) return false;
        int msgId = (int) (Math.abs((long) (groupId + "_" + senderId + "_" + System.currentTimeMillis() + "_" + System.nanoTime()).hashCode()) % Integer.MAX_VALUE) + 1;
        String createdAt = TimeUtils.getCurrentLocalDateTime();

        GroupMessage gMsg = new GroupMessage();
        gMsg.setId(msgId);
        gMsg.setGroupId(groupId);
        enrichGroupMessage(gMsg, senderId);
        gMsg.setAudioPath(audioPath);
        gMsg.setCreatedAt(createdAt);
        gMsg.setReplyToMessageId(replyToMessageId);
        gMsg.setReplyToText(replyToText);
        gMsg.setWaveform(waveform);

        List<GroupMessage> list = groupMessagesCache.computeIfAbsent(groupId, k -> Collections.synchronizedList(new ArrayList<>()));
        list.add(gMsg);

        FirebaseHelper.getInstance().syncGroupMessageToRealtimeDb(groupId, gMsg);
        return true;
    }

    public boolean sendGroupAudioMessage(int groupId, int senderId, String audioPath) {
        return sendGroupAudioMessage(groupId, senderId, audioPath, null, null);
    }

    public boolean sendGroupFileMessage(int groupId, int senderId, String filePath, String fileName, Integer replyToMessageId, String replyToText) {
        if (filePath == null || filePath.trim().isEmpty()) return false;
        int msgId = (int) (Math.abs((long) (groupId + "_" + senderId + "_" + System.currentTimeMillis() + "_" + System.nanoTime()).hashCode()) % Integer.MAX_VALUE) + 1;
        String createdAt = TimeUtils.getCurrentLocalDateTime();

        GroupMessage gMsg = new GroupMessage();
        gMsg.setId(msgId);
        gMsg.setGroupId(groupId);
        enrichGroupMessage(gMsg, senderId);
        gMsg.setFilePath(filePath);
        gMsg.setFileName(fileName != null ? fileName : "Document.pdf");
        gMsg.setCreatedAt(createdAt);
        gMsg.setReplyToMessageId(replyToMessageId);
        gMsg.setReplyToText(replyToText);

        List<GroupMessage> list = groupMessagesCache.computeIfAbsent(groupId, k -> Collections.synchronizedList(new ArrayList<>()));
        list.add(gMsg);

        FirebaseHelper.getInstance().syncGroupMessageToRealtimeDb(groupId, gMsg);
        return true;
    }

    public boolean sendGroupCallMessage(int groupId, int senderId, String callType, String callStatus, long durationSeconds) {
        int msgId = (int) (Math.abs((long) (groupId + "_" + senderId + "_" + System.currentTimeMillis() + "_" + System.nanoTime()).hashCode()) % Integer.MAX_VALUE) + 1;
        String createdAt = TimeUtils.getCurrentLocalDateTime();

        GroupMessage msg = new GroupMessage();
        msg.setId(msgId);
        msg.setGroupId(groupId);
        enrichGroupMessage(msg, senderId);
        msg.setMessage("");
        msg.setCreatedAt(createdAt);
        msg.setCallMessage(true);
        msg.setVideoCall("VIDEO".equalsIgnoreCase(callType));
        msg.setCallStatus(callStatus);
        msg.setCallDurationSeconds((int) durationSeconds);

        List<GroupMessage> list = groupMessagesCache.computeIfAbsent(groupId, k -> Collections.synchronizedList(new ArrayList<>()));
        list.add(msg);

        try {
            FirebaseHelper.getInstance().syncGroupMessageToRealtimeDb(groupId, msg);
        } catch (Exception ignored) {}
        return true;
    }

    public boolean sendGroupFileMessage(int groupId, int senderId, String filePath, String fileName) {
        return sendGroupFileMessage(groupId, senderId, filePath, fileName, null, null);
    }

    public boolean clearGroupMessages(int groupId) {
        groupMessagesCache.remove(groupId);
        return true;
    }

    public boolean deleteGroupMessage(int groupId, int messageId, int userId) {
        List<GroupMessage> list = groupMessagesCache.get(groupId);
        if (list == null) return false;
        synchronized (list) {
            for (GroupMessage gMsg : list) {
                if (gMsg.getId() == messageId) {
                    if (gMsg.isDeleted()) {
                        return true;
                    }
                    boolean isAdmin = isUserAdmin(groupId, userId);
                    if (gMsg.getSenderId() != userId && !isAdmin) {
                        return false;
                    }
                    if (!isAdmin && !TimeUtils.isWithinHours(gMsg.getCreatedAt(), 10)) {
                        return false;
                    }
                    gMsg.setDeleted(true);
                    long deletedAt = System.currentTimeMillis();
                    gMsg.setDeletedAt(deletedAt);
                    gMsg.setLastModifiedAt(deletedAt);
                    gMsg.setVersion(gMsg.getVersion() + 1);
                    gMsg.setDeletionSynced(false);
                    gMsg.setMessage("Ce message a été supprimé 🚫");
                    gMsg.setImagePath(null);
                    gMsg.setVideoPath(null);
                    gMsg.setAudioPath(null);
                    gMsg.setFilePath(null);
                    gMsg.setReaction(null);
                    FirebaseHelper.getInstance().syncGroupMessageDeletion(groupId, messageId, deletedAt);
                    gMsg.setDeletionSynced(true);
                    return true;
                }
            }
        }
        return false;
    }

    public boolean deleteGroupMessageForMe(int groupId, int messageId) {
        List<GroupMessage> list = groupMessagesCache.get(groupId);
        if (list != null) {
            synchronized (list) {
                list.removeIf(m -> m.getId() == messageId);
            }
            return true;
        }
        return false;
    }

    public boolean toggleLikeGroupMessage(int groupMessageId, int userId) {
        for (List<GroupMessage> list : groupMessagesCache.values()) {
            synchronized (list) {
                for (GroupMessage gMsg : list) {
                    if (gMsg.getId() == groupMessageId) {
                        String newReaction = "👍".equals(gMsg.getReaction()) ? null : "👍";
                        gMsg.setReaction(newReaction);
                        gMsg.setLastModifiedAt(System.currentTimeMillis());
                        gMsg.setVersion(gMsg.getVersion() + 1);
                        int groupId = gMsg.getGroupId();
                        FirebaseHelper.getInstance().mergeGroupMessageUpdate(groupId, gMsg.getId(), gMsg);
                        return true;
                    }
                }
            }
        }
        return false;
    }

    public boolean setGroupMessageReaction(int groupId, int messageId, int userId, String reaction) {
        List<GroupMessage> list = groupMessagesCache.get(groupId);
        if (list == null) return false;
        synchronized (list) {
            for (GroupMessage gMsg : list) {
                if (gMsg.getId() == messageId) {
                    gMsg.setReaction(reaction);
                    gMsg.setLastModifiedAt(System.currentTimeMillis());
                    gMsg.setVersion(gMsg.getVersion() + 1);
                    FirebaseHelper.getInstance().mergeGroupMessageUpdate(groupId, gMsg.getId(), gMsg);
                    return true;
                }
            }
        }
        return false;
    }

    public boolean updateGroupMessage(int groupId, int messageId, int userId, String newText) {
        if (newText == null || newText.trim().isEmpty()) return false;
        List<GroupMessage> list = groupMessagesCache.get(groupId);
        if (list == null) return false;
        synchronized (list) {
            for (GroupMessage gMsg : list) {
                if (gMsg.getId() == messageId) {
                    boolean isAdmin = isUserAdmin(groupId, userId);
                    if (gMsg.getSenderId() != userId && !isAdmin) {
                        return false;
                    }
                    gMsg.setMessage(newText.trim());
                    gMsg.setLastModifiedAt(System.currentTimeMillis());
                    gMsg.setVersion(gMsg.getVersion() + 1);
                    FirebaseHelper.getInstance().mergeGroupMessageUpdate(groupId, gMsg.getId(), gMsg);
                    return true;
                }
            }
        }
        return false;
    }

    public List<GroupMessage> getGroupMessages(int groupId, int currentUserId) {
        List<GroupMessage> list = groupMessagesCache.get(groupId);
        if (list == null) return new ArrayList<>();
        List<GroupMessage> copy = new ArrayList<>(list);
        copy.sort((g1, g2) -> {
            String t1 = g1 != null && g1.getCreatedAt() != null ? g1.getCreatedAt() : "";
            String t2 = g2 != null && g2.getCreatedAt() != null ? g2.getCreatedAt() : "";
            int cmp = t1.compareTo(t2);
            if (cmp != 0) return cmp;
            int id1 = g1 != null ? g1.getId() : 0;
            int id2 = g2 != null ? g2.getId() : 0;
            return Integer.compare(id1, id2);
        });
        return copy;
    }

    public GroupMessage getGroupMessageById(int groupId, int messageId) {
        List<GroupMessage> messages = getGroupMessages(groupId, 0);
        for (GroupMessage message : messages) {
            if (message.getId() == messageId) {
                return message;
            }
        }
        return null;
    }

    private static final Map<Integer, com.google.firebase.database.ValueEventListener> groupMessageListenersMap = new ConcurrentHashMap<>();

    public void loadGroupMessagesFromCloud(int groupId, Runnable onComplete) {
        if (groupId <= 0) {
            if (onComplete != null) onComplete.run();
            return;
        }

        com.google.firebase.database.DatabaseReference ref = FirebaseHelper.getInstance().getRealtimeDb()
                .getReference("group_messages")
                .child(String.valueOf(groupId));

        if (!groupMessageListenersMap.containsKey(groupId)) {
            com.google.firebase.database.ValueEventListener listener = new com.google.firebase.database.ValueEventListener() {
                @Override
                public void onDataChange(@androidx.annotation.NonNull com.google.firebase.database.DataSnapshot snapshot) {
                    List<GroupMessage> fetched = Collections.synchronizedList(new ArrayList<>());
                    for (com.google.firebase.database.DataSnapshot snap : snapshot.getChildren()) {
                        GroupMessage gMsg = snap.getValue(GroupMessage.class);
                        if (gMsg != null) {
                            fetched.add(gMsg);
                        }
                    }
                    fetched.sort((g1, g2) -> {
                        String t1 = g1 != null && g1.getCreatedAt() != null ? g1.getCreatedAt() : "";
                        String t2 = g2 != null && g2.getCreatedAt() != null ? g2.getCreatedAt() : "";
                        int cmp = t1.compareTo(t2);
                        if (cmp != 0) return cmp;
                        int id1 = g1 != null ? g1.getId() : 0;
                        int id2 = g2 != null ? g2.getId() : 0;
                        return Integer.compare(id1, id2);
                    });
                    groupMessagesCache.put(groupId, fetched);
                    if (onComplete != null) {
                        onComplete.run();
                    }
                }

                @Override
                public void onCancelled(@androidx.annotation.NonNull com.google.firebase.database.DatabaseError error) {
                    android.util.Log.e("GroupRepository", "Messages du groupe : lecture interdite ou echouee", error.toException());
                    stopListeningGroupMessages(groupId);
                    if (onComplete != null) onComplete.run();
                }
            };
            groupMessageListenersMap.put(groupId, listener);
            ref.addValueEventListener(listener);
        } else {
            if (onComplete != null) {
                onComplete.run();
            }
        }
    }

    /** Detache le listener afin qu'un ancien ViewModel ne monopolise pas les mises a jour. */
    public void stopListeningGroupMessages(int groupId) {
        com.google.firebase.database.ValueEventListener listener = groupMessageListenersMap.remove(groupId);
        if (listener != null) {
            FirebaseHelper.getInstance().getRealtimeDb()
                    .getReference("group_messages").child(String.valueOf(groupId))
                    .removeEventListener(listener);
        }
    }

    public static void clearCaches() {
        groupsCache.clear();
        groupMessagesCache.clear();
        groupMembersCache.clear();
        groupMessageListenersMap.clear();
    }
}

