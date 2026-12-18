package td.teladoum.baobab.adapters;

import android.content.Context;
import android.graphics.Color;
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
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.imageview.ShapeableImageView;

import java.util.ArrayList;
import java.util.List;

import td.teladoum.baobab.R;
import td.teladoum.baobab.models.Comment;
import td.teladoum.baobab.models.CommentScreenItem;
import td.teladoum.baobab.models.LoadMoreCommentsItem;
import td.teladoum.baobab.models.LoadMoreRepliesItem;
import td.teladoum.baobab.models.Post;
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

    public interface OnCommentScreenListener {
        void onLikePost(Post post);
        void onSharePost(Post post);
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
        this.currentPost = post;
        notifyDataSetChanged();
    }

    public void updateItems(List<CommentScreenItem> newItems) {
        this.screenItems.clear();
        if (newItems != null) {
            this.screenItems.addAll(newItems);
        }
        notifyDataSetChanged();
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
        CommentScreenItem item = screenItems.get(position);
        if (item.isPostHeader() && item.getData() instanceof Post) {
            return ((Post) item.getData()).getId();
        } else if ((item.isComment() || item.isReply() || item.isDeletedComment()) && item.getData() instanceof Comment) {
            return ((Comment) item.getData()).getId();
        }
        return position;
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
        private final TextView btnLikePost, btnCommentCount, btnSharePost;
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

            tvCommentsCount.setText(post.getCommentsCount() + " commentaires");
            tvSharesCount.setText(post.getSharesCount() + " partages");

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

            if (btnSharePost != null) {
                btnSharePost.setOnClickListener(v -> {
                    if (listener != null) listener.onSharePost(post);
                });
            }
        }

        private void updateLikeState(Post post, PostHeaderViewHolder holder) {
            String reaction = post.getUserReactionType();
            Context ctx = holder.itemView.getContext();

            if ("LOVE".equalsIgnoreCase(reaction)) {
                holder.btnLikePost.setText("❤️ J'adore");
                holder.btnLikePost.setTextColor(Color.RED);
            } else if ("HAHA".equalsIgnoreCase(reaction)) {
                holder.btnLikePost.setText("😆 Haha");
                holder.btnLikePost.setTextColor(ContextCompat.getColor(ctx, R.color.color_orange_reaction));
            } else if (post.isLikedByCurrentUser()) {
                holder.btnLikePost.setText("👍 J'aime");
                holder.btnLikePost.setTextColor(ContextCompat.getColor(ctx, R.color.color_green_action));
            } else {
                holder.btnLikePost.setText("🤍 J'aime");
                holder.btnLikePost.setTextColor(Color.GRAY);
            }

            holder.tvLikesCount.setText(post.getLikesCount() + " J'aime");
        }

        private void bindImages(Post post, PostHeaderViewHolder holder, OnCommentScreenListener listener) {
            List<String> images = post.getImageList();
            Context ctx = holder.itemView.getContext();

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
                holder.layoutMultiImagesContainer.removeAllViews();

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
        private final TextView tvLikeComment, tvCommentLikesCount, reply_sous_comment, tvReportComment;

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

            int displayLevel = Math.min(level, 5);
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

            java.util.List<String> emojis = td.teladoum.baobab.repositories.CommentRepository.getReactionEmojisForComment(comment.getId());
            StringBuilder emojiBuilder = new StringBuilder();
            for (String e : emojis) {
                emojiBuilder.append(e);
            }
            tvCommentLikesCount.setText(emojiBuilder.toString() + " " + comment.getLikesCount());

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

                String reaction = comment.getUserReactionType();
                StringBuilder btnText = new StringBuilder();
                for (String e : emojis) {
                    btnText.append(e).append(" ");
                }

                if ("LOVE".equalsIgnoreCase(reaction) || "❤️".equals(reaction)) {
                    if (!emojis.contains("❤️")) btnText.append("❤️ ");
                    btnText.append("J'adore");
                    tvLikeComment.setText(btnText.toString().trim());
                    tvLikeComment.setTextColor(Color.RED);
                } else if ("HAHA".equalsIgnoreCase(reaction) || "😄".equals(reaction) || "😆".equals(reaction)) {
                    if (!emojis.contains("😄")) btnText.append("😄 ");
                    btnText.append("Haha");
                    tvLikeComment.setText(btnText.toString().trim());
                    tvLikeComment.setTextColor(ContextCompat.getColor(ctx, R.color.color_orange_reaction));
                } else if ("WOW".equalsIgnoreCase(reaction) || "😮".equals(reaction)) {
                    if (!emojis.contains("😮")) btnText.append("😮 ");
                    tvLikeComment.setText(btnText.toString().trim());
                    tvLikeComment.setTextColor(ContextCompat.getColor(ctx, R.color.text_color_bleu));
                } else if ("SAD".equalsIgnoreCase(reaction) || "😢".equals(reaction)) {
                    if (!emojis.contains("😢")) btnText.append("😢 ");
                    tvLikeComment.setText(btnText.toString().trim());
                    tvLikeComment.setTextColor(ContextCompat.getColor(ctx, R.color.color_purple_reaction));
                } else if ("ANGRY".equalsIgnoreCase(reaction) || "😡".equals(reaction)) {
                    if (!emojis.contains("😡")) btnText.append("😡 ");
                    tvLikeComment.setText(btnText.toString().trim());
                    tvLikeComment.setTextColor(Color.RED);
                } else if ("CARE".equalsIgnoreCase(reaction) || "🥰".equals(reaction)) {
                    if (!emojis.contains("🥰")) btnText.append("🥰 ");
                    tvLikeComment.setText(btnText.toString().trim());
                    tvLikeComment.setTextColor(Color.RED);
                } else if ("LIKE".equalsIgnoreCase(reaction) || "👍".equals(reaction) || comment.isLikedByCurrentUser()) {
                    if (!emojis.contains("👍")) emojis.add(0, "👍");
                    StringBuilder sb = new StringBuilder();
                    for (String e : emojis) sb.append(e).append(" ");
                    sb.append("J'aime");
                    tvLikeComment.setText(sb.toString().trim());
                    tvLikeComment.setTextColor(ContextCompat.getColor(ctx, R.color.text_color_bleu));
                } else {
                    if (!emojis.contains("👍")) emojis.add(0, "👍");
                    StringBuilder sb = new StringBuilder();
                    for (String e : emojis) sb.append(e).append(" ");
                    sb.append("J'aime");
                    tvLikeComment.setText(sb.toString().trim());
                    tvLikeComment.setTextColor(Color.GRAY);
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
