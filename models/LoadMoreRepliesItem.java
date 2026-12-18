package td.teladoum.baobab.models;

public class LoadMoreRepliesItem {

    private final int parentCommentId;
    private final int hiddenRepliesCount;
    private final boolean expanded;

    public LoadMoreRepliesItem(
            int parentCommentId,
            int hiddenRepliesCount,
            boolean expanded) {
        this.parentCommentId = parentCommentId;
        this.hiddenRepliesCount = hiddenRepliesCount;
        this.expanded = expanded;
    }

    public int getParentCommentId() {
        return parentCommentId;
    }

    public int getHiddenRepliesCount() {
        return hiddenRepliesCount;
    }

    public boolean isExpanded() {
        return expanded;
    }
}
