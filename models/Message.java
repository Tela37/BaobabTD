package td.teladoum.baobab.models;

/**
 * Modèle représentant un message échangé dans une discussion.
 * Contient le texte, l'image éventuelle, le statut de lecture/livraison,
 * les informations de réponse (Quote Reply), la réaction émoji et l'état de suppression douce (isDeleted).
 */
public class Message {

    private int id;
    private int conversationId;
    private int senderId;

    private String message;
    private String imagePath;
    private String videoPath;
    private String audioPath;
    private String createdAt;

    private boolean isRead;
    private boolean isDelivered;
    private boolean isDeleted;
    private boolean isPinned;

    private boolean isCallMessage;
    private boolean isVideoCall;
    private String callStatus;
    private int callDurationSeconds;

    // Réponse à un message spécifique (Quote Reply)
    private Integer replyToMessageId;
    private String replyToText;

    // Réaction émoji (ex: ❤️, 😂, 👍)
    private String reaction;

    // Amplitudes de la forme d'onde (waveform) du message vocal
    private java.util.List<Integer> waveform;

    public Message() {
    }

    public Message(int id,
                   int conversationId,
                   int senderId,
                   String message,
                   String createdAt) {
        this.id = id;
        this.conversationId = conversationId;
        this.senderId = senderId;
        this.message = message;
        this.createdAt = createdAt;
    }

    public Message(int id,
                   int conversationId,
                   int senderId,
                   String message,
                   String imagePath,
                   String createdAt,
                   boolean isRead,
                   boolean isDelivered,
                   Integer replyToMessageId,
                   String replyToText,
                   String reaction,
                   boolean isDeleted) {
        this.id = id;
        this.conversationId = conversationId;
        this.senderId = senderId;
        this.message = message;
        this.imagePath = imagePath;
        this.createdAt = createdAt;
        this.isRead = isRead;
        this.isDelivered = isDelivered;
        this.replyToMessageId = replyToMessageId;
        this.replyToText = replyToText;
        this.reaction = reaction;
        this.isDeleted = isDeleted;
    }

    public int getId() {
        return id;
    }

    public int getConversationId() {
        return conversationId;
    }

    public int getSenderId() {
        return senderId;
    }

    public String getMessage() {
        return message;
    }

    public String getImagePath() {
        return imagePath;
    }

    public String getVideoPath() {
        return videoPath;
    }

    public String getAudioPath() {
        return audioPath;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public boolean isRead() {
        return isRead;
    }

    public boolean isDelivered() {
        return isDelivered;
    }

    public boolean isDeleted() {
        return isDeleted;
    }

    public Integer getReplyToMessageId() {
        return replyToMessageId;
    }

    public String getReplyToText() {
        return replyToText;
    }

    public String getReaction() {
        return reaction;
    }

    public void setId(int id) {
        this.id = id;
    }

    public void setConversationId(int conversationId) {
        this.conversationId = conversationId;
    }

    public void setSenderId(int senderId) {
        this.senderId = senderId;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public void setImagePath(String imagePath) {
        this.imagePath = imagePath;
    }

    public void setVideoPath(String videoPath) {
        this.videoPath = videoPath;
    }

    public void setAudioPath(String audioPath) {
        this.audioPath = audioPath;
    }

    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }

    public void setRead(boolean read) {
        isRead = read;
    }

    public void setDelivered(boolean delivered) {
        isDelivered = delivered;
    }

    public void setDeleted(boolean deleted) {
        isDeleted = deleted;
    }

    public void setReplyToMessageId(Integer replyToMessageId) {
        this.replyToMessageId = replyToMessageId;
    }

    public void setReplyToText(String replyToText) {
        this.replyToText = replyToText;
    }

    public void setReaction(String reaction) {
        this.reaction = reaction;
    }

    public boolean isPinned() {
        return isPinned;
    }

    public void setPinned(boolean pinned) {
        isPinned = pinned;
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

    private long lastModifiedAt;
    private long deletedAt;
    private boolean deletionSynced;
    private long version;

    public String getFirebaseUid() {
        return firebaseUid;
    }

    public void setFirebaseUid(String firebaseUid) {
        this.firebaseUid = firebaseUid;
    }

    public long getLastModifiedAt() {
        return lastModifiedAt;
    }

    public void setLastModifiedAt(long lastModifiedAt) {
        this.lastModifiedAt = lastModifiedAt;
    }

    public long getDeletedAt() {
        return deletedAt;
    }

    public void setDeletedAt(long deletedAt) {
        this.deletedAt = deletedAt;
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
}
