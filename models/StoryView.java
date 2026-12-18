package td.teladoum.baobab.models;

/**
 * Modèle représentant le visionnage d'une story par un utilisateur, incluant l'horodatage.
 */
public class StoryView {

    private int userId;
    private long viewedAt;

    public StoryView() {
    }

    public StoryView(int userId, long viewedAt) {
        this.userId = userId;
        this.viewedAt = viewedAt;
    }

    public int getUserId() {
        return userId;
    }

    public void setUserId(int userId) {
        this.userId = userId;
    }

    public long getViewedAt() {
        return viewedAt;
    }

    public void setViewedAt(long viewedAt) {
        this.viewedAt = viewedAt;
    }
}
