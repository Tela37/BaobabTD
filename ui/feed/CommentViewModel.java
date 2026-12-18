package td.teladoum.baobab.ui.feed;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.util.ArrayList;
import java.util.List;

import td.teladoum.baobab.helpers.CommentDraftManager;
import td.teladoum.baobab.models.Comment;
import td.teladoum.baobab.models.CommentThread;
import td.teladoum.baobab.repositories.CommentRepository;

/**
 * ViewModel pour la gestion des commentaires et des threads (style Facebook) :
 * Pagination (par blocs de 15), gestion des brouillons persistants, dépliage des réponses et réactions.
 */
public class CommentViewModel extends AndroidViewModel {

    private final CommentRepository commentRepository;
    private final MutableLiveData<List<CommentThread>> commentThreadsLiveData = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<Boolean> isLoadingLiveData = new MutableLiveData<>(false);
    private final MutableLiveData<String> errorLiveData = new MutableLiveData<>();

    private int currentPostId = -1;
    private int pageSize = 15;
    private int currentPage = 1;

    public CommentViewModel(@NonNull Application application) {
        super(application);
        this.commentRepository = new CommentRepository(application);
    }

    public LiveData<List<CommentThread>> getCommentThreadsLiveData() {
        return commentThreadsLiveData;
    }

    public LiveData<Boolean> getIsLoadingLiveData() {
        return isLoadingLiveData;
    }

    public LiveData<String> getErrorLiveData() {
        return errorLiveData;
    }

    public void loadCommentsForPost(int postId, int currentUserId) {
        this.currentPostId = postId;
        isLoadingLiveData.setValue(true);
        try {
            List<Comment> rawComments = commentRepository.getCommentsForPost(postId, currentUserId);
            List<CommentThread> threads = buildThreads(rawComments);
            commentThreadsLiveData.setValue(threads);
        } catch (Exception e) {
            errorLiveData.setValue(e.getMessage());
        } finally {
            isLoadingLiveData.setValue(false);
        }
    }

    /**
     * Construit les threads de style Facebook à partir de la liste plate des commentaires et réponses.
     */
    private List<CommentThread> buildThreads(List<Comment> rawComments) {
        List<CommentThread> threads = new ArrayList<>();
        List<Comment> parentComments = new ArrayList<>();
        List<Comment> allReplies = new ArrayList<>();

        if (rawComments != null) {
            for (Comment c : rawComments) {
                if (c.getParentId() == null || c.getParentId() == 0) {
                    parentComments.add(c);
                } else {
                    allReplies.add(c);
                }
            }
        }

        for (Comment parent : parentComments) {
            List<Comment> repliesForParent = new ArrayList<>();
            for (Comment reply : allReplies) {
                if (reply.getParentId() != null && reply.getParentId().equals(parent.getId())) {
                    repliesForParent.add(reply);
                }
            }
            CommentThread thread = new CommentThread(parent, repliesForParent, false);
            threads.add(thread);
        }

        return threads;
    }

    public void toggleRepliesExpansion(int position) {
        List<CommentThread> currentThreads = commentThreadsLiveData.getValue();
        if (currentThreads != null && position >= 0 && position < currentThreads.size()) {
            CommentThread thread = currentThreads.get(position);
            thread.setExpanded(!thread.isExpanded());
            commentThreadsLiveData.setValue(currentThreads);
        }
    }

    public String getSavedDraft(int postId) {
        return CommentDraftManager.getCommentDraft(getApplication(), postId);
    }

    public void saveDraft(int postId, String text) {
        CommentDraftManager.saveCommentDraft(getApplication(), postId, text);
    }

    public void clearDraft(int postId) {
        CommentDraftManager.clearCommentDraft(getApplication(), postId);
    }
}
