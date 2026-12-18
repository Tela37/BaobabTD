package td.teladoum.baobab.repositories;

import android.content.Context;

import androidx.annotation.NonNull;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import td.teladoum.baobab.firebase.FirebaseHelper;
import td.teladoum.baobab.models.Story;
import td.teladoum.baobab.models.StoryHighlight;

public class StoryHighlightRepository {

    private final Context context;
    private final StoryRepository storyRepository;

    private final List<StoryHighlight> cachedHighlights =
            new ArrayList<>();

    public StoryHighlightRepository(Context context) {
        this.context = context;
        this.storyRepository = new StoryRepository(context);
    }

    public List<StoryHighlight> getAllHighlights() {
        return cachedHighlights;
    }

    public boolean validateHighlight(StoryHighlight highlight) {
        if (highlight == null) {
            return false;
        }

        boolean modified = false;
        List<String> validStories = new ArrayList<>();

        for (String storyId : highlight.getStoryIds()) {
            Story story = storyRepository.getStoryById(storyId);
            if (story != null) {
                validStories.add(storyId);
            } else {
                modified = true;
            }
        }

        if (modified) {
            highlight.setStoryIds(validStories);
            refreshCoverImage(highlight);
            saveHighlight(highlight);
        }

        return true;
    }

    public void cleanupDeletedStories() {
        for (StoryHighlight highlight : getAllHighlights()) {
            validateHighlight(highlight);
        }
        removeEmptyHighlights();
    }

    private void refreshCoverImage(StoryHighlight highlight) {
        if (highlight == null) {
            return;
        }

        for (String storyId : highlight.getStoryIds()) {
            Story story = storyRepository.getStoryById(storyId);
            if (story != null) {
                highlight.setCoverImage(story.getImagePath());
                saveHighlight(highlight);
                return;
            }
        }

        highlight.setCoverImage(null);
        saveHighlight(highlight);
    }

    public void removeEmptyHighlights() {
        java.util.Iterator<StoryHighlight> iterator = cachedHighlights.iterator();

        while (iterator.hasNext()) {
            StoryHighlight h = iterator.next();
            if (h.getStoryIds() == null || h.getStoryIds().isEmpty()) {
                iterator.remove();
                deleteHighlightFromFirebase(h.getId());
            }
        }
    }

    public void removeStoryFromAllHighlights(String storyId) {
        if (storyId == null) return;

        for (StoryHighlight highlight : getAllHighlights()) {
            if (highlight.getStoryIds() != null && highlight.getStoryIds().contains(storyId)) {
                highlight.removeStory(storyId);
                refreshCoverImage(highlight);
                saveHighlight(highlight);
            }
        }

        removeEmptyHighlights();
    }

    public List<StoryHighlight> getCachedHighlights() {
        return cachedHighlights;
    }

    public StoryHighlight createHighlight(
            int userId,
            String title,
            String coverImage
    ) {
        StoryHighlight highlight =
                new StoryHighlight(
                        UUID.randomUUID().toString(),
                        userId,
                        title,
                        coverImage
                );

        cachedHighlights.add(highlight);
        saveHighlight(highlight);
        saveHighlightToFirebase(highlight);
        return highlight;
    }

    public boolean saveHighlight(
            StoryHighlight highlight
    ) {
        if (highlight == null) {
            return false;
        }

        highlight.setUpdatedAt(
                System.currentTimeMillis()
        );

        saveHighlightToFirebase(highlight);
        return true;
    }

    public void saveHighlightToFirebase(StoryHighlight highlight) {
        if (highlight == null || highlight.getId() == null) return;
        highlight.setUpdatedAt(System.currentTimeMillis());
        FirebaseHelper.getInstance()
                .getRealtimeDb()
                .getReference("story_highlights")
                .child(highlight.getId())
                .setValue(highlight);
    }

