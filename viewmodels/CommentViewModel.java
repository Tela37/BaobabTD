package td.teladoum.baobab.viewmodels;

import android.app.Application;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import td.teladoum.baobab.models.Comment;
import td.teladoum.baobab.models.CommentScreenItem;
import td.teladoum.baobab.models.CommentThread;
import td.teladoum.baobab.models.LoadMoreCommentsItem;
import td.teladoum.baobab.models.LoadMoreRepliesItem;
import td.teladoum.baobab.models.Post;
import td.teladoum.baobab.repositories.CommentRepository;
import td.teladoum.baobab.repositories.PostRepository;
import td.teladoum.baobab.utils.ImageUtils;

/**
 * ViewModel pour CommenterActivity suivant l'architecture MVVM (isole Firebase et la logique métier de l'Activité).
 * Supporte l'architecture Facebook avec CommentScreenItem (Post header, comments, replies, load more, deleted, etc.).
 */
public class CommentViewModel extends AndroidViewModel {

    private final CommentRepository commentRepository;
    private final PostRepository postRepository;

    private final MutableLiveData<Post> postLiveData = new MutableLiveData<>();
    private final MutableLiveData<List<CommentThread>> commentThreadsLiveData = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<List<CommentScreenItem>> commentScreenItemsLiveData = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<Boolean> isSubmittingLiveData = new MutableLiveData<>(false);
    private final Set<Integer> expandedCommentIds = new HashSet<>();
    private final Set<Integer> expandedThreadIds = new HashSet<>();

    private static final int COMMENTS_PAGE_SIZE = 15;
    private static final int INITIAL_REPLIES_COUNT = 3;
    private static final int REPLIES_PAGE_SIZE = 3;

    private int visibleRootComments = COMMENTS_PAGE_SIZE;
    private int currentPostId = -1;
    private int currentUserId = -1;

    public CommentViewModel(@NonNull Application application) {
        super(application);
        this.commentRepository = new CommentRepository(application);
        this.postRepository = new PostRepository(application);
    }

    public void toggleReplies(int parentCommentId, int currentUserId) {
        if (expandedCommentIds.contains(parentCommentId)) {
            expandedCommentIds.remove(parentCommentId);
        } else {
            expandedCommentIds.add(parentCommentId);
        }
        if (postLiveData.getValue() != null) {
            loadComments(postLiveData.getValue().getId(), currentUserId);
        }
    }

    public LiveData<Post> getPostLiveData() {
        return postLiveData;
    }

    public LiveData<List<CommentThread>> getCommentThreadsLiveData() {
        return commentThreadsLiveData;
    }

    public LiveData<List<CommentScreenItem>> getCommentScreenItemsLiveData() {
        return commentScreenItemsLiveData;
    }

    public LiveData<Boolean> getIsSubmittingLiveData() {
        return isSubmittingLiveData;
    }

    public void loadPost(int postId) {
        loadPost(postId, 0);
    }

    public void loadPost(int postId, int currentUserId) {
        if (postId <= 0) return;
        new Thread(() -> {
            List<Post> posts = postRepository.getAllPosts(currentUserId);
            Post foundPost = null;
            for (Post p : posts) {
                if (p.getId() == postId) {
                    foundPost = p;
                    postLiveData.postValue(p);
                    break;
                }
            }
            if (foundPost != null) {
                // Recharger les commentaires avec le post trouvé
                loadComments(postId, currentUserId);
            }
        }).start();
    }

    public void loadMoreComments() {
        if (currentPostId <= 0) {
            return;
        }
        visibleRootComments += COMMENTS_PAGE_SIZE;
        loadComments(currentPostId, currentUserId);
    }

    public void loadComments(int postId, int currentUserId) {
        if (postId <= 0) return;
        this.currentPostId = postId;
        this.currentUserId = currentUserId;
        new Thread(() -> {
            Post post = postLiveData.getValue();
            List<Comment> rawComments = commentRepository.getCommentsForPost(postId, currentUserId);

            // Build legacy threads for backward compatibility
            List<CommentThread> threads = buildThreads(rawComments);
            commentThreadsLiveData.postValue(threads);

            // Build Facebook-style screen items
            List<CommentScreenItem> screenItems = buildScreenItems(post, rawComments);
            commentScreenItemsLiveData.postValue(screenItems);
        }).start();
    }

