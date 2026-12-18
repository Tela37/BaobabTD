package td.teladoum.baobab.models;

import java.util.ArrayList;
import java.util.List;

public class StoryHighlight {

    public static final String VISIBILITY_PUBLIC = "PUBLIC";
    public static final String VISIBILITY_FRIENDS = "FRIENDS";
    public static final String VISIBILITY_CLOSE_FRIENDS = "CLOSE_FRIENDS";
    public static final String VISIBILITY_ONLY_ME = "ONLY_ME";

    private String id;
    private int ownerUserId;

    private String title;
    private String description;

    private String coverImage;

    private List<String> storyIds;

    private long createdAt;
    private long updatedAt;

    private int viewsCount;

    private boolean visible;
    private boolean archived;
    private String visibility;

    public StoryHighlight() {
        storyIds = new ArrayList<>();
        visible = true;
        archived = false;
        visibility = VISIBILITY_FRIENDS;
        createdAt = System.currentTimeMillis();
        updatedAt = System.currentTimeMillis();
    }

    public StoryHighlight(
            String id,
            int ownerUserId,
            String title,
            String coverImage
    ) {
        this.id = id;
        this.ownerUserId = ownerUserId;
        this.title = title;
        this.coverImage = coverImage;

        this.storyIds = new ArrayList<>();

        this.createdAt = System.currentTimeMillis();
        this.updatedAt = System.currentTimeMillis();

        this.visible = true;
        this.archived = false;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public int getOwnerUserId() {
        return ownerUserId;
    }

    public void setOwnerUserId(int ownerUserId) {
        this.ownerUserId = ownerUserId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getCoverImage() {
        return coverImage;
    }

    public void setCoverImage(String coverImage) {
        this.coverImage = coverImage;
    }

    public List<String> getStoryIds() {
        return storyIds;
    }

    public void setStoryIds(List<String> storyIds) {
        this.storyIds = storyIds;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(long createdAt) {
        this.createdAt = createdAt;
    }

    public long getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(long updatedAt) {
        this.updatedAt = updatedAt;
    }

    public int getViewsCount() {
        return viewsCount;
    }

    public void setViewsCount(int viewsCount) {
        this.viewsCount = viewsCount;
    }

    public boolean isVisible() {
        return visible;
    }

    public void setVisible(boolean visible) {
        this.visible = visible;
    }

    public boolean isArchived() {
        return archived;
    }

    public void setArchived(boolean archived) {
        this.archived = archived;
    }

    public String getVisibility() {
        return visibility != null ? visibility : VISIBILITY_FRIENDS;
    }

    public void setVisibility(String visibility) {
        this.visibility = visibility;
    }

    public void addStory(String storyId) {
        if (storyId == null || storyId.trim().isEmpty()) {
            return;
        }

        if (!storyIds.contains(storyId)) {
            storyIds.add(storyId);
            updatedAt = System.currentTimeMillis();
        }
    }

    public void removeStory(String storyId) {
        if (storyIds == null) {
            return;
        }

        storyIds.remove(storyId);
        updatedAt = System.currentTimeMillis();
    }

    public int getStoriesCount() {
        return storyIds == null
                ? 0
                : storyIds.size();
    }
}
