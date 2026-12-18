package td.teladoum.baobab.models;

public class LoadMoreCommentsItem {

    private final int remainingComments;

    public LoadMoreCommentsItem(
            int remainingComments) {
        this.remainingComments =
                remainingComments;
    }

    public int getRemainingComments() {
        return remainingComments;
    }
}
