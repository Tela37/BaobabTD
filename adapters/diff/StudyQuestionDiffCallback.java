package td.teladoum.baobab.adapters.diff;

import android.os.Bundle;

import androidx.recyclerview.widget.DiffUtil;

import java.util.List;
import java.util.Objects;

import td.teladoum.baobab.models.StudyQuestion;

public class StudyQuestionDiffCallback extends DiffUtil.Callback {

    public static final String PAYLOAD_LIKES = "payload_likes";
    public static final String PAYLOAD_REPLIES = "payload_replies";
    public static final String PAYLOAD_LIKED = "payload_liked";

    private final List<StudyQuestion> oldList;
    private final List<StudyQuestion> newList;

    public StudyQuestionDiffCallback(List<StudyQuestion> oldList, List<StudyQuestion> newList) {
        this.oldList = oldList;
        this.newList = newList;
    }

    @Override
    public int getOldListSize() {
        return oldList.size();
    }

    @Override
    public int getNewListSize() {
        return newList.size();
    }

    @Override
    public boolean areItemsTheSame(int oldPosition, int newPosition) {
        return oldList.get(oldPosition).getId() == newList.get(newPosition).getId();
    }

    @Override
    public boolean areContentsTheSame(int oldPosition, int newPosition) {
        StudyQuestion oldQ = oldList.get(oldPosition);
        StudyQuestion newQ = newList.get(newPosition);

        return oldQ.getUserId() == newQ.getUserId()
                && oldQ.getRepliesCount() == newQ.getRepliesCount()
                && oldQ.getLikesCount() == newQ.getLikesCount()
                && oldQ.isLikedByCurrentUser() == newQ.isLikedByCurrentUser()
                && oldQ.isReported() == newQ.isReported()
                && Objects.equals(oldQ.getAuthorName(), newQ.getAuthorName())
                && Objects.equals(oldQ.getAuthorProfileImage(), newQ.getAuthorProfileImage())
                && Objects.equals(oldQ.getTitle(), newQ.getTitle())
                && Objects.equals(oldQ.getContent(), newQ.getContent())
                && Objects.equals(oldQ.getCategory(), newQ.getCategory())
                && Objects.equals(oldQ.getImagePath(), newQ.getImagePath())
                && Objects.equals(oldQ.getCreatedAt(), newQ.getCreatedAt());
    }

    @Override
    public Object getChangePayload(int oldPosition, int newPosition) {
        Bundle bundle = new Bundle();
        StudyQuestion oldItem = oldList.get(oldPosition);
        StudyQuestion newItem = newList.get(newPosition);

        if (oldItem.getLikesCount() != newItem.getLikesCount()) {
            bundle.putInt(PAYLOAD_LIKES, newItem.getLikesCount());
        }

        if (oldItem.getRepliesCount() != newItem.getRepliesCount()) {
            bundle.putInt(PAYLOAD_REPLIES, newItem.getRepliesCount());
        }

        if (oldItem.isLikedByCurrentUser() != newItem.isLikedByCurrentUser()) {
            bundle.putBoolean(PAYLOAD_LIKED, newItem.isLikedByCurrentUser());
        }

        return bundle.size() == 0 ? null : bundle;
    }
}
