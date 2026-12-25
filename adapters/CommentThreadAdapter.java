package td.teladoum.baobab.adapters;

import android.content.Context;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.imageview.ShapeableImageView;

import java.util.ArrayList;
import java.util.List;

import td.teladoum.baobab.R;
import td.teladoum.baobab.models.Comment;
import td.teladoum.baobab.models.CommentThread;
import td.teladoum.baobab.models.Post;
import td.teladoum.baobab.utils.ImageUtils;

/**
 * Adaptateur unifié style Facebook pour CommenterActivity :
 * - Position 0 : Post original (Header)
 * - Positions 1..N : Fils de discussion (CommentThread) avec gestion des réponses groupées,
 *   boutons "Afficher X réponses" / "Masquer", et support des commentaires supprimés.
 */
public class CommentThreadAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private static final int VIEW_TYPE_POST_HEADER = 0;
    private static final int VIEW_TYPE_COMMENT_THREAD = 1;

    private Post currentPost;
    private final List<CommentThread> commentThreads = new ArrayList<>();
    private final int currentUserId;
    private final OnCommentThreadListener listener;

    public interface OnCommentThreadListener {
        void onLikePost();
        void onSharePost();
        void onReportPost();
        void onLikeComment(Comment comment);
        void onReplyComment(Comment comment);
        void onEditComment(Comment comment);
        void onReportComment(Comment comment);
        void onUserClick(int userId);
        void onImageClick(String imagePath);
    }

    public CommentThreadAdapter(int currentUserId, OnCommentThreadListener listener) {
        this.currentUserId = currentUserId;
        this.listener = listener;
        setHasStableIds(true);
    }

    public void setPost(Post post) {
        this.currentPost = post;
        notifyItemChanged(0);
    }

    public void updateThreads(List<CommentThread> newThreads) {
        this.commentThreads.clear();
        if (newThreads != null) {
            this.commentThreads.addAll(newThreads);
        }
        notifyDataSetChanged();
    }

    @Override
    public int getItemViewType(int position) {
        if (position == 0 && currentPost != null) {
            return VIEW_TYPE_POST_HEADER;
        }
        return VIEW_TYPE_COMMENT_THREAD;
    }

    @Override
    public int getItemCount() {
        return (currentPost != null ? 1 : 0) + commentThreads.size();
    }

    @Override
    public long getItemId(int position) {
        if (getItemViewType(position) == VIEW_TYPE_POST_HEADER) {
            return -1L;
        }
        int threadIndex = currentPost != null ? position - 1 : position;
        if (threadIndex >= 0 && threadIndex < commentThreads.size()) {
            CommentThread thread = commentThreads.get(threadIndex);
            if (thread != null && thread.getParent() != null) {
                return thread.getParent().getId();
            }
        }
        return position;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == VIEW_TYPE_POST_HEADER) {
            View view = inflater.inflate(R.layout.item_post_header, parent, false);
            return new PostHeaderViewHolder(view);
        } else {
            View view = inflater.inflate(R.layout.item_comment, parent, false);
            return new CommentThreadViewHolder(view);
        }
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        if (getItemViewType(position) == VIEW_TYPE_POST_HEADER) {
            ((PostHeaderViewHolder) holder).bind(currentPost, listener);
        } else {
            int threadIndex = currentPost != null ? position - 1 : position;
            CommentThread thread = commentThreads.get(threadIndex);
            ((CommentThreadViewHolder) holder).bind(thread, currentUserId, listener);
        }
    }

    // --- ViewHolder du Post Header ---
    static class PostHeaderViewHolder extends RecyclerView.ViewHolder {
        private final ImageView imgPostAuthorAvatar, imgPostImage;
        private final TextView tvPostAuthorName, tvPostTime, tvPostContent;
        private final TextView tvLikesCount, tvCommentsCount, tvSharesCount;
        private final com.google.android.material.button.MaterialButton btnLikePost, btnSharePost;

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
            btnSharePost = itemView.findViewById(R.id.btnSharePost);
        }

        public void bind(Post post, OnCommentThreadListener listener) {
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

            if (post.getImagePath() != null && !post.getImagePath().trim().isEmpty() && !post.getImagePath().equalsIgnoreCase("null")) {
                imgPostImage.setVisibility(View.VISIBLE);
                ImageUtils.loadFullImage(ctx, post.getImagePath(), imgPostImage);
                imgPostImage.setOnClickListener(v -> {
                    if (listener != null) listener.onImageClick(post.getImagePath());
                });
            } else {
                imgPostImage.setVisibility(View.GONE);
            }

            tvLikesCount.setText(ctx.getString(R.string.likes_count_format, post.getLikesCount()));
            if (tvCommentsCount != null) {
                tvCommentsCount.setText(ctx.getString(R.string.comments_count_format, post.getCommentsCount()));
            }
            if (tvSharesCount != null) {
                int shares = post.getSharesCount();
                tvSharesCount.setText(String.valueOf(shares));
                tvSharesCount.setVisibility(shares > 0 ? View.VISIBLE : View.GONE);
            }

            if (btnLikePost != null) {
                btnLikePost.setOnClickListener(v -> {
                    if (listener != null) listener.onLikePost();
                });
            }
            if (btnSharePost != null) {
                btnSharePost.setOnClickListener(v -> {
                    if (listener != null) listener.onSharePost();
                });
            }
            if (imgPostAuthorAvatar != null) {
                imgPostAuthorAvatar.setOnClickListener(v -> {
                    if (listener != null) listener.onUserClick(post.getUserId());
                });
            }
            tvPostAuthorName.setOnClickListener(v -> {
                if (listener != null) listener.onUserClick(post.getUserId());
            });
        }
    }

    // --- ViewHolder du Thread de Commentaires ---
    static class CommentThreadViewHolder extends RecyclerView.ViewHolder {
        private final ShapeableImageView imgCommentAuthorAvatar;
        private final TextView tvCommentAuthorName, tvCommentContent, tvCommentTime;
        private final ImageView imgCommentImage;
        private final com.google.android.material.button.MaterialButton tvLikeComment;
        private final TextView tvCommentLikesCount;
        private final com.google.android.material.button.MaterialButton reply_sous_comment;
        private final com.google.android.material.button.MaterialButton tvReportComment;
        private final LinearLayout repliesContainer;

        public CommentThreadViewHolder(@NonNull View itemView) {
            super(itemView);
            imgCommentAuthorAvatar = itemView.findViewById(R.id.imgCommentAuthorAvatar);
            tvCommentAuthorName = itemView.findViewById(R.id.tvCommentAuthorName);
            tvCommentContent = itemView.findViewById(R.id.tvCommentContent);
            tvCommentTime = itemView.findViewById(R.id.tvCommentTime);
            imgCommentImage = itemView.findViewById(R.id.imgCommentImage);
            tvLikeComment = itemView.findViewById(R.id.tvLikeComment);
            tvCommentLikesCount = itemView.findViewById(R.id.tvCommentLikesCount);
            reply_sous_comment = itemView.findViewById(R.id.reply_sous_comment);
            tvReportComment = itemView.findViewById(R.id.tvReportComment);

            ViewGroup parentLayout = (ViewGroup) itemView;
            LinearLayout existingReplies = parentLayout.findViewWithTag("thread_replies_container");
            if (existingReplies == null) {
                repliesContainer = new LinearLayout(itemView.getContext());
                repliesContainer.setTag("thread_replies_container");
                repliesContainer.setOrientation(LinearLayout.VERTICAL);
                repliesContainer.setPadding(48, 8, 0, 0);
                parentLayout.addView(repliesContainer);
            } else {
                repliesContainer = existingReplies;
            }
        }

        public void bind(CommentThread thread, int currentUserId, OnCommentThreadListener listener) {
            if (thread == null || thread.getParent() == null) return;
            Comment parent = thread.getParent();
            Context ctx = itemView.getContext();

            if (parent.isDeleted()) {
                tvCommentAuthorName.setText(ctx.getString(R.string.label_deleted_user));
                tvCommentContent.setText(ctx.getString(R.string.label_deleted_comment));
                tvCommentContent.setTextColor(Color.GRAY);
                imgCommentAuthorAvatar.setImageResource(R.drawable.ic_profile);
            } else {
                tvCommentAuthorName.setText(parent.getAuthorName() != null ? parent.getAuthorName() : ctx.getString(R.string.default_user));
                tvCommentContent.setText(parent.getContent());
                tvCommentContent.setTextColor(ContextCompat.getColor(ctx, R.color.chat_quote_text_dark));
                ImageUtils.loadProfileImage(ctx, parent.getAuthorProfileImage(), imgCommentAuthorAvatar);
            }

            tvCommentTime.setText(parent.getCreatedAt());
            tvCommentLikesCount.setText(String.valueOf(parent.getLikesCount()));

            if (parent.getImagePath() != null && !parent.getImagePath().trim().isEmpty() && !parent.getImagePath().equalsIgnoreCase("null")) {
                imgCommentImage.setVisibility(View.VISIBLE);
                ImageUtils.loadFullImage(ctx, parent.getImagePath(), imgCommentImage);
                imgCommentImage.setOnClickListener(v -> {
                    if (listener != null) listener.onImageClick(parent.getImagePath());
                });
            } else {
                imgCommentImage.setVisibility(View.GONE);
            }

            tvLikeComment.setOnClickListener(v -> {
                if (listener != null && !parent.isDeleted()) listener.onLikeComment(parent);
            });

            if (reply_sous_comment != null) {
                reply_sous_comment.setVisibility(parent.isDeleted() ? View.GONE : View.VISIBLE);
                reply_sous_comment.setOnClickListener(v -> {
                    if (listener != null) listener.onReplyComment(parent);
                });
            }

            if (tvReportComment != null) {
                tvReportComment.setVisibility(parent.isDeleted() ? View.GONE : View.VISIBLE);
                tvReportComment.setOnClickListener(v -> {
                    if (listener != null) listener.onReportComment(parent);
                });
            }

            repliesContainer.removeAllViews();
            List<Comment> replies = thread.getReplies();
            if (replies != null && !replies.isEmpty()) {
                TextView btnToggleReplies = new TextView(ctx);
                btnToggleReplies.setText(thread.isExpanded() ?
                        "Masquer les réponses" :
                        "Afficher " + replies.size() + " réponse(s)");
                btnToggleReplies.setTextColor(ContextCompat.getColor(ctx, R.color.text_color_bleu));
                btnToggleReplies.setTextSize(12f);
                btnToggleReplies.setPadding(8, 8, 8, 8);
                btnToggleReplies.setOnClickListener(v -> {
                    thread.setExpanded(!thread.isExpanded());
                    bind(thread, currentUserId, listener);
                });
                repliesContainer.addView(btnToggleReplies);

                if (thread.isExpanded()) {
                    for (Comment reply : replies) {
                        View replyView = LayoutInflater.from(ctx).inflate(R.layout.item_comment, repliesContainer, false);
                        ShapeableImageView replyAvatar = replyView.findViewById(R.id.imgCommentAuthorAvatar);
                        TextView replyAuthor = replyView.findViewById(R.id.tvCommentAuthorName);
                        TextView replyContent = replyView.findViewById(R.id.tvCommentContent);
                        TextView replyTime = replyView.findViewById(R.id.tvCommentTime);

                        if (reply.isDeleted()) {
                            replyAuthor.setText(ctx.getString(R.string.label_deleted_user));
                            replyContent.setText(ctx.getString(R.string.label_deleted_comment));
                            replyContent.setTextColor(Color.GRAY);
                        } else {
                            replyAuthor.setText(reply.getAuthorName() != null ? reply.getAuthorName() : ctx.getString(R.string.default_user));
                            replyContent.setText(reply.getContent());
                            ImageUtils.loadProfileImage(ctx, reply.getAuthorProfileImage(), replyAvatar);
                        }
                        replyTime.setText(reply.getCreatedAt());

                        TextView replyAction = replyView.findViewById(R.id.reply_sous_comment);
                        if (replyAction != null) {
                            replyAction.setVisibility(reply.isDeleted() ? View.GONE : View.VISIBLE);
                            replyAction.setOnClickListener(v -> {
                                if (listener != null && !reply.isDeleted()) listener.onReplyComment(reply);
                            });
                        }

                        repliesContainer.addView(replyView);
                    }
                }
            }
        }
    }
}