    public void listenToCloudComments(int postId, int imageIndex) {
        listenToCloudComments(postId, imageIndex, 0);
    }

    public void listenToCloudComments(int postId, int imageIndex, int currentUserId) {
        if (postId <= 0) return;
        commentRepository.loadCommentsFromCloud(postId, imageIndex, () -> loadComments(postId, currentUserId));
    }

    /**
     * Construction complète des éléments d'écran style Facebook (Post Header, Comments, Replies, Load More, Deleted).
     */

    private CommentTree buildCommentTree(List<Comment> allComments) {
        Map<Integer, Comment> commentMap = new HashMap<>();
        Map<Integer, List<Comment>> childrenMap = new HashMap<>();
        List<Comment> rootComments = new ArrayList<>();

        for (Comment comment : allComments) {
            if (comment == null) {
                continue;
            }
            commentMap.put(comment.getId(), comment);
        }

        for (Comment comment : allComments) {
            if (comment == null) {
                continue;
            }

            // Fallback for legacy comments without rootCommentId or depth
            if (comment.getRootCommentId() == null || comment.getRootCommentId() <= 0) {
                if (comment.getParentId() == null || comment.getParentId() <= 0) {
                    comment.setRootCommentId(comment.getId());
                    comment.setDepth(0);
                } else {
                    Comment curr = comment;
                    int d = 0;
                    Integer rootId = comment.getId();
                    Set<Integer> visitedFallback = new HashSet<>();
                    while (curr.getParentId() != null && curr.getParentId() > 0 && !visitedFallback.contains(curr.getId())) {
                        visitedFallback.add(curr.getId());
                        Comment p = commentMap.get(curr.getParentId());
                        if (p != null) {
                            curr = p;
                            rootId = curr.getId();
                            d++;
                        } else {
                            break;
                        }
                    }
                    comment.setRootCommentId(rootId);
                    comment.setDepth(d);
                }
            }

            Integer parentId = comment.getParentId();
            boolean isRoot = parentId == null || parentId <= 0;
            boolean parentMissing = !isRoot && !commentMap.containsKey(parentId);

            if (isRoot || parentMissing) {
                rootComments.add(comment);
            } else {
                childrenMap
                        .computeIfAbsent(parentId, k -> new ArrayList<>())
                        .add(comment);
            }
        }

        rootComments.sort((c1, c2) -> {
            if (c1.getCreatedAt() == null || c2.getCreatedAt() == null) return 0;
            return c1.getCreatedAt().compareTo(c2.getCreatedAt());
        });

        return new CommentTree(rootComments, commentMap, childrenMap);
    }

    private List<CommentScreenItem> buildScreenItems(
            Post post,
            List<Comment> allComments) {

        List<CommentScreenItem> items = new ArrayList<>();

        if (post != null) {
            items.add(new CommentScreenItem(
                    CommentScreenItem.TYPE_POST_HEADER,
                    post
            ));
        }

        if (allComments == null || allComments.isEmpty()) {
            return items;
        }

        CommentTree tree = buildCommentTree(allComments);

        int totalRoots = tree.roots.size();

        int visibleRoots = Math.min(
                visibleRootComments,
                totalRoots
        );

        Set<Integer> visited = new HashSet<>();

        for (int i = 0; i < visibleRoots; i++) {
            appendVisibleThread(
                    tree.roots.get(i),
                    tree,
                    items,
                    visited
            );
        }

        int remaining = totalRoots - visibleRoots;

        if (remaining > 0) {
            items.add(new CommentScreenItem(
                    CommentScreenItem.TYPE_LOAD_MORE_COMMENTS,
                    new LoadMoreCommentsItem(remaining)
            ));
        }

        return items;
    }

    private static class CommentTree {
        final List<Comment> roots;
        final Map<Integer, Comment> comments;
        final Map<Integer, List<Comment>> children;

        CommentTree(List<Comment> roots, Map<Integer, Comment> comments, Map<Integer, List<Comment>> children) {
            this.roots = roots;
            this.comments = comments;
            this.children = children;
        }
    }

    private static class DisplayNode {

        final Comment comment;
        final LoadMoreRepliesItem button;
        final int level;

