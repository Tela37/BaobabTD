package td.teladoum.baobab.utils;
/** Etat local, uniquement valable pour le processus actuellement visible. */
public final class ChatStateManager {
    private static volatile boolean chatVisible;
    private static volatile int activeConversationId = -1;
    private static volatile int activeGroupId = -1;
    private static volatile boolean rotating;
    private ChatStateManager() {}
    public static synchronized void enterChat(int id) {
        chatVisible = id > 0;
        activeConversationId = id > 0 ? id : -1;
        activeGroupId = -1;
    }
    public static synchronized void enterGroupChat(int id) {
        chatVisible = id > 0;
        activeGroupId = id > 0 ? id : -1;
        activeConversationId = -1;
    }
    public static synchronized void leaveChat() {
        chatVisible = false;
        activeConversationId = -1;
        activeGroupId = -1;
    }
    public static boolean isChatVisible() { return chatVisible; }
    public static int getActiveConversationId() { return activeConversationId; }
    public static int getActiveGroupId() { return activeGroupId; }
    public static boolean isConversationActive(int id) {
        return id > 0 && chatVisible && activeConversationId == id
                && AppForegroundManager.isChatActivityVisible();
    }
    public static boolean isGroupActive(int id) {
        return id > 0 && chatVisible && activeGroupId == id
                && AppForegroundManager.isGroupChatActivityVisible();
    }
    public static boolean shouldShowChatNotification(int id) {
        return !AppForegroundManager.isMessageActivityVisible()
                && !isConversationActive(id);
    }
    public static boolean shouldShowGroupNotification(int id) { return !isGroupActive(id); }
    public static void setRotating(boolean value) { rotating = value; }
    public static boolean isRotating() { return rotating; }
}
