package td.teladoum.baobab.models;

public class MentionUser {
    private final int userId;
    private final String username;
    private final String avatar;

    public MentionUser(int userId, String username, String avatar) {
        this.userId = userId;
        this.username = username;
        this.avatar = avatar;
    }

    public int getUserId() {
        return userId;
    }

    public String getUsername() {
        return username;
    }

    public String getAvatar() {
        return avatar;
    }

    @Override
    public String toString() {
        return "@" + username;
    }
}