        DisplayNode(Comment comment, int level) {
            this.comment = comment;
            this.button = null;
            this.level = level;
        }

        DisplayNode(LoadMoreRepliesItem button, int level) {
            this.comment = null;
            this.button = button;
            this.level = level;
        }
    }

    private void appendVisibleThread(
            Comment root,
            CommentTree tree,
            List<CommentScreenItem> items,
            Set<Integer> visited) {

        if (root == null) return;

        ArrayDeque<DisplayNode> stack = new ArrayDeque<>();

        stack.push(new DisplayNode(root, 0));

        while (!stack.isEmpty()) {

            DisplayNode node = stack.pop();

            // Le bouton appartient au commentaire qui l'a créé.
            if (node.button != null) {

                items.add(new CommentScreenItem(
                        CommentScreenItem.TYPE_LOAD_MORE_REPLIES,
                        node.button,
                        node.level
                ));

                continue;
            }

            Comment comment = node.comment;

            if (comment == null) continue;

            int commentId = comment.getId();

            // Empêche les doublons et les cycles.
            if (!visited.add(commentId)) {
                continue;
            }

            int level = node.level;

            comment.setDepth(level);

            Integer parentId = comment.getParentId();

            Comment parent = parentId != null
                    ? tree.comments.get(parentId)
                    : null;

            if (parent != null) {

                String parentName = parent.isDeleted()
                        ? "Commentaire supprimé"
                        : parent.getAuthorName();

                comment.setParentAuthorName(
                        parentName != null
                                ? parentName
                                : "Utilisateur"
                );
            }

            int type;

            if (comment.isDeleted()) {
                type = CommentScreenItem.TYPE_DELETED_COMMENT;
            } else if (level == 0) {
                type = CommentScreenItem.TYPE_COMMENT;
            } else {
                type = CommentScreenItem.TYPE_REPLY;
            }

            items.add(new CommentScreenItem(
                    type,
                    comment,
                    level
            ));

            List<Comment> children =
                    tree.children.get(commentId);

            if (children == null || children.isEmpty()) {
                continue;
            }

            boolean expanded =
                    expandedCommentIds.contains(commentId);

            int visibleCount = expanded
                    ? children.size()
                    : Math.min(
                    INITIAL_REPLIES_COUNT,
                    children.size()
            );

            int hiddenCount =
                    children.size() - visibleCount;

            // Ajouter le bouton AVANT les enfants dans la pile.
            // Il sera donc affiché APRÈS leurs sous-arbres.
            if (hiddenCount > 0 || expanded) {

                stack.push(new DisplayNode(
                        new LoadMoreRepliesItem(
                                commentId,
                                hiddenCount,
                                expanded
                        ),
                        level + 1
                ));
            }

            // LIFO : insertion inverse pour conserver l'ordre.
            for (int i = visibleCount - 1; i >= 0; i--) {

                Comment child = children.get(i);

                if (child != null) {
                    stack.push(new DisplayNode(
                            child,
                            level + 1
                    ));
                }
            }
        }
    }


    /**
     * Organise une liste plate de commentaires en threads (Comment parent + ses réponses).
     */
    private List<CommentThread> buildThreads(List<Comment> flatComments) {
        Map<Integer, CommentThread> parentMap = new HashMap<>();
        List<CommentThread> rootThreads = new ArrayList<>();

        if (flatComments == null) return rootThreads;

        for (Comment c : flatComments) {
            if (c.getParentId() == null || c.getParentId() == 0) {
                boolean expanded = expandedThreadIds.contains(c.getId());
                CommentThread thread = new CommentThread(c, new ArrayList<>(), expanded);
                parentMap.put(c.getId(), thread);
                rootThreads.add(thread);
            }
        }

        for (Comment c : flatComments) {
            if (c.getParentId() != null && c.getParentId() > 0) {
                CommentThread parentThread = parentMap.get(c.getParentId());
                if (parentThread != null) {
                    parentThread.addReply(c);
                } else {
                    boolean expanded = expandedThreadIds.contains(c.getId());
                    CommentThread thread = new CommentThread(c, new ArrayList<>(), expanded);
                    parentMap.put(c.getId(), thread);
                    rootThreads.add(thread);
                }
            }
        }

        return rootThreads;
    }

