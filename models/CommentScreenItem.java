package td.teladoum.baobab.models;

public class CommentScreenItem {

    /*
     * Header du post
     */
    public static final int TYPE_POST_HEADER = 0;

    /*
     * Commentaire principal
     */
    public static final int TYPE_COMMENT = 1;

    /*
     * Réponse à un commentaire
     */
    public static final int TYPE_REPLY = 2;

    /*
     * Bouton :
     * Voir les réponses (Facebook)
     */
    public static final int TYPE_LOAD_MORE_REPLIES = 3;

    /*
     * Bouton :
     * Voir plus de commentaires
     */
    public static final int TYPE_LOAD_MORE_COMMENTS = 4;

    /*
     * Commentaire supprimé
     */
    public static final int TYPE_DELETED_COMMENT = 5;

    /*
     * Chargement
     */
    public static final int TYPE_LOADING = 6;

    private final int type;

    private final Object data;

    private int level = 0;

    public CommentScreenItem(
            int type,
            Object data) {

        this.type = type;
        this.data = data;
    }

    public CommentScreenItem(
            int type,
            Object data,
            int level) {

        this.type = type;
        this.data = data;
        this.level = level;
    }

    public int getLevel() {

        return level;
    }

    public void setLevel(int level) {

        this.level = level;
    }

    public int getType() {

        return type;
    }

    public Object getData() {

        return data;
    }

    public boolean isPostHeader() {

        return type == TYPE_POST_HEADER;
    }

    public boolean isComment() {

        return type == TYPE_COMMENT;
    }

    public boolean isReply() {

        return type == TYPE_REPLY;
    }

    public boolean isDeletedComment() {

        return type == TYPE_DELETED_COMMENT;
    }

    public boolean isLoadMoreReplies() {

        return type == TYPE_LOAD_MORE_REPLIES;
    }

    public boolean isLoadMoreComments() {

        return type == TYPE_LOAD_MORE_COMMENTS;
    }

    public boolean isLoading() {

        return type == TYPE_LOADING;
    }

    public CommentScreenItem cloneItem() {
        Object clonedData = this.data;
        if (this.data instanceof Comment) {
            clonedData = new Comment((Comment) this.data);
        } else if (this.data instanceof Post) {
            clonedData = new Post((Post) this.data);
        } else if (this.data instanceof LoadMoreRepliesItem) {
            LoadMoreRepliesItem r = (LoadMoreRepliesItem) this.data;
            clonedData = new LoadMoreRepliesItem(r.getParentCommentId(), r.getHiddenRepliesCount(), r.isExpanded());
        } else if (this.data instanceof LoadMoreCommentsItem) {
            LoadMoreCommentsItem c = (LoadMoreCommentsItem) this.data;
            clonedData = new LoadMoreCommentsItem(c.getRemainingComments());
        }
        return new CommentScreenItem(this.type, clonedData, this.level);
    }
}
