package td.teladoum.baobab.models;

/**
 * Modèle représentant un message au sein d'un groupe.
 * Inclut l'auteur (nom et avatar) et le contenu du message (texte/image).
 */
public class GroupMessage {

    private int id;
    private int groupId;
    private int senderId;
    private String senderName;
    private String senderAvatar;
    private String message;
    private String imagePath;
    private String videoPath;
    private String audioPath;
    private String filePath;
    private String fileName;
    private int likesCount;
    private boolean isLikedByCurrentUser;
    private String reaction;
    private String createdAt;

    // Réponse ciblée (Quote Reply)
    private Integer replyToMessageId;
    private String replyToText;
    private boolean isPinned;
    private boolean isDeleted;

    private boolean isCallMessage;
    private boolean isVideoCall;
    private String callStatus;
    private int callDurationSeconds;

    // Amplitudes de la forme d'onde (waveform) du message vocal
    private java.util.List<Integer> waveform;

    public GroupMessage() {
    }

    public GroupMessage(int id, int groupId, int senderId, String senderName, String senderAvatar, String message, String imagePath, String createdAt) {
        this.id = id;
        this.groupId = groupId;
        this.senderId = senderId;
        this.senderName = senderName;
        this.senderAvatar = senderAvatar;
        this.message = message;
        this.imagePath = imagePath;
        this.createdAt = createdAt;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public int getGroupId() {
        return groupId;
    }

    public void setGroupId(int groupId) {
        this.groupId = groupId;
    }

    public int getSenderId() {
        return senderId;
    }

    public void setSenderId(int senderId) {
        this.senderId = senderId;
    }

    public String getSenderName() {
        return senderName != null ? senderName : "Membre";
    }

    public void setSenderName(String senderName) {
        this.senderName = senderName;
    }

    public String getSenderAvatar() {
        return senderAvatar;
    }

    public void setSenderAvatar(String senderAvatar) {
        this.senderAvatar = senderAvatar;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public String getImagePath() {
        return imagePath;
    }

    public void setImagePath(String imagePath) {
        this.imagePath = imagePath;
    }

    public String getVideoPath() {
        return videoPath;
    }

    public void setVideoPath(String videoPath) {
        this.videoPath = videoPath;
    }

    public String getAudioPath() {
        return audioPath;
    }

    public void setAudioPath(String audioPath) {
        this.audioPath = audioPath;
    }

    public String getFilePath() {
        return filePath;
    }

    public void setFilePath(String filePath) {
        this.filePath = filePath;
    }

    public String getFileName() {
        return fileName != null ? fileName : "Document.pdf";
    }

    public void setFileName(String fileName) {
        this.fileName = fileName;
    }

    public int getLikesCount() {
        return likesCount;
    }

    public void setLikesCount(int likesCount) {
        this.likesCount = likesCount;
    }

    public boolean isLikedByCurrentUser() {
        return isLikedByCurrentUser;
    }

    public void setLikedByCurrentUser(boolean likedByCurrentUser) {
        isLikedByCurrentUser = likedByCurrentUser;
    }

    public String getReaction() {
        return reaction;
    }

    public void setReaction(String reaction) {
        this.reaction = reaction;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }

    public Integer getReplyToMessageId() {
        return replyToMessageId;
    }

    public void setReplyToMessageId(Integer replyToMessageId) {
        this.replyToMessageId = replyToMessageId;
    }

    public String getReplyToText() {
        return replyToText;
    }

    public void setReplyToText(String replyToText) {
        this.replyToText = replyToText;
    }

    public boolean isPinned() {
        return isPinned;
    }

    public void setPinned(boolean pinned) {
        isPinned = pinned;
    }

    public boolean isDeleted() {
        return isDeleted;
    }

    public void setDeleted(boolean deleted) {
        isDeleted = deleted;
    }

    public boolean isCallMessage() {
        return isCallMessage;
    }

    public void setCallMessage(boolean callMessage) {
        isCallMessage = callMessage;
    }

    public boolean isVideoCall() {
        return isVideoCall;
    }

    public void setVideoCall(boolean videoCall) {
        isVideoCall = videoCall;
    }

    public String getCallStatus() {
        return callStatus;
    }

    public void setCallStatus(String callStatus) {
        this.callStatus = callStatus;
    }

    public int getCallDurationSeconds() {
        return callDurationSeconds;
    }

    public void setCallDurationSeconds(int callDurationSeconds) {
        this.callDurationSeconds = callDurationSeconds;
    }

    public java.util.List<Integer> getWaveform() {
        return waveform;
    }

    public void setWaveform(java.util.List<Integer> waveform) {
        this.waveform = waveform;
    }

    private String firebaseUid;
    private boolean deletionSynced;
    private long version;
    private long deletedAt;
    private long lastModifiedAt;

    public String getFirebaseUid() {
        return firebaseUid;
    }

    public void setFirebaseUid(String firebaseUid) {
        this.firebaseUid = firebaseUid;
    }

    public boolean isDeletionSynced() {
        return deletionSynced;
    }

    public void setDeletionSynced(boolean deletionSynced) {
        this.deletionSynced = deletionSynced;
    }

    public long getVersion() {
        return version;
    }

    public void setVersion(long version) {
        this.version = version;
    }

    public long getDeletedAt() {
        return deletedAt;
    }

    public void setDeletedAt(long deletedAt) {
        this.deletedAt = deletedAt;
    }

    public long getLastModifiedAt() {
        return lastModifiedAt;
    }

    public void setLastModifiedAt(long lastModifiedAt) {
        this.lastModifiedAt = lastModifiedAt;
    }
}