    public void toggleRepliesExpansion(int parentCommentId) {
        if (!expandedThreadIds.add(parentCommentId)) {
            expandedThreadIds.remove(parentCommentId);
        }

        List<CommentThread> currentThreads = commentThreadsLiveData.getValue();
        if (currentThreads == null) return;

        List<CommentThread> updatedThreads = new ArrayList<>();

        for (CommentThread thread : currentThreads) {
            if (thread == null || thread.getParent() == null) {
                continue;
            }

            if (thread.getParent().getId() == parentCommentId) {
                thread.setExpanded(
                        expandedThreadIds.contains(parentCommentId)
                );
            }

            updatedThreads.add(thread);
        }

        commentThreadsLiveData.setValue(updatedThreads);
    }

    public void submitComment(int postId, int userId, String content, Uri imageUri, Integer parentId, Runnable onSuccess, Runnable onError) {
        submitComment(postId, userId, content, imageUri, parentId, userId, onSuccess, onError);
    }

    public void submitComment(int postId, int userId, String content, Uri imageUri, Integer parentId, int currentUserId, Runnable onSuccess, Runnable onError) {
        if ((content == null || content.trim().isEmpty()) && imageUri == null) {
            if (onError != null) {
                new Handler(Looper.getMainLooper()).post(onError);
            }
            return;
        }

        isSubmittingLiveData.setValue(true);
        new Thread(() -> {
            String imagePath = null;
            if (imageUri != null) {
                imagePath = ImageUtils.saveImageToInternalStorage(getApplication(), imageUri);
            }

            boolean success = commentRepository.addComment(postId, parentId, userId, content, imagePath, -1);
            isSubmittingLiveData.postValue(false);

            Handler mainHandler = new Handler(Looper.getMainLooper());
            if (success) {
                loadComments(postId, currentUserId);
                mainHandler.post(() -> {
                    if (onSuccess != null) onSuccess.run();
                });
            } else {
                mainHandler.post(() -> {
                    if (onError != null) onError.run();
                });
            }
        }).start();
    }

    public void toggleLike(int commentId, int currentUserId, int postId) {
        new Thread(() -> {
            commentRepository.toggleLikeComment(commentId, currentUserId);
            loadComments(postId, currentUserId);
        }).start();
    }

    public void setCommentReaction(int commentId, int currentUserId, int postId, String reactionType) {
        new Thread(() -> {
            commentRepository.setCommentReaction(commentId, currentUserId, reactionType);
            loadComments(postId, currentUserId);
        }).start();
    }

    public void toggleLikePost(int postId, int currentUserId) {
        new Thread(() -> {
            postRepository.toggleLikePost(postId, currentUserId);
            loadPost(postId, currentUserId);
        }).start();
    }

    public void reportPost(int postId, int currentUserId, String reason, Runnable onSuccess, Runnable onError) {
        new Thread(() -> {
            boolean success = postRepository.reportPost(postId, currentUserId, reason);
            Handler mainHandler = new Handler(Looper.getMainLooper());
            if (success) {
                mainHandler.post(() -> {
                    if (onSuccess != null) onSuccess.run();
                });
            } else {
                mainHandler.post(() -> {
                    if (onError != null) onError.run();
                });
            }
        }).start();
    }

    public void reportComment(int commentId, int currentUserId, int postId, Runnable onSuccess, Runnable onError) {
        new Thread(() -> {
            boolean success = commentRepository.reportComment(commentId, currentUserId);
            Handler mainHandler = new Handler(Looper.getMainLooper());
            if (success) {
                loadComments(postId, currentUserId);
                mainHandler.post(() -> {
                    if (onSuccess != null) onSuccess.run();
                });
            } else {
                mainHandler.post(() -> {
                    if (onError != null) onError.run();
                });
            }
        }).start();
    }

    public void editComment(int commentId, int postId, int currentUserId, String newContent, Runnable onSuccess, Runnable onError) {
        new Thread(() -> {
            boolean success = commentRepository.editComment(commentId, newContent);
            Handler mainHandler = new Handler(Looper.getMainLooper());
            if (success) {
                loadComments(postId, currentUserId);
                mainHandler.post(() -> {
                    if (onSuccess != null) onSuccess.run();
                });
            } else {
                mainHandler.post(() -> {
                    if (onError != null) onError.run();
                });
            }
        }).start();
    }
}
