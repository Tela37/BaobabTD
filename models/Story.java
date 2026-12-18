package td.teladoum.baobab.models;

/**
 * Modèle représentant une story éphémère (publiée pour 24 heures).
 */
public class Story {

    public static final String VISIBILITY_PUBLIC = "PUBLIC";
    public static final String VISIBILITY_FRIENDS = "FRIENDS";
    public static final String VISIBILITY_CLOSE_FRIENDS = "CLOSE_FRIENDS";
    public static final String VISIBILITY_ONLY_ME = "ONLY_ME";

    private int id;
    private int userId;
    private String userName;
    private String userAvatar;
    private String imagePath;
    private String caption;
    private String createdAt;

    private long expireAt;
    private boolean archived;
    private String visibility = VISIBILITY_FRIENDS;

    // Musique de fond
    private String musicTitle;
    private String musicUrl;

    public Story() {
        // Ne pas calculer une nouvelle expiration pendant la lecture Firebase.
        // La valeur persistante sera fournie par setExpireAt().
        this.expireAt = 0L;
        this.archived = false;
        this.visibility = null;
    }

    public Story(int id, int userId, String userName, String userAvatar, String imagePath, String caption, String createdAt) {
        this.id = id;
        this.userId = userId;
        this.userName = userName;
        this.userAvatar = userAvatar;
        this.imagePath = imagePath;
        this.caption = caption;
        this.createdAt = createdAt;
        this.expireAt = System.currentTimeMillis() + (24L * 60 * 60 * 1000);
        this.archived = false;
        this.visibility = VISIBILITY_FRIENDS;
    }

    public int getId() {
        return id;
    }

    public int getUserId() {
        return userId;
    }

    public String getUserName() {
        return userName;
    }

    public String getUserAvatar() {
        return userAvatar;
    }

    public String getImagePath() {
        return imagePath;
    }

    public String getCaption() {
        return caption;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public long getExpireAt() {
        // Une expiration absente ne doit jamais prolonger implicitement une story.
        return expireAt;
    }

    public void setExpireAt(long expireAt) {
        this.expireAt = expireAt;
    }

    public boolean isArchived() {
        return archived;
    }

    public void setArchived(boolean archived) {
        this.archived = archived;
    }

    public String getVisibility() {
        return normalizePrivacy(privacy != null ? privacy : visibility);
    }

    public void setVisibility(String visibility) {
        String normalized = normalizePrivacy(visibility);
        this.visibility = normalized;
    }

    /** Les valeurs inconnues restent privees par defaut. */
    private static String normalizePrivacy(String value) {
        if (VISIBILITY_PUBLIC.equalsIgnoreCase(value)) return VISIBILITY_PUBLIC;
        if (VISIBILITY_CLOSE_FRIENDS.equalsIgnoreCase(value)) return VISIBILITY_CLOSE_FRIENDS;
        if (VISIBILITY_ONLY_ME.equalsIgnoreCase(value)) return VISIBILITY_ONLY_ME;
        return VISIBILITY_FRIENDS;
    }

    public boolean isExpired() {
        return System.currentTimeMillis() >= getExpireAt();
    }

    public long getRemainingTimeMillis() {
        return Math.max(0, getExpireAt() - System.currentTimeMillis());
    }

    public void setId(int id) {
        this.id = id;
    }

    public void setUserId(int userId) {
        this.userId = userId;
    }

    public void setUserName(String userName) {
        this.userName = userName;
    }

    public void setUserAvatar(String userAvatar) {
        this.userAvatar = userAvatar;
    }

    public void setImagePath(String imagePath) {
        this.imagePath = imagePath;
    }

    public void setCaption(String caption) {
        this.caption = caption;
    }

    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }

    /**
     * Obtient le titre de la musique de fond associée à la story.
     * @return Le titre de la musique.
     */
    public String getMusicTitle() {
        return musicTitle;
    }

    /**
     * Définit le titre de la musique de fond.
     * @param musicTitle Le titre de la musique.
     */
    public void setMusicTitle(String musicTitle) {
        this.musicTitle = musicTitle;
    }

    /**
     * Obtient l'URL ou le chemin audio de la musique de fond.
     * @return L'URL ou le chemin audio.
     */
    public String getMusicUrl() {
        return musicUrl;
    }

    /**
     * Définit le chemin audio de la musique de fond.
     * @param musicUrl L'URL audio.
     */
    public void setMusicUrl(String musicUrl) {
        this.musicUrl = musicUrl;
    }

    private String firebaseUid;

    public String getFirebaseUid() {
        return firebaseUid;
    }

    public void setFirebaseUid(String firebaseUid) {
        this.firebaseUid = firebaseUid;
    }

    private String privacy;
    private java.util.List<Integer> allowedUserIds;

    private int viewsCount;
    private java.util.Map<String, StoryView> views;

    public String getPrivacy() {
        return normalizePrivacy(privacy != null ? privacy : visibility);
    }

    public void setPrivacy(String privacy) {
        String normalized = normalizePrivacy(privacy);
        this.privacy = normalized;
    }

    public java.util.List<Integer> getAllowedUserIds() {
        return allowedUserIds;
    }

    public void setAllowedUserIds(java.util.List<Integer> allowedUserIds) {
        this.allowedUserIds = allowedUserIds == null ? null : new java.util.ArrayList<>(allowedUserIds);
    }

    public int getViewsCount() {
        return viewsCount;
    }

    public void setViewsCount(int viewsCount) {
        this.viewsCount = viewsCount;
    }

    public java.util.Map<String, StoryView> getViews() {
        return views;
    }

    public void setViews(java.util.Map<String, StoryView> views) {
        this.views = views;
        if (views != null) {
            this.viewsCount = views.size();
        }
    }
}
