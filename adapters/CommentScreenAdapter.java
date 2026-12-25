package td.teladoum.baobab.adapters;

import android.content.Context;
import android.graphics.Color;
import android.os.Looper;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.imageview.ShapeableImageView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import td.teladoum.baobab.R;
import td.teladoum.baobab.models.Comment;
import td.teladoum.baobab.models.CommentScreenItem;
import td.teladoum.baobab.models.LoadMoreCommentsItem;
import td.teladoum.baobab.models.LoadMoreRepliesItem;
import td.teladoum.baobab.models.Post;
import td.teladoum.baobab.utils.DateUtils;
import td.teladoum.baobab.utils.ImageUtils;

/**
 * Adaptateur complet style Facebook pour l'écran de commentaires (CommenterActivity).
 * Gère tous les types de CommentScreenItem : Post Header, Commentaire, Réponse, Load More Replies/Comments, Deleted Comment, Loading.
 */
public class CommentScreenAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private Post currentPost;
    private final List<CommentScreenItem> screenItems = new ArrayList<>();
    private final int currentUserId;
    private final OnCommentScreenListener listener;
    private List<CommentScreenDiffCallback.Snapshot> previousSnapshots = new ArrayList<>();

    public interface OnCommentScreenListener {
        void onLikePost(Post post);
        void onSharePost(Post post);
        void onCommentPost(Post post);
        void onReportPost(Post post);
        void onLikeComment(Comment comment);
        void onReactionClick(Comment comment, String reactionType);
        void onReplyComment(Comment comment);
        void onEditComment(Comment comment);
        void onReportComment(Comment comment);
        void onUserClick(int userId);
        void onImageClick(ArrayList<String> imageList, int initialIndex);
        void onLoadMoreReplies(LoadMoreRepliesItem item);
        void onLoadMoreComments(LoadMoreCommentsItem item);
    }

    public CommentScreenAdapter(int currentUserId, OnCommentScreenListener listener) {
        this.currentUserId = currentUserId;
        this.listener = listener;
        setHasStableIds(true);
    }

    public void setPost(Post post) {

        if (post == null) {
            return;
        }

        if (Looper.myLooper() != Looper.getMainLooper()) {

            Post copy = new Post(post);

            new android.os.Handler(
                    Looper.getMainLooper()
            ).post(() -> setPost(copy));

            return;
        }

        currentPost = new Post(post);

        List<CommentScreenItem> updatedItems =
                copyItems(screenItems);

        boolean found = false;

        for (int i = 0; i < updatedItems.size(); i++) {

            CommentScreenItem item = updatedItems.get(i);

            if (item != null && item.isPostHeader()) {

                updatedItems.set(
                        i,
                        new CommentScreenItem(
                                CommentScreenItem.TYPE_POST_HEADER,
                                new Post(currentPost),
                                item.getLevel()
                        )
                );

                found = true;
                break;
            }
        }

        if (!found) {

            updatedItems.add(
                    0,
                    new CommentScreenItem(
                            CommentScreenItem.TYPE_POST_HEADER,
                            new Post(currentPost)
                    )
            );
        }

        updateItems(updatedItems);
    }

    private List<CommentScreenItem> copyItems(
            List<CommentScreenItem> source) {

        List<CommentScreenItem> copies = new ArrayList<>();

        if (source == null) {
            return copies;
        }

        for (CommentScreenItem item : source) {

            if (item != null) {
                copies.add(item.cloneItem());
            }
        }

        return copies;
    }

    private List<CommentScreenItem> prepareItems(
            List<CommentScreenItem> source) {

        List<CommentScreenItem> result = new ArrayList<>();

        if (source == null) {
            return result;
        }

        Set<Long> usedIds = new HashSet<>();

        int postId = currentPost != null
                ? currentPost.getId()
                : 0;

        for (CommentScreenItem original : source) {

            if (original == null) {
                continue;
            }

            CommentScreenItem item = original.cloneItem();

            long stableId =
                    CommentScreenDiffCallback.getStableId(
                            item.getType(),
                            item.getData(),
                            postId
                    );

            if (stableId == RecyclerView.NO_ID) {
                continue;
            }

            if (!usedIds.add(stableId)) {
                continue;
            }

            result.add(item);
        }

        return result;
    }



    private void synchronizePostHeader(
            List<CommentScreenItem> items) {

        if (items == null || currentPost == null) {
            return;
        }

        for (int i = 0; i < items.size(); i++) {

            CommentScreenItem item = items.get(i);

            if (item == null || !item.isPostHeader()) {
                continue;
            }

            items.set(
                    i,
                    new CommentScreenItem(
                            CommentScreenItem.TYPE_POST_HEADER,
                            new Post(currentPost),
                            item.getLevel()
                    )
            );

            return;
        }
    }

    public void updateItems(List<CommentScreenItem> newItems) {

        // RecyclerView doit être modifié sur le thread principal.
        if (Looper.myLooper() != Looper.getMainLooper()) {
            // Capturer un etat stable avant le passage au thread UI.
            final List<CommentScreenItem> pendingItems = copyItems(newItems);
            new android.os.Handler(
                    Looper.getMainLooper()
            ).post(() -> updateItems(pendingItems));
            return;
        }

        // 1. Préparer la nouvelle liste :
        // copies indépendantes + identifiants uniques.
        List<CommentScreenItem> preparedItems =
                prepareItems(newItems);

        synchronizePostHeader(preparedItems);

        // 2. Utiliser la même liste pour les instantanés.
        int postId = currentPost != null
                ? currentPost.getId()
                : 0;

        List<CommentScreenDiffCallback.Snapshot> newSnapshots =
                CommentScreenDiffCallback.capture(
                        preparedItems,
                        postId
                );

        if (preparedItems.size() != newSnapshots.size()) {

            android.util.Log.e(
                    "CommentScreenAdapter",
                    String.format(java.util.Locale.ROOT,
                            "Incohérence DiffUtil :" +
                                    " %d éléments contre %d instantanés",
                            preparedItems.size(),
                            newSnapshots.size())
            );

            return;
        }

        // 3. Calculer les différences.
        DiffUtil.DiffResult diffResult =
                DiffUtil.calculateDiff(
                        new CommentScreenDiffCallback(
                                previousSnapshots,
                                newSnapshots
                        ),
                        false
                );

        // 4. Remplacer les éléments affichés.
        screenItems.clear();
        screenItems.addAll(preparedItems);

        // 5. Conserver les instantanés correspondants.
        previousSnapshots = newSnapshots;

        // 6. Appliquer les changements ciblés.
        diffResult.dispatchUpdatesTo(this);
    }

    @Override
    public void onViewRecycled(@NonNull RecyclerView.ViewHolder holder) {
        if (holder instanceof CommentViewHolder) {
            CommentViewHolder h = (CommentViewHolder) holder;
            ImageUtils.clearImage(h.imgCommentAuthorAvatar);
            ImageUtils.clearImage(h.imgCommentImage);
            h.imgCommentImage.setOnClickListener(null);
            h.imgCommentAuthorAvatar.setOnClickListener(null);
            h.tvCommentAuthorName.setOnClickListener(null);
            if (h.tvLikeComment != null) {
                h.tvLikeComment.setOnClickListener(null);
                h.tvLikeComment.setOnLongClickListener(null);
            }
            if (h.reply_sous_comment != null) h.reply_sous_comment.setOnClickListener(null);
            if (h.tvReportComment != null) h.tvReportComment.setOnClickListener(null);
        } else if (holder instanceof PostHeaderViewHolder) {
            PostHeaderViewHolder h = (PostHeaderViewHolder) holder;
            ImageUtils.clearImage(h.imgPostAuthorAvatar);
            ImageUtils.clearImage(h.imgPostImage);
            for (int i = 0; i < h.layoutMultiImagesContainer.getChildCount(); i++) {
                View child = h.layoutMultiImagesContainer.getChildAt(i);
                if (child instanceof ImageView) ImageUtils.clearImage((ImageView) child);
            }
            h.layoutMultiImagesContainer.removeAllViews();
        }
        super.onViewRecycled(holder);
    }

    @Override
    public int getItemViewType(int position) {
        if (position >= 0 && position < screenItems.size()) {
            return screenItems.get(position).getType();
        }
        return CommentScreenItem.TYPE_COMMENT;
    }

    @Override
    public int getItemCount() {
        return screenItems.size();
    }

    @Override
    public long getItemId(int position) {

        if (position < 0 || position >= screenItems.size()) {
            return RecyclerView.NO_ID;
        }

        CommentScreenItem item = screenItems.get(position);

        if (item == null) {
            return RecyclerView.NO_ID;
        }

        int postId = currentPost != null
                ? currentPost.getId()
                : 0;

        // Utiliser exactement le même calcul
        // que CommentScreenDiffCallback.
        return CommentScreenDiffCallback.getStableId(
                item.getType(),
                item.getData(),
                postId
        );
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        switch (viewType) {
            case CommentScreenItem.TYPE_POST_HEADER: {
                View view = inflater.inflate(R.layout.item_post_header, parent, false);
                return new PostHeaderViewHolder(view);
            }
            case CommentScreenItem.TYPE_REPLY: {
                View view = inflater.inflate(R.layout.item_comment, parent, false);
                // Indentation pour les réponses (style Facebook)
                RecyclerView.LayoutParams params = (RecyclerView.LayoutParams) view.getLayoutParams();
                if (params == null) {
                    params = new RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                }
                params.leftMargin = (int) (40 * parent.getContext().getResources().getDisplayMetrics().density);
                view.setLayoutParams(params);
                return new CommentViewHolder(view);
            }
            case CommentScreenItem.TYPE_LOAD_MORE_REPLIES: {
                View view = inflater.inflate(R.layout.item_load_more_replies, parent, false);
                return new LoadMoreRepliesViewHolder(view);
            }
            case CommentScreenItem.TYPE_LOAD_MORE_COMMENTS: {
                TextView tv = new TextView(parent.getContext());
                tv.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                int pad = (int) (16 * parent.getContext().getResources().getDisplayMetrics().density);
                tv.setPadding(pad, pad, pad, pad);
                tv.setGravity(Gravity.CENTER);
                tv.setTextColor(ContextCompat.getColor(parent.getContext(), R.color.text_color_bleu));
                tv.setTextSize(14f);
                tv.setTypeface(null, android.graphics.Typeface.BOLD);
                return new LoadMoreCommentsViewHolder(tv);
            }
            case CommentScreenItem.TYPE_LOADING: {
                ProgressBar pb = new ProgressBar(parent.getContext());
                int size = (int) (40 * parent.getContext().getResources().getDisplayMetrics().density);
                RecyclerView.LayoutParams params = new RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, size);
                params.setMargins(0, 24, 0, 24);
                pb.setLayoutParams(params);
                return new LoadingViewHolder(pb);
            }
            case CommentScreenItem.TYPE_DELETED_COMMENT:
            case CommentScreenItem.TYPE_COMMENT:
            default: {
                View view = inflater.inflate(R.layout.item_comment, parent, false);
                RecyclerView.LayoutParams params = (RecyclerView.LayoutParams) view.getLayoutParams();
                if (params == null) {
                    params = new RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                }
                params.leftMargin = 0;
                view.setLayoutParams(params);
                return new CommentViewHolder(view);
            }
        }
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        CommentScreenItem item = screenItems.get(position);
        if (holder instanceof PostHeaderViewHolder && item.getData() instanceof Post) {
            ((PostHeaderViewHolder) holder).bind((Post) item.getData(), listener);
        } else if (holder instanceof CommentViewHolder && item.getData() instanceof Comment) {
            ((CommentViewHolder) holder).bind((Comment) item.getData(), currentUserId, item.isDeletedComment(), item.getLevel(), listener);
        } else if (holder instanceof LoadMoreRepliesViewHolder && item.getData() instanceof LoadMoreRepliesItem) {
            ((LoadMoreRepliesViewHolder) holder).bind((LoadMoreRepliesItem) item.getData(), listener);
        } else if (holder instanceof LoadMoreCommentsViewHolder && item.getData() instanceof LoadMoreCommentsItem) {
            ((LoadMoreCommentsViewHolder) holder).bind((LoadMoreCommentsItem) item.getData(), listener);
        }
    }

    // --- ViewHolder Post Header ---
    public static class PostHeaderViewHolder extends RecyclerView.ViewHolder {
        private final ImageView imgPostAuthorAvatar, imgPostImage;
        private final TextView tvPostAuthorName, tvPostTime, tvPostContent;
        private final TextView tvLikesCount, tvCommentsCount, tvSharesCount;
        private final com.google.android.material.button.MaterialButton btnLikePost, btnCommentCount, btnSharePost;
        private final HorizontalScrollView scrollMultiImages;
        private final LinearLayout layoutMultiImagesContainer;

        public PostHeaderViewHolder(@NonNull View itemView) {
            super(itemView);
            imgPostAuthorAvatar = itemView.findViewById(R.id.imgPostAuthorAvatar);
            imgPostImage = itemView.findViewById(R.id.imgPostImage);
            tvPostAuthorName = itemView.findViewById(R.id.tvPostAuthorName);
            tvPostTime = itemView.findViewById(R.id.tvPostTime);
            tvPostContent = itemView.findViewById(R.id.tvPostContent);
            tvLikesCount = itemView.findViewById(R.id.tvLikesCount);
            tvCommentsCount = itemView.findViewById(R.id.tvCommentsCount);
            tvSharesCount = itemView.findViewById(R.id.tvSharesCount);
            btnLikePost = itemView.findViewById(R.id.btnLikePost);
            btnCommentCount = itemView.findViewById(R.id.btnCommentCount);
            btnSharePost = itemView.findViewById(R.id.btnSharePost);
            scrollMultiImages = itemView.findViewById(R.id.scrollMultiImages);
            layoutMultiImagesContainer = itemView.findViewById(R.id.layoutMultiImagesContainer);
        }

        public void bind(Post post, OnCommentScreenListener listener) {
            if (post == null) return;
            Context ctx = itemView.getContext();

            tvPostAuthorName.setText(post.getAuthorName() != null ? post.getAuthorName() : ctx.getString(R.string.default_user));
            tvPostTime.setText(post.getCreatedAt());
            ImageUtils.loadProfileImage(ctx, post.getAuthorProfileImage(), imgPostAuthorAvatar);

            if (post.getContent() != null && !post.getContent().trim().isEmpty()) {
                tvPostContent.setVisibility(View.VISIBLE);
                tvPostContent.setText(post.getContent());
            } else {
                tvPostContent.setVisibility(View.GONE);
            }

            tvCommentsCount.setText(ctx.getString(R.string.comments_count_format, post.getCommentsCount()));
            if (tvSharesCount != null) {
                int shares = post.getSharesCount();
                tvSharesCount.setText(String.valueOf(shares));
                tvSharesCount.setVisibility(shares > 0 ? View.VISIBLE : View.GONE);
            }

            updateLikeState(post, this);
            bindImages(post, this, listener);

            View.OnClickListener authorClickListener = v -> {
                if (listener != null) listener.onUserClick(post.getUserId());
            };
            imgPostAuthorAvatar.setOnClickListener(authorClickListener);
            tvPostAuthorName.setOnClickListener(authorClickListener);

            if (btnLikePost != null) {
                btnLikePost.setOnClickListener(v -> {
                    if (listener != null) listener.onLikePost(post);
                });
            }

            if (btnCommentCount != null) {
                btnCommentCount.setOnClickListener(v -> {
                    if (listener != null) listener.onCommentPost(post);
                });
            }

            if (btnSharePost != null) {
                btnSharePost.setOnClickListener(v -> {
                    if (listener != null) listener.onSharePost(post);
                });
            }
        }

        private void updateLikeState(Post post, PostHeaderViewHolder holder) {
            String reaction = post.getUserReactionType();
            int greenColor = ContextCompat.getColor(holder.itemView.getContext(), R.color.colorPrimary);
            int grayColor = ContextCompat.getColor(holder.itemView.getContext(), R.color.color_757575);

            holder.btnLikePost.setText("");
            if (post.isLikedByCurrentUser() || "LIKE".equalsIgnoreCase(reaction)) {
                holder.btnLikePost.setIconResource(R.drawable.bao_like_rempli);
                holder.btnLikePost.setIconTint(android.content.res.ColorStateList.valueOf(greenColor));
                holder.btnLikePost.setContentDescription("Annuler J'aime");
            } else {
                holder.btnLikePost.setIconResource(R.drawable.bao_like_vide);
                holder.btnLikePost.setIconTint(android.content.res.ColorStateList.valueOf(grayColor));
                holder.btnLikePost.setContentDescription("J'aime");
            }

            holder.tvLikesCount.setText(holder.itemView.getContext().getString(R.string.likes_count_format, post.getLikesCount()));
        }

        private void bindImages(Post post, PostHeaderViewHolder holder, OnCommentScreenListener listener) {
            List<String> images = post.getImageList();
            Context ctx = holder.itemView.getContext();
            ImageUtils.clearImage(holder.imgPostImage);
            holder.imgPostImage.setOnClickListener(null);
            for (int j = 0; j < holder.layoutMultiImagesContainer.getChildCount(); j++) {
                View old = holder.layoutMultiImagesContainer.getChildAt(j);
                if (old instanceof ImageView) ImageUtils.clearImage((ImageView) old);
            }
            holder.layoutMultiImagesContainer.removeAllViews();
            holder.scrollMultiImages.setVisibility(View.GONE);

            if (images == null || images.isEmpty()) {
                holder.imgPostImage.setVisibility(View.GONE);
                holder.scrollMultiImages.setVisibility(View.GONE);
                return;
            }

            holder.imgPostImage.setVisibility(View.VISIBLE);
            ImageUtils.loadFullImage(ctx, images.get(0), holder.imgPostImage);

            holder.imgPostImage.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onImageClick(new ArrayList<>(images), 0);
                }
            });

            if (images.size() > 1) {
                holder.scrollMultiImages.setVisibility(View.VISIBLE);
                for (int i = 0; i < images.size(); i++) {
                    final int index = i;
                    ImageView thumbnail = new ImageView(ctx);
                    int size = (int) (60 * ctx.getResources().getDisplayMetrics().density);
                    LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(size, size);
                    params.rightMargin = 8;
                    thumbnail.setLayoutParams(params);
                    thumbnail.setScaleType(ImageView.ScaleType.CENTER_CROP);

                    ImageUtils.loadPostImage(ctx, images.get(index), thumbnail);

                    thumbnail.setOnClickListener(v -> {
                        ImageUtils.loadFullImage(ctx, images.get(index), holder.imgPostImage);
                        holder.imgPostImage.setOnClickListener(view -> {
                            if (listener != null) {
                                listener.onImageClick(new ArrayList<>(images), index);
                            }
                        });
                    });

                    holder.layoutMultiImagesContainer.addView(thumbnail);
                }
            } else {
                holder.scrollMultiImages.setVisibility(View.GONE);
            }
        }
    }

    // --- ViewHolder Comment / Reply / Deleted Comment ---
    public static class CommentViewHolder extends RecyclerView.ViewHolder {
        private final ShapeableImageView imgCommentAuthorAvatar;
        private final TextView tvCommentAuthorName, tvCommentContent, tvCommentTime, tvReplyTarget;
        private final ImageView imgCommentImage;
        private final com.google.android.material.button.MaterialButton tvLikeComment;
        private final TextView tvCommentLikesCount;
        private final com.google.android.material.button.MaterialButton reply_sous_comment;
        private final com.google.android.material.button.MaterialButton tvReportComment;

        public CommentViewHolder(@NonNull View itemView) {
            super(itemView);
            imgCommentAuthorAvatar = itemView.findViewById(R.id.imgCommentAuthorAvatar);
            tvCommentAuthorName = itemView.findViewById(R.id.tvCommentAuthorName);
            tvCommentContent = itemView.findViewById(R.id.tvCommentContent);
            tvCommentTime = itemView.findViewById(R.id.tvCommentTime);
            tvReplyTarget = itemView.findViewById(R.id.tvReplyTarget);
            imgCommentImage = itemView.findViewById(R.id.imgCommentImage);
            tvLikeComment = itemView.findViewById(R.id.tvLikeComment);
            tvCommentLikesCount = itemView.findViewById(R.id.tvCommentLikesCount);
            reply_sous_comment = itemView.findViewById(R.id.reply_sous_comment);
            tvReportComment = itemView.findViewById(R.id.tvReportComment);
        }

        public void bind(Comment comment, int currentUserId, boolean isDeleted, int level, OnCommentScreenListener listener) {
            if (comment == null) return;
            Context ctx = itemView.getContext();
            // Chaque liaison invalide les demandes d'images precedentes.
            ImageUtils.clearImage(imgCommentAuthorAvatar);
            ImageUtils.clearImage(imgCommentImage);
            imgCommentImage.setOnClickListener(null);
            imgCommentAuthorAvatar.setOnClickListener(null);
            tvCommentAuthorName.setOnClickListener(null);
            imgCommentAuthorAvatar.setBackground(null);
            imgCommentAuthorAvatar.setPadding(0, 0, 0, 0);
            if (tvCommentTime != null) {
                tvCommentTime.setText(DateUtils.formatRelativeDate(comment.getCreatedAt(), ctx));
            }
            tvCommentLikesCount.setVisibility(View.GONE);
            if (tvLikeComment != null) {
                tvLikeComment.setVisibility(View.GONE);
                tvLikeComment.setOnClickListener(null);
                tvLikeComment.setOnLongClickListener(null);
            }
            if (reply_sous_comment != null) {
                reply_sous_comment.setVisibility(View.GONE);
                reply_sous_comment.setOnClickListener(null);
            }
            if (tvReportComment != null) {
                tvReportComment.setVisibility(View.GONE);
                tvReportComment.setOnClickListener(null);
            }
            imgCommentImage.setVisibility(View.GONE);
            int effectiveLevel = comment.getDepth() > 0 ? comment.getDepth() : level;
            int displayLevel = Math.max(
                    0,
                    Math.min(effectiveLevel, 2)
            );
            int marginStart = (int) (displayLevel * 20 * ctx.getResources().getDisplayMetrics().density);
            ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) itemView.getLayoutParams();
            if (params == null) {
                params = new ViewGroup.MarginLayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            }
            params.leftMargin = marginStart;
            itemView.setLayoutParams(params);

            if (tvReplyTarget != null) {
                if (comment.getParentId() != null && comment.getParentId() > 0) {
                    tvReplyTarget.setVisibility(View.VISIBLE);
                    String targetName = comment.getParentAuthorName() != null ? comment.getParentAuthorName() : "Utilisateur";
                    tvReplyTarget.setText("↩ " + targetName);
                } else {
                    tvReplyTarget.setVisibility(View.GONE);
                }
            }

            if (isDeleted || comment.isDeleted()) {
                tvCommentAuthorName.setText(itemView.getContext().getString(R.string.label_deleted_user));
                tvCommentContent.setText(itemView.getContext().getString(R.string.label_deleted_comment));
                tvCommentContent.setTextColor(Color.GRAY);
                imgCommentAuthorAvatar.setImageResource(R.drawable.ic_profile);
                if (tvReplyTarget != null) tvReplyTarget.setVisibility(View.GONE);
                if (reply_sous_comment != null) reply_sous_comment.setVisibility(View.GONE);
                if (tvReportComment != null) tvReportComment.setVisibility(View.GONE);
                if (tvLikeComment != null) tvLikeComment.setVisibility(View.GONE);
                imgCommentImage.setVisibility(View.GONE);
                tvCommentLikesCount.setVisibility(View.GONE);
                return;
            }

            tvCommentAuthorName.setText(comment.getAuthorName() != null ? comment.getAuthorName() : ctx.getString(R.string.default_user));
            tvCommentContent.setText(comment.getContent());
            tvCommentContent.setTextColor(ContextCompat.getColor(ctx, R.color.chat_quote_text_dark));
            ImageUtils.loadProfileImage(ctx, comment.getAuthorProfileImage(), imgCommentAuthorAvatar);

            td.teladoum.baobab.repositories.StoryRepository storyRepo = new td.teladoum.baobab.repositories.StoryRepository(ctx);
            if (storyRepo.userHasActiveStory(comment.getUserId())) {
                imgCommentAuthorAvatar.setBackgroundResource(R.drawable.story_border);
                int pad = (int) (2 * ctx.getResources().getDisplayMetrics().density);
                imgCommentAuthorAvatar.setPadding(pad, pad, pad, pad);
            } else {
                imgCommentAuthorAvatar.setBackground(null);
                imgCommentAuthorAvatar.setPadding(0, 0, 0, 0);
            }

            tvCommentLikesCount.setVisibility(View.VISIBLE);
            tvCommentLikesCount.setText(ctx.getString(R.string.likes_count_format, comment.getLikesCount()));

            if (comment.getImagePath() != null && !comment.getImagePath().trim().isEmpty() && !comment.getImagePath().equalsIgnoreCase("null")) {
                imgCommentImage.setVisibility(View.VISIBLE);
                ImageUtils.loadFullImage(ctx, comment.getImagePath(), imgCommentImage);
                imgCommentImage.setOnClickListener(v -> {
                    if (listener != null) {
                        ArrayList<String> imgList = new ArrayList<>();
                        imgList.add(comment.getImagePath());
                        listener.onImageClick(imgList, 0);
                    }
                });
            } else {
                imgCommentImage.setVisibility(View.GONE);
            }

            if (tvLikeComment != null) {
                tvLikeComment.setVisibility(View.VISIBLE);
                tvLikeComment.setText("");
                int greenColor = ContextCompat.getColor(ctx, R.color.colorPrimary);
                int grayColor = ContextCompat.getColor(ctx, R.color.color_757575);

                if (comment.isLikedByCurrentUser() || "LIKE".equalsIgnoreCase(comment.getUserReactionType())) {
                    tvLikeComment.setIconResource(R.drawable.bao_like_rempli);
                    tvLikeComment.setIconTint(android.content.res.ColorStateList.valueOf(greenColor));
                    tvLikeComment.setContentDescription("Annuler J'aime");
                } else {
                    tvLikeComment.setIconResource(R.drawable.bao_like_vide);
                    tvLikeComment.setIconTint(android.content.res.ColorStateList.valueOf(grayColor));
                    tvLikeComment.setContentDescription("J'aime");
                }

                tvLikeComment.setOnClickListener(v -> {
                    if (listener != null) listener.onLikeComment(comment);
                });
                tvLikeComment.setOnLongClickListener(v -> {
                    showReactionPopup(ctx, comment, listener);
                    return true;
                });
            }

            if (reply_sous_comment != null) {
                reply_sous_comment.setVisibility(View.VISIBLE);
                reply_sous_comment.setOnClickListener(v -> {
                    if (listener != null) listener.onReplyComment(comment);
                });
            }

            if (tvReportComment != null) {
                tvReportComment.setVisibility(View.VISIBLE);
                tvReportComment.setOnClickListener(v -> {
                    if (listener != null) listener.onReportComment(comment);
                });
            }

            View.OnClickListener authorClick = v -> {
                if (listener != null && comment.getUserId() > 0) {
                    listener.onUserClick(comment.getUserId());
                }
            };
            imgCommentAuthorAvatar.setOnClickListener(authorClick);
            tvCommentAuthorName.setOnClickListener(authorClick);
        }
    }

    private static final String[] ALL_REACTION_EMOJIS = new String[]{
            "👍", "❤️", "🥰", "😄", "😮", "😢", "😡"
    };

    private static void showReactionPopup(Context context, Comment comment, OnCommentScreenListener listener) {
        View dialogView = LayoutInflater.from(context).inflate(R.layout.dialog_reaction_picker, null);
        androidx.appcompat.app.AlertDialog dialog = new androidx.appcompat.app.AlertDialog.Builder(context)
                .setView(dialogView)
                .create();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
        }

        LinearLayout container = dialogView.findViewById(R.id.layoutReactionsContainer);
        if (container != null) {
            for (String emoji : ALL_REACTION_EMOJIS) {
                TextView tv = new TextView(context);
                int size = (int) (44 * context.getResources().getDisplayMetrics().density);
                tv.setLayoutParams(new LinearLayout.LayoutParams(size, size));
                tv.setGravity(Gravity.CENTER);
                tv.setText(emoji);
                tv.setTextSize(24f);
                android.util.TypedValue outValue = new android.util.TypedValue();
                context.getTheme().resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, outValue, true);
                tv.setBackgroundResource(outValue.resourceId);
                tv.setOnClickListener(v -> {
                    String type = emoji;
                    if ("👍".equals(emoji)) type = "LIKE";
                    else if ("❤️".equals(emoji)) type = "LOVE";
                    else if ("🥰".equals(emoji)) type = "CARE";
                    else if ("😄".equals(emoji)) type = "HAHA";
                    else if ("😮".equals(emoji)) type = "WOW";
                    else if ("😢".equals(emoji)) type = "SAD";
                    else if ("😡".equals(emoji)) type = "ANGRY";

                    if (listener != null) listener.onReactionClick(comment, type);
                    td.teladoum.baobab.helpers.DialogUtils.safeDismiss(dialog);
                });
                container.addView(tv);
            }
        }

        dialog.show();
    }
    public static class LoadMoreRepliesViewHolder extends RecyclerView.ViewHolder {
        private final TextView tvLoadMoreReplies;

        public LoadMoreRepliesViewHolder(@NonNull View itemView) {
            super(itemView);
            tvLoadMoreReplies = itemView.findViewById(R.id.tvLoadMoreReplies);
        }

        public void bind(LoadMoreRepliesItem item, OnCommentScreenListener listener) {
            if (item == null) return;
            if (item.isExpanded()) {
                tvLoadMoreReplies.setText(itemView.getContext().getString(R.string.action_hide_replies));
            } else {
                tvLoadMoreReplies.setText(itemView.getContext().getString(R.string.format_show_replies, item.getHiddenRepliesCount()));
            }
            tvLoadMoreReplies.setOnClickListener(v -> {
                if (listener != null) listener.onLoadMoreReplies(item);
            });
        }
    }

    // --- ViewHolder Load More Comments ---
    public static class LoadMoreCommentsViewHolder extends RecyclerView.ViewHolder {
        private final TextView textView;

        public LoadMoreCommentsViewHolder(@NonNull TextView itemView) {
            super(itemView);
            this.textView = itemView;
        }

        public void bind(LoadMoreCommentsItem item, OnCommentScreenListener listener) {
            if (item == null) return;
            textView.setText(textView.getContext().getString(R.string.format_more_comments, item.getRemainingComments()));
            textView.setOnClickListener(v -> {
                if (listener != null) listener.onLoadMoreComments(item);
            });
        }
    }

    // --- ViewHolder Loading ---
    public static class LoadingViewHolder extends RecyclerView.ViewHolder {
        public LoadingViewHolder(@NonNull ProgressBar itemView) {
            super(itemView);
        }
    }
}
