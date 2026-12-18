package td.teladoum.baobab.adapters.diff;

import android.os.Bundle;

import androidx.recyclerview.widget.DiffUtil;

import java.util.List;
import java.util.Objects;

import td.teladoum.baobab.models.StudyReply;

public class StudyReplyDiffCallback extends DiffUtil.Callback {

    public static final String PAYLOAD_LIKES = "payload_likes";
    public static final String PAYLOAD_LIKED = "payload_liked";
    public static final String PAYLOAD_REACTION = "payload_reaction";

    private final List<StudyReply> oldList;
    private final List<StudyReply> newList;

    public StudyReplyDiffCallback(List<StudyReply> oldList, List<StudyReply> newList) {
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
        StudyReply oldR = oldList.get(oldPosition);
        StudyReply newR = newList.get(newPosition);

        return oldR.getQuestionId() == newR.getQuestionId()
                && oldR.getUserId() == newR.getUserId()
                && oldR.getLikesCount() == newR.getLikesCount()
                && oldR.isReported() == newR.isReported()
                && oldR.isLikedByCurrentUser() == newR.isLikedByCurrentUser()
                && Objects.equals(oldR.getAuthorName(), newR.getAuthorName())
                && Objects.equals(oldR.getAuthorProfileImage(), newR.getAuthorProfileImage())
                && Objects.equals(oldR.getContent(), newR.getContent())
                && Objects.equals(oldR.getImagePath(), newR.getImagePath())
                && Objects.equals(oldR.getCreatedAt(), newR.getCreatedAt())
                && Objects.equals(oldR.getUserReactionType(), newR.getUserReactionType());
    }

    @Override
    public Object getChangePayload(int oldPosition, int newPosition) {
        Bundle bundle = new Bundle();
        StudyReply oldItem = oldList.get(oldPosition);
        StudyReply newItem = newList.get(newPosition);

        if (oldItem.getLikesCount() != newItem.getLikesCount()) {
            bundle.putInt(PAYLOAD_LIKES, newItem.getLikesCount());
        }

        if (oldItem.isLikedByCurrentUser() != newItem.isLikedByCurrentUser()) {
            bundle.putBoolean(PAYLOAD_LIKED, newItem.isLikedByCurrentUser());
        }

        if (!Objects.equals(oldItem.getUserReactionType(), newItem.getUserReactionType())) {
            bundle.putString(PAYLOAD_REACTION, newItem.getUserReactionType());
        }

        return bundle.size() == 0 ? null : bundle;
    }
}
