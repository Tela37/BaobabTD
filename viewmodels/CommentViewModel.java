package td.teladoum.baobab.viewmodels;

import android.app.Application;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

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

    public void loadComments(int postId, int currentUserId) {
        if (postId <= 0) return;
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
    private static final int MAX_COMMENT_DEPTH = 5;

    private List<CommentScreenItem> buildScreenItems(Post post, List<Comment> allComments) {
        List<CommentScreenItem> screenItems = new ArrayList<>();

        if (post != null) {
            screenItems.add(
                    new CommentScreenItem(
                            CommentScreenItem.TYPE_POST_HEADER,
                            post
                    )
            );
        }

        if (allComments == null || allComments.isEmpty()) {
            return screenItems;
        }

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
                if (parentMissing) {
                    // Repair orphan: treat as root comment
                    comment.setParentId(null);
                    comment.setRootCommentId(comment.getId());
                    comment.setDepth(0);
                }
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

        Set<Integer> globalVisited = new HashSet<>();

        for (Comment root : rootComments) {
            addCommentAndChildren(root, 0, childrenMap, commentMap, screenItems, globalVisited, new HashSet<>());
        }

        // Second pass: pure cycles or unreachable subtrees
        for (Comment comment : allComments) {
            if (comment == null) {
                continue;
            }
            int commentId = comment.getId();
            if (!globalVisited.contains(commentId)) {
                android.util.Log.w("CommentTree", "Sous-arbre inaccessible ou cycle pur détecté. Promotion en racine : " + commentId);
                addCommentAndChildren(comment, 0, childrenMap, commentMap, screenItems, globalVisited, new HashSet<>());
            }
        }

        if (rootComments.size() + allComments.size() > 50) {
            int remaining = Math.max(0, allComments.size() - 50);
            if (remaining > 0) {
                screenItems.add(
                        new CommentScreenItem(
                                CommentScreenItem.TYPE_LOAD_MORE_COMMENTS,
                                new LoadMoreCommentsItem(remaining)
                        )
                );
            }
        }

        return screenItems;
    }

    private void addCommentAndChildren(
            Comment comment,
            int level,
            Map<Integer, List<Comment>> childrenMap,
            Map<Integer, Comment> commentMap,
            List<CommentScreenItem> items,
            Set<Integer> globalVisited,
            Set<Integer> currentPath) {

        if (comment == null) return;
        int commentId = comment.getId();

        if (currentPath.contains(commentId)) {
            android.util.Log.e("CommentTree", "Cycle détecté : " + currentPath + " -> " + commentId);
            return;
        }

        if (globalVisited.contains(commentId)) {
            return;
        }

        if (level > MAX_COMMENT_DEPTH) {
            return;
        }

        globalVisited.add(commentId);
        currentPath.add(commentId);

        int itemType = (level == 0) ? CommentScreenItem.TYPE_COMMENT : (comment.isDeleted() ? CommentScreenItem.TYPE_DELETED_COMMENT : CommentScreenItem.TYPE_REPLY);

        Comment directParent = comment.getParentId() != null ? commentMap.get(comment.getParentId()) : null;
        if (directParent != null) {
            if (directParent.isDeleted()) {
                comment.setParentAuthorName("Commentaire supprimé");
            } else {
                comment.setParentAuthorName(directParent.getAuthorName() != null ? directParent.getAuthorName() : "Utilisateur");
            }
        }

        items.add(
                new CommentScreenItem(
                        itemType,
                        comment,
                        level
                )
        );

        List<Comment> children = childrenMap.get(commentId);
        if (children != null && !children.isEmpty()) {
            children.sort((c1, c2) -> {
                if (c1.getCreatedAt() == null || c2.getCreatedAt() == null) return 0;
                return c1.getCreatedAt().compareTo(c2.getCreatedAt());
            });

            boolean expanded = expandedCommentIds.contains(commentId);
            int maxVisible = 3;
            int visibleCount = expanded ? children.size() : Math.min(maxVisible, children.size());

            for (int i = 0; i < visibleCount; i++) {
                Comment child = children.get(i);
                addCommentAndChildren(child, level + 1, childrenMap, commentMap, items, globalVisited, currentPath);
            }

            int hiddenCount = children.size() - visibleCount;
            if (hiddenCount > 0 || expanded) {
                items.add(
                        new CommentScreenItem(
                                CommentScreenItem.TYPE_LOAD_MORE_REPLIES,
                                new LoadMoreRepliesItem(commentId, hiddenCount, expanded),
                                level + 1
                        )
                );
            }
        }

        currentPath.remove(commentId);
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
                CommentThread thread = new CommentThread(c);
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
                    CommentThread thread = new CommentThread(c);
                    parentMap.put(c.getId(), thread);
                    rootThreads.add(thread);
                }
            }
        }

        return rootThreads;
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
