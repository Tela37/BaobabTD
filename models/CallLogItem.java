package td.teladoum.baobab.models;

public class CallLogItem {
    public int id;
    public int currentUserId;
    public int targetUserId;
    public String targetName;
    public String targetAvatar;
    public boolean isVideoCall;
    public String createdAt;
    public String currentUserFirebaseUid;
    public String targetUserFirebaseUid;

    public CallLogItem() {}

    public CallLogItem(int currentUserId, int targetUserId, String targetName, String targetAvatar, boolean isVideoCall, String createdAt) {
        this.id = Math.abs((currentUserId + "_" + targetUserId + "_" + System.currentTimeMillis() + "_" + System.nanoTime()).hashCode());
        this.currentUserId = currentUserId;
        this.targetUserId = targetUserId;
        this.targetName = targetName;
        this.targetAvatar = targetAvatar;
        this.isVideoCall = isVideoCall;
        this.createdAt = createdAt != null ? createdAt : td.teladoum.baobab.utils.TimeUtils.getCurrentLocalDateTime();
    }
}
