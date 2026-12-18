package td.teladoum.baobab.utils;

public class ChatStateManager {

    private static boolean chatVisible = false;
    private static int activeConversationId = -1;
    private static int activeGroupId = -1;
    private static boolean rotating = false;

    public static void enterChat(int conversationId) {
        chatVisible = true;
        activeConversationId = conversationId;
        activeGroupId = -1;
    }

    public static void enterGroupChat(int groupId) {
        chatVisible = true;
        activeGroupId = groupId;
        activeConversationId = -1;
    }

    public static void leaveChat() {
        chatVisible = false;
        activeConversationId = -1;
        activeGroupId = -1;
    }

    public static boolean isChatVisible() {
        return chatVisible;
    }

    public static int getActiveConversationId() {
        return activeConversationId;
    }

    public static int getActiveGroupId() {
        return activeGroupId;
    }

    public static void setRotating(boolean value) {
        rotating = value;
    }

    public static boolean isRotating() {
        return rotating;
    }
}
