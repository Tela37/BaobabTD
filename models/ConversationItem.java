package td.teladoum.baobab.models;

/**
 * Modèle pour l'affichage d'un élément dans la liste des conversations (Inbox/Messages).
 * Regroupe les informations de l'interlocuteur, le dernier message, le nombre de messages non lus
 * et les drapeaux d'état (privée, épinglée).
 */
public class ConversationItem {

    private int conversationId;
    private int otherUserId;
    private String userName;
    private String lastMessage;
    private String profileImage;
    private int unreadCount;
    private boolean isPrivate;
    private boolean isPinned;
    private boolean isOnline;
    private boolean isTyping;

    private String lastMessageTime;

    public ConversationItem(int conversationId,
                            String userName,
                            String lastMessage,
                            String profileImage,
                            int unreadCount) {
        this(conversationId, -1, userName, lastMessage, profileImage, unreadCount, false, false, null);
    }

    public ConversationItem(int conversationId,
                            int otherUserId,
                            String userName,
                            String lastMessage,
                            String profileImage,
                            int unreadCount,
                            boolean isPrivate,
                            boolean isPinned) {
        this(conversationId, otherUserId, userName, lastMessage, profileImage, unreadCount, isPrivate, isPinned, null);
    }

    public ConversationItem(int conversationId,
                            int otherUserId,
                            String userName,
                            String lastMessage,
                            String profileImage,
                            int unreadCount,
                            boolean isPrivate,
                            boolean isPinned,
                            String lastMessageTime) {
        this.conversationId = conversationId;
        this.otherUserId = otherUserId;
        this.userName = userName;
        this.lastMessage = lastMessage;
        this.profileImage = profileImage;
        this.unreadCount = unreadCount;
        this.isPrivate = isPrivate;
        this.isPinned = isPinned;
        this.lastMessageTime = lastMessageTime;
    }

    public int getConversationId() {
        return conversationId;
    }

    public int getOtherUserId() {
        return otherUserId;
    }

    public String getUserName() {
        return userName == null ? "Utilisateur" : userName;
    }

    public String getLastMessage() {
        return lastMessage == null ? "Aucun message" : lastMessage;
    }

    public String getProfileImage() {
        return profileImage;
    }

    public int getUnreadCount() {
        return unreadCount;
    }

    public boolean isPrivate() {
        return isPrivate;
    }

    public void setPrivate(boolean aPrivate) {
        isPrivate = aPrivate;
    }

    public boolean isPinned() {
        return isPinned;
    }

    public void setPinned(boolean pinned) {
        isPinned = pinned;
    }

    public boolean isOnline() {
        return isOnline;
    }

    public void setOnline(boolean online) {
        isOnline = online;
    }

    public boolean isTyping() {
        return isTyping;
    }

    public void setTyping(boolean typing) {
        isTyping = typing;
    }

    public String getLastMessageTime() {
        return lastMessageTime;
    }
}

