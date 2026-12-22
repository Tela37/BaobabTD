package td.teladoum.baobab.models;

import java.util.HashMap;
import java.util.Map;

/**
 * Modèle représentant un commentaire ou une réponse sur une publication.
 * Évolué pour intégrer la suppression logique, l'édition, le versioning, l'épinglage et les réactions riches Facebook.
 */
public class Comment {

    private int id;
    private int postId;
    private Integer parentId;
    private int userId;
    private String authorName;
    private String authorProfileImage;
    private String content;
    private String imagePath;
    private int likesCount;
    private boolean isLikedByCurrentUser;
    private String userReactionType;
    private String createdAt;
    private int reportCount = 0;
    private Integer imageIndex = -1;
    private String firebaseUid;

    // Nouveaux champs Facebook-style & Résolution de conflits
    private boolean deleted;
    private long deletedAt;
    private long lastModifiedAt;
    private long version = 1L;
    private boolean edited;
    private boolean pinned;
    private Integer rootCommentId;
    private int depth;
    private String parentAuthorName;
    private Map<String, Integer> reactionCounts = new HashMap<>();

    public Comment() {
    }

    public Comment(int id,
                   int postId,
                   Integer parentId,
                   int userId,
                   String authorName,
                   String authorProfileImage,
                   String content,
                   int likesCount,
                   boolean isLikedByCurrentUser,
                   String createdAt) {
        this.id = id;
        this.postId = postId;
        this.parentId = parentId;
        this.userId = userId;
        this.authorName = authorName;
        this.authorProfileImage = authorProfileImage;
        this.content = content;
        this.likesCount = likesCount;
        this.isLikedByCurrentUser = isLikedByCurrentUser;
        this.createdAt = createdAt;
        this.lastModifiedAt = System.currentTimeMillis();
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public int getPostId() {
        return postId;
    }

    public void setPostId(int postId) {
        this.postId = postId;
    }

    public Integer getParentId() {
        return parentId;
    }

    public void setParentId(Integer parentId) {
        this.parentId = parentId;
    }

    public int getUserId() {
        return userId;
    }

    public void setUserId(int userId) {
        this.userId = userId;
    }

    public String getAuthorName() {
        return authorName;
    }

    public void setAuthorName(String authorName) {
        this.authorName = authorName;
    }

    public String getAuthorProfileImage() {
        return authorProfileImage;
    }

    public void setAuthorProfileImage(String authorProfileImage) {
        this.authorProfileImage = authorProfileImage;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
        this.edited = true;
        this.lastModifiedAt = System.currentTimeMillis();
        this.version++;
    }

    public String getImagePath() {
        return imagePath;
    }

    public void setImagePath(String imagePath) {
        this.imagePath = imagePath;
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

    public String getUserReactionType() {
        return userReactionType;
    }

    public void setUserReactionType(String userReactionType) {
        this.userReactionType = userReactionType;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }

    public int getReportCount() {
        return reportCount;
    }

    public void setReportCount(int reportCount) {
        this.reportCount = reportCount;
    }

    public int getImageIndex() {
        return imageIndex != null ? imageIndex : -1;
    }

    public void setImageIndex(Integer imageIndex) {
        this.imageIndex = imageIndex;
    }

    public String getFirebaseUid() {
        return firebaseUid;
    }

    public void setFirebaseUid(String firebaseUid) {
        this.firebaseUid = firebaseUid;
    }

    public boolean isDeleted() {
        return deleted;
    }

    public void setDeleted(boolean deleted) {
        this.deleted = deleted;
        if (deleted) {
            this.deletedAt = System.currentTimeMillis();
            this.content = "Commentaire supprimé";
        }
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

    public long getVersion() {
        return version;
    }

    public void setVersion(long version) {
        this.version = version;
    }

    public boolean isEdited() {
        return edited;
    }

    public void setEdited(boolean edited) {
        this.edited = edited;
    }

    public boolean isPinned() {
        return pinned;
    }

    public void setPinned(boolean pinned) {
        this.pinned = pinned;
    }

    public Map<String, Integer> getReactionCounts() {
        return reactionCounts;
    }

    public void setReactionCounts(Map<String, Integer> reactionCounts) {
        this.reactionCounts = reactionCounts != null ? reactionCounts : new HashMap<>();
    }

    public Integer getRootCommentId() {
        return rootCommentId;
    }

    public void setRootCommentId(Integer rootCommentId) {
        this.rootCommentId = rootCommentId;
    }

    public int getDepth() {
        return depth;
    }

    public void setDepth(int depth) {
        this.depth = depth;
    }

    public String getParentAuthorName() {
        return parentAuthorName;
    }

    public void setParentAuthorName(String parentAuthorName) {
        this.parentAuthorName = parentAuthorName;
    }

    public Comment(Comment other) {
        if (other == null) return;
        this.id = other.id;
        this.postId = other.postId;
        this.parentId = other.parentId;
        this.userId = other.userId;
        this.authorName = other.authorName;
        this.authorProfileImage = other.authorProfileImage;
        this.content = other.content;
        this.imagePath = other.imagePath;
        this.likesCount = other.likesCount;
        this.isLikedByCurrentUser = other.isLikedByCurrentUser;
        this.userReactionType = other.userReactionType;
        this.createdAt = other.createdAt;
        this.reportCount = other.reportCount;
        this.imageIndex = other.imageIndex;
        this.firebaseUid = other.firebaseUid;
        this.deleted = other.deleted;
        this.deletedAt = other.deletedAt;
        this.lastModifiedAt = other.lastModifiedAt;
        this.version = other.version;
        this.edited = other.edited;
        this.pinned = other.pinned;
        this.rootCommentId = other.rootCommentId;
        this.depth = other.depth;
        this.parentAuthorName = other.parentAuthorName;
        this.reactionCounts = other.reactionCounts != null ? new HashMap<>(other.reactionCounts) : new HashMap<>();
    }
}