    public void loadHighlightsFromFirebase(Runnable onLoaded) {
        FirebaseHelper.getInstance()
                .getRealtimeDb()
                .getReference("story_highlights")
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        cachedHighlights.clear();
                        for (DataSnapshot snap : snapshot.getChildren()) {
                            StoryHighlight highlight = snap.getValue(StoryHighlight.class);
                            if (highlight != null) {
                                cachedHighlights.add(highlight);
                            }
                        }
                        cleanupDeletedStories();
                        if (onLoaded != null) {
                            onLoaded.run();
                        }
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        if (onLoaded != null) {
                            onLoaded.run();
                        }
                    }
                });
    }

    public boolean deleteHighlight(
            String highlightId
    ) {
        StoryHighlight target =
                getHighlightById(highlightId);

        if (target == null) {
            return false;
        }

        cachedHighlights.remove(target);
        deleteHighlightFromFirebase(highlightId);
        return true;
    }

    public void deleteHighlightFromFirebase(String highlightId) {
        if (highlightId == null) return;
        FirebaseHelper.getInstance()
                .getRealtimeDb()
                .getReference("story_highlights")
                .child(highlightId)
                .removeValue();
    }

    public StoryHighlight getHighlightById(
            String highlightId
    ) {
        for (StoryHighlight item :
                cachedHighlights) {
            if (highlightId.equals(
                    item.getId()
            )) {
                return item;
            }
        }
        return null;
    }

    public List<StoryHighlight> getHighlightsByUser(
            int userId
    ) {
        List<StoryHighlight> result =
                new ArrayList<>();

        for (StoryHighlight item :
                cachedHighlights) {
            if (item.getOwnerUserId()
                    == userId) {
                result.add(item);
            }
        }

        Collections.sort(
                result,
                (a, b) -> Long.compare(
                        b.getUpdatedAt(),
                        a.getUpdatedAt()
                )
        );

        return result;
    }

    public boolean addStoryToHighlight(
            String highlightId,
            String storyId
    ) {
        StoryHighlight highlight =
                getHighlightById(
                        highlightId
                );

        if (highlight == null) {
            return false;
        }

        highlight.addStory(storyId);
        return saveHighlight(highlight);
    }

    public boolean removeStoryFromHighlight(
            String highlightId,
            String storyId
    ) {
        StoryHighlight highlight =
                getHighlightById(
                        highlightId
                );

        if (highlight == null) {
            return false;
        }

        highlight.removeStory(storyId);
        return saveHighlight(highlight);
    }

    public boolean renameHighlight(
            String highlightId,
            String newName
    ) {
        StoryHighlight highlight =
                getHighlightById(
                        highlightId
                );

        if (highlight == null) {
            return false;
        }

        highlight.setTitle(newName);
        return saveHighlight(highlight);
    }

    public boolean updateCoverImage(
            String highlightId,
            String imagePath
    ) {
        StoryHighlight highlight =
                getHighlightById(
                        highlightId
                );

        if (highlight == null) {
            return false;
        }

        highlight.setCoverImage(
                imagePath
        );
        return saveHighlight(highlight);
    }

    public void incrementViews(
            String highlightId
    ) {
        StoryHighlight highlight =
                getHighlightById(
                        highlightId
                );

        if (highlight == null) {
            return;
        }

        highlight.setViewsCount(
                highlight.getViewsCount() + 1
        );
        saveHighlight(highlight);
    }

    public List<StoryHighlight> getMostViewed(
            int limit
    ) {
        List<StoryHighlight> result =
                new ArrayList<>(
                        cachedHighlights
                );

        result.sort(
                (a, b) ->
                        Integer.compare(
                                b.getViewsCount(),
                                a.getViewsCount()
                        )
        );

        if (limit > 0
                && result.size() > limit) {
            return result.subList(
                    0,
                    limit
            );
        }

        return result;
    }

    public boolean canViewHighlight(StoryHighlight highlight, int viewerUserId) {
        if (highlight == null) {
            return false;
        }

        if (highlight.getOwnerUserId() == viewerUserId) {
            return true;
        }

        if (!highlight.isVisible()) {
            return false;
        }

        String visibility = highlight.getVisibility();

        if (StoryHighlight.VISIBILITY_PUBLIC.equals(visibility)) {
            return true;
        }

        if (StoryHighlight.VISIBILITY_FRIENDS.equals(visibility) || StoryHighlight.VISIBILITY_CLOSE_FRIENDS.equals(visibility)) {
            return new FriendRepository(context).isFriend(highlight.getOwnerUserId(), viewerUserId);
        }

        return false;
    }

    public boolean canAddToHighlight(td.teladoum.baobab.models.Story story, int requesterId) {
        if (story == null) {
            return false;
        }
        return story.getUserId() == requesterId;
    }

    public List<td.teladoum.baobab.models.Story> getVisibleStoriesFromHighlight(StoryHighlight highlight, int viewerUserId, StoryRepository storyRepository) {
        List<td.teladoum.baobab.models.Story> result = new ArrayList<>();

        if (!canViewHighlight(highlight, viewerUserId)) {
            return result;
        }

        if (highlight.getStoryIds() == null || storyRepository == null) {
            return result;
        }

        for (String storyIdStr : highlight.getStoryIds()) {
            try {
                int storyId = Integer.parseInt(storyIdStr);
                td.teladoum.baobab.models.Story story = storyRepository.getStoryById(storyId);
                if (story != null && storyRepository.canViewStory(viewerUserId, story.getUserId(), story)) {
                    result.add(story);
                }
            } catch (Exception ignored) {}
        }

        return result;
    }
}
