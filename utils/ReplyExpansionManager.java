package td.teladoum.baobab.utils;

import java.util.HashSet;
import java.util.Set;

public class ReplyExpansionManager {

    private final Set<Integer> expandedComments = new HashSet<>();

    public boolean isExpanded(int commentId) {
        return expandedComments.contains(commentId);
    }

    public boolean toggle(int commentId) {
        if (expandedComments.contains(commentId)) {
            expandedComments.remove(commentId);
            return false;
        }

        expandedComments.add(commentId);
        return true;
    }

    public void expand(int commentId) {
        expandedComments.add(commentId);
    }

    public void collapse(int commentId) {
        expandedComments.remove(commentId);
    }

    public void clear() {
        expandedComments.clear();
    }
}
