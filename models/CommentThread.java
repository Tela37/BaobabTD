package td.teladoum.baobab.models;

import java.util.ArrayList;
import java.util.List;

/**
 * Modèle représentant un fil de discussion (thread) de commentaires style Facebook :
 * Un commentaire parent et ses réponses associées, ainsi que l'état d'expansion (déployé/réduit).
 */
public class CommentThread {

    private Comment parent;
    private List<Comment> replies = new ArrayList<>();
    private boolean expanded;

    public CommentThread() {
    }

    public CommentThread(Comment parent) {
        this.parent = parent;
        this.replies = new ArrayList<>();
        this.expanded = false;
    }

    public CommentThread(Comment parent, List<Comment> replies, boolean expanded) {
        this.parent = parent;
        this.replies = replies != null ? replies : new ArrayList<>();
        this.expanded = expanded;
    }

    public Comment getParent() {
        return parent;
    }

    public void setParent(Comment parent) {
        this.parent = parent;
    }

    public List<Comment> getReplies() {
        return replies;
    }

    public void setReplies(List<Comment> replies) {
        this.replies = replies != null ? replies : new ArrayList<>();
    }

    public boolean isExpanded() {
        return expanded;
    }

    public void setExpanded(boolean expanded) {
        this.expanded = expanded;
    }

    public void addReply(Comment reply) {
        if (reply != null) {
            this.replies.add(reply);
        }
    }
}
