package td.teladoum.baobab.adapters;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;

import td.teladoum.baobab.models.Comment;
import td.teladoum.baobab.models.CommentScreenItem;
import td.teladoum.baobab.models.LoadMoreCommentsItem;
import td.teladoum.baobab.models.LoadMoreRepliesItem;
import td.teladoum.baobab.models.Post;

/**
 * Comparaison sécurisée des éléments affichés
 * dans CommentScreenAdapter.
 *
 * Utilise des instantanés indépendants afin de
 * détecter les changements des objets mutables.
 */
public final class CommentScreenDiffCallback
        extends DiffUtil.Callback {

    private final List<Snapshot> oldItems;
    private final List<Snapshot> newItems;

    public CommentScreenDiffCallback(
            @NonNull List<Snapshot> oldItems,
            @NonNull List<Snapshot> newItems) {

        this.oldItems = new ArrayList<>(oldItems);
        this.newItems = new ArrayList<>(newItems);
    }

    // =====================================================
    // DIFFUTIL
    // =====================================================

    @Override
    public int getOldListSize() {
        return oldItems.size();
    }

    @Override
    public int getNewListSize() {
        return newItems.size();
    }

    @Override
    public boolean areItemsTheSame(
            int oldPosition,
            int newPosition) {

        Snapshot oldItem = oldItems.get(oldPosition);
        Snapshot newItem = newItems.get(newPosition);

        // Un changement de type implique un ViewHolder different.
        // DiffUtil doit alors remplacer la ligne au lieu de la rebinder
        // (commentaire, reponse et commentaire supprime).
        return oldItem.stableId == newItem.stableId
                && oldItem.type == newItem.type;
    }

    @Override
    public boolean areContentsTheSame(
            int oldPosition,
            int newPosition) {

        Snapshot oldItem = oldItems.get(oldPosition);
        Snapshot newItem = newItems.get(newPosition);

        return oldItem.type == newItem.type
                && oldItem.level == newItem.level
                && Objects.equals(
                oldItem.content,
                newItem.content
        );
    }

    private static boolean isCommentType(int type) {

        return type == CommentScreenItem.TYPE_COMMENT
                || type == CommentScreenItem.TYPE_REPLY
                || type == CommentScreenItem.TYPE_DELETED_COMMENT;
    }

    // =====================================================
    // SNAPSHOT
    // =====================================================

    public static final class Snapshot {

        public final long stableId;
        public final int type;
        public final int level;
        public final String content;

        private Snapshot(
                long stableId,
                int type,
                int level,
                String content) {

            this.stableId = stableId;
            this.type = type;
            this.level = level;
            this.content = content;
        }
    }

    // =====================================================
    // CAPTURE DES DONNEES
    // =====================================================

    @NonNull
    public static List<Snapshot> capture(
            List<CommentScreenItem> items,
            int postId) {

        List<Snapshot> result = new ArrayList<>();

        if (items == null || items.isEmpty()) {
            return result;
        }

        Set<Long> usedIds = new HashSet<>();

        for (CommentScreenItem original : items) {

            if (original == null) {
                continue;
            }

            // Copie indépendante des modèles.
            CommentScreenItem item = original.cloneItem();

            int type = item.getType();
            Object data = item.getData();

            long stableId = getStableId(
                    type,
                    data,
                    postId
            );

            if (stableId == RecyclerView.NO_ID) {
                continue;
            }

            // Éviter plusieurs éléments possédant
            // le même identifiant stable.
            if (!usedIds.add(stableId)) {
                continue;
            }

            String signature =
                    buildContentSignature(type, data);

            result.add(
                    new Snapshot(
                            stableId,
                            type,
                            item.getLevel(),
                            signature
                    )
            );
        }

        return result;
    }

    // =====================================================
    // IDENTIFIANTS STABLES
    // =====================================================

    public static long getStableId(
            int type,
            Object data,
            int postId) {

        long namespace;
        long entityId;

        switch (type) {

            case CommentScreenItem.TYPE_POST_HEADER:

                if (!(data instanceof Post)) {
                    return RecyclerView.NO_ID;
                }

                namespace = 1L;
                entityId = ((Post) data).getId();

                if (entityId <= 0) {
                    return RecyclerView.NO_ID;
                }

                break;

            case CommentScreenItem.TYPE_COMMENT:
            case CommentScreenItem.TYPE_REPLY:
            case CommentScreenItem.TYPE_DELETED_COMMENT:

                if (!(data instanceof Comment)) {
                    return RecyclerView.NO_ID;
                }

                namespace = 2L;
                entityId = ((Comment) data).getId();

                if (entityId <= 0) {
                    return RecyclerView.NO_ID;
                }

                break;

            case CommentScreenItem.TYPE_LOAD_MORE_REPLIES:

                if (!(data instanceof LoadMoreRepliesItem)) {
                    return RecyclerView.NO_ID;
                }

                namespace = 3L;

                entityId =
                        ((LoadMoreRepliesItem) data)
                                .getParentCommentId();

                if (entityId <= 0) {
                    return RecyclerView.NO_ID;
                }

                break;

            case CommentScreenItem.TYPE_LOAD_MORE_COMMENTS:

                if (!(data instanceof LoadMoreCommentsItem)
                        || postId <= 0) {

                    return RecyclerView.NO_ID;
                }

                namespace = 4L;
                entityId = postId;
                break;

            case CommentScreenItem.TYPE_LOADING:

                if (postId <= 0) {
                    return RecyclerView.NO_ID;
                }

                namespace = 5L;
                entityId = postId;
                break;

            default:
                return RecyclerView.NO_ID;
        }

        return (namespace << 32)
                | (entityId & 0xFFFFFFFFL);
    }

    // =====================================================
    // SIGNATURE DES DONNEES
    // =====================================================

    private static String buildContentSignature(
            int type,
            Object data) {

        StringBuilder signature = new StringBuilder();

        append(signature, type);

        if (data instanceof Comment) {

            Comment c = (Comment) data;

            append(signature, c.getId());
            append(signature, c.getPostId());
            append(signature, c.getUserId());

            append(signature, c.getParentId());
            append(signature, c.getRootCommentId());

            append(signature, c.getContent());
            append(signature, c.getAuthorName());
            append(signature, c.getAuthorProfileImage());
            append(signature, c.getParentAuthorName());

            append(signature, c.getImagePath());
            append(signature, c.getImageIndex());
            append(signature, c.getCreatedAt());

            append(signature, c.getLikesCount());
            append(signature, c.isLikedByCurrentUser());
            append(signature, c.getUserReactionType());

            append(signature, c.isDeleted());
            append(signature, c.getDeletedAt());

            append(signature, c.isEdited());
            append(signature, c.getLastModifiedAt());

            append(signature, c.getVersion());
            append(signature, c.isPinned());
            append(signature, c.getDepth());

            append(signature, c.getReportCount());
            append(signature, c.getFirebaseUid());

            Map<String, Integer> reactions =
                    c.getReactionCounts();

            if (reactions != null) {

                Map<String, Integer> sorted =
                        new TreeMap<>(reactions);

                append(signature, sorted.toString());

            } else {

                append(signature, null);
            }

        } else if (data instanceof Post) {

            Post p = (Post) data;

            append(signature, p.getId());
            append(signature, p.getUserId());

            append(signature, p.getContent());
            append(signature, p.getAuthorName());
            append(signature, p.getAuthorProfileImage());

            append(signature, p.getImagePath());
            append(signature, p.getVideoPath());

            append(signature, p.getCreatedAt());

            append(signature, p.getLikesCount());
            append(signature, p.getCommentsCount());
            append(signature, p.getSharesCount());

            append(signature, p.isLikedByCurrentUser());
            append(signature, p.getUserReactionType());

            append(signature, p.isSensitive());
            append(signature, p.isSavedByCurrentUser());
            append(signature, p.isPinned());

            append(signature, p.getPollQuestion());
            append(signature, p.getPollOptions());
            append(signature, p.getPollVotes());
            append(signature, p.getUserVotedOption());

            append(signature, p.getReportCount());
            append(signature, p.getWallUserId());
            append(signature, p.getWallUserName());

            append(signature, p.getFirebaseUid());

            List<String> images = p.getImageList();

            if (images != null) {

                append(
                        signature,
                        new ArrayList<>(images).toString()
                );

            } else {

                append(signature, null);
            }

        } else if (data instanceof LoadMoreRepliesItem) {

            LoadMoreRepliesItem replies =
                    (LoadMoreRepliesItem) data;

            append(signature, replies.getParentCommentId());
            append(signature, replies.getHiddenRepliesCount());
            append(signature, replies.isExpanded());

        } else if (data instanceof LoadMoreCommentsItem) {

            LoadMoreCommentsItem comments =
                    (LoadMoreCommentsItem) data;

            append(
                    signature,
                    comments.getRemainingComments()
            );
        }

        return signature.toString();
    }

    // =====================================================
    // ENCODAGE DES VALEURS
    // =====================================================

    private static void append(
            StringBuilder builder,
            Object value) {

        if (value == null) {

            builder.append("-1:");

            return;
        }

        String text = String.valueOf(value);

        builder.append(text.length())
                .append(':')
                .append(text);
    }
}