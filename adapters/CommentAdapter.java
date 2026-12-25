package td.teladoum.baobab.adapters;

import android.content.Intent;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.recyclerview.widget.RecyclerView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import td.teladoum.baobab.R;
import td.teladoum.baobab.activities.UserPageActivity;
import td.teladoum.baobab.helpers.DialogUtils;
import td.teladoum.baobab.models.Comment;
import td.teladoum.baobab.models.User;
import td.teladoum.baobab.repositories.UserRepository;
import td.teladoum.baobab.utils.ImageUtils;

public class CommentAdapter extends RecyclerView.Adapter<CommentAdapter.CommentViewHolder> {

    private final List<Comment> commentList;
    private final int currentUserId;
    private final OnCommentClickListener listener;

    public interface OnCommentClickListener {
        void onReplyClick(Comment comment);
        void onEditClick(Comment comment);
        void onLikeClick(Comment comment);
        void onReactionClick(Comment comment, String reactionType);
        void onUserClick(Comment comment);
        void onReportClick(Comment comment);
    }

    public CommentAdapter(List<Comment> commentList, int currentUserId, OnCommentClickListener listener) {
        this.commentList = commentList;
        this.currentUserId = currentUserId;
        this.listener = listener;
        setHasStableIds(true);
    }

    @Override
    public long getItemId(int position) {
        Comment c = commentList.get(position);
        return c != null ? c.getId() : position;
    }

    public void updateComments(List<Comment> newComments) {
        if (newComments == null) return;
        if (newComments != commentList) {
            commentList.clear();
            commentList.addAll(newComments);
        }
        notifyDataSetChanged();
    }

    private static class CommentDiffCallback extends androidx.recyclerview.widget.DiffUtil.Callback {
        private final List<Comment> oldList;
        private final List<Comment> newList;

        public CommentDiffCallback(List<Comment> oldList, List<Comment> newList) {
            this.oldList = oldList;
            this.newList = newList;
        }

        @Override
        public int getOldListSize() {
            return oldList != null ? oldList.size() : 0;
        }

        @Override
        public int getNewListSize() {
            return newList != null ? newList.size() : 0;
        }

        @Override
        public boolean areItemsTheSame(int oldItemPosition, int newItemPosition) {
            Comment oldItem = oldList.get(oldItemPosition);
            Comment newItem = newList.get(newItemPosition);
            return oldItem != null && newItem != null && oldItem.getId() == newItem.getId();
        }

        @Override
        public boolean areContentsTheSame(int oldItemPosition, int newItemPosition) {
            Comment oldItem = oldList.get(oldItemPosition);
            Comment newItem = newList.get(newItemPosition);
            if (oldItem == null || newItem == null) {
                return false;
            }

            return oldItem.getLikesCount() == newItem.getLikesCount()
                    && oldItem.isLikedByCurrentUser() == newItem.isLikedByCurrentUser()
                    && java.util.Objects.equals(oldItem.getContent(), newItem.getContent())
                    && java.util.Objects.equals(oldItem.getUserReactionType(), newItem.getUserReactionType())
                    && oldItem.getReportCount() == newItem.getReportCount();
        }
    }

    @NonNull
    @Override
    public CommentViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_comment, parent, false);
        return new CommentViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull CommentViewHolder holder, int position) {
        Comment comment = commentList.get(position);

        // Reset click listeners to avoid recycled view state leaks
        holder.tvReplyComment.setOnClickListener(null);
        holder.replySousComment.setOnClickListener(null);
        holder.tvReportComment.setOnClickListener(null);

        UserRepository uRepo = new UserRepository(holder.itemView.getContext());
        User currentUser = uRepo.getUserById(currentUserId);
        boolean isAdmin = currentUser != null && (currentUser.isAdmin() || uRepo.isSuperAdmin(currentUserId));
        if (holder.tvCommentReportCount != null) {
            if (isAdmin && comment.getReportCount() > 0) {
                holder.tvCommentReportCount.setText(holder.itemView.getContext().getString(R.string.adapter_comment_reports, comment.getReportCount()));
                holder.tvCommentReportCount.setVisibility(View.VISIBLE);
            } else {
                holder.tvCommentReportCount.setVisibility(View.GONE);
            }
        }

        User commentAuthor = uRepo.getUserById(comment.getUserId());
        String authorName = (commentAuthor != null && commentAuthor.getName() != null && !commentAuthor.getName().trim().isEmpty()) ? commentAuthor.getName() : (comment.getAuthorName() != null ? comment.getAuthorName() : holder.itemView.getContext().getString(R.string.adapter_comment_default_user));
        boolean isVerified = commentAuthor != null && commentAuthor.isVerified();
        CharSequence formattedAuthorName = ImageUtils.formatNameWithVerifiedBadge(holder.itemView.getContext(), authorName, isVerified);
        holder.tvCommentAuthorName.setText(formattedAuthorName);

        String contentText = comment.getContent() != null ? comment.getContent() : "";
        if (comment.getImageIndex() >= 0) {
            contentText = contentText + "\n📷 Photo " + (comment.getImageIndex() + 1);
        }

        if (!contentText.trim().isEmpty()) {
            holder.tvCommentContent.setVisibility(View.VISIBLE);
            holder.tvCommentContent.setText(formatCommentContent(contentText, holder.itemView.getContext()));
            holder.tvCommentContent.setMovementMethod(android.text.method.LinkMovementMethod.getInstance());
        } else {
            holder.tvCommentContent.setVisibility(View.GONE);
        }

        if (comment.getImagePath() != null && !comment.getImagePath().trim().isEmpty()) {
            holder.imgCommentImage.setVisibility(View.VISIBLE);
            ImageUtils.loadFullImage(holder.itemView.getContext(), comment.getImagePath(), holder.imgCommentImage);
            holder.imgCommentImage.setOnClickListener(v -> showImagePreviewDialog(holder.itemView.getContext(), comment.getImagePath()));
        } else {
            holder.imgCommentImage.setVisibility(View.GONE);
            holder.imgCommentImage.setOnClickListener(null);
        }

        holder.tvCommentTime.setText(formatTime(comment.getCreatedAt(), holder.itemView.getContext()));

        String authorProfileImage = (commentAuthor != null && commentAuthor.getProfileImage() != null && !commentAuthor.getProfileImage().trim().isEmpty()) ? commentAuthor.getProfileImage() : comment.getAuthorProfileImage();
        ImageUtils.loadProfileImage(holder.itemView.getContext(), authorProfileImage, holder.imgCommentAuthorAvatar);

        td.teladoum.baobab.repositories.StoryRepository storyRepo = new td.teladoum.baobab.repositories.StoryRepository(holder.itemView.getContext());
        if (storyRepo.userHasActiveStory(comment.getUserId())) {
            holder.imgCommentAuthorAvatar.setBackgroundResource(R.drawable.story_border);
            int pad = (int) (2 * holder.itemView.getResources().getDisplayMetrics().density);
            holder.imgCommentAuthorAvatar.setPadding(pad, pad, pad, pad);
        } else {
            holder.imgCommentAuthorAvatar.setBackground(null);
            holder.imgCommentAuthorAvatar.setPadding(0, 0, 0, 0);
        }

        // Responsive sub-comment indentation
        if (comment.getParentId() != null && comment.getParentId() > 0) {
            int indent = (int) (32 * holder.itemView.getResources().getDisplayMetrics().density);
            holder.layoutCommentContainer.setPadding(indent, 8, 16, 8);
        } else {
            holder.layoutCommentContainer.setPadding(16, 8, 16, 8);
        }

        holder.tvCommentLikesCount.setText(String.valueOf(comment.getLikesCount()));

        java.util.List<String> emojis = td.teladoum.baobab.repositories.CommentRepository.getReactionEmojisForComment(comment.getId());
        StringBuilder emojiBuilder = new StringBuilder();
        for (String e : emojis) {
            emojiBuilder.append(e);
        }
        holder.tvCommentLikesCount.setText(emojiBuilder.toString() + " " + comment.getLikesCount());

        String reaction = comment.getUserReactionType();
        StringBuilder btnText = new StringBuilder();
        for (String e : emojis) {
            btnText.append(e).append(" ");
        }

        if ("LOVE".equalsIgnoreCase(reaction) || "❤️".equals(reaction)) {
            if (!emojis.contains("❤️")) btnText.append("❤️ ");
            btnText.append("J'adore");
            holder.tvLikeComment.setText(btnText.toString().trim());
            holder.tvLikeComment.setTextColor(Color.RED);
        } else if ("HAHA".equalsIgnoreCase(reaction) || "😄".equals(reaction) || "😆".equals(reaction)) {
            if (!emojis.contains("😄")) btnText.append("😄 ");
            btnText.append("Haha");
            holder.tvLikeComment.setText(btnText.toString().trim());
            holder.tvLikeComment.setTextColor(androidx.core.content.ContextCompat.getColor(holder.itemView.getContext(), R.color.color_orange_reaction));
        } else if ("WOW".equalsIgnoreCase(reaction) || "😮".equals(reaction)) {
            if (!emojis.contains("😮")) btnText.append("😮 ");
            btnText.append("Waouh");
            holder.tvLikeComment.setText(btnText.toString().trim());
            holder.tvLikeComment.setTextColor(androidx.core.content.ContextCompat.getColor(holder.itemView.getContext(), R.color.text_color_bleu));
        } else if ("SAD".equalsIgnoreCase(reaction) || "😢".equals(reaction)) {
            if (!emojis.contains("😢")) btnText.append("😢 ");
            btnText.append("Triste");
            holder.tvLikeComment.setText(btnText.toString().trim());
            holder.tvLikeComment.setTextColor(androidx.core.content.ContextCompat.getColor(holder.itemView.getContext(), R.color.color_purple_reaction));
        } else if ("ANGRY".equalsIgnoreCase(reaction) || "😡".equals(reaction)) {
            if (!emojis.contains("😡")) btnText.append("😡 ");
            btnText.append("Colère");
            holder.tvLikeComment.setText(btnText.toString().trim());
            holder.tvLikeComment.setTextColor(Color.RED);
        } else if ("CARE".equalsIgnoreCase(reaction) || "🥰".equals(reaction)) {
            if (!emojis.contains("🥰")) btnText.append("🥰 ");
            btnText.append("Solidaire");
            holder.tvLikeComment.setText(btnText.toString().trim());
            holder.tvLikeComment.setTextColor(Color.RED);
        } else if ("LIKE".equalsIgnoreCase(reaction) || "👍".equals(reaction) || comment.isLikedByCurrentUser()) {
            if (!emojis.contains("👍")) emojis.add(0, "👍");
            StringBuilder sb = new StringBuilder();
            for (String e : emojis) sb.append(e).append(" ");
            sb.append("J'aime");
            holder.tvLikeComment.setText(sb.toString().trim());
            holder.tvLikeComment.setTextColor(androidx.core.content.ContextCompat.getColor(holder.itemView.getContext(), R.color.text_color_bleu));
        } else {
            if (!emojis.contains("👍")) emojis.add(0, "👍");
            StringBuilder sb = new StringBuilder();
            for (String e : emojis) sb.append(e).append(" ");
            sb.append("J'aime");
            holder.tvLikeComment.setText(sb.toString().trim());
            holder.tvLikeComment.setTextColor(Color.GRAY);
        }

        holder.tvLikeComment.setOnClickListener(v -> {
            if (listener != null) {
                listener.onLikeClick(comment);
            }
        });

        holder.tvLikeComment.setOnLongClickListener(v -> {
            showReactionPopup(holder.itemView.getContext(), comment);
            return true;
        });

        if (comment.getUserId() == currentUserId) {
            holder.tvReplyComment.setVisibility(View.VISIBLE);
            holder.replySousComment.setVisibility(View.GONE);
            holder.tvReplyComment.setText(holder.itemView.getContext().getString(R.string.btn_edit));
            holder.tvReplyComment.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onEditClick(comment);
                }
            });
            holder.tvReportComment.setVisibility(View.GONE);
        } else {
            holder.tvReplyComment.setVisibility(View.GONE);
            if (holder.replySousComment != null) {
                holder.replySousComment.setVisibility(View.VISIBLE);
                holder.replySousComment.setText(holder.itemView.getContext().getString(R.string.comment));
                holder.replySousComment.setOnClickListener(v -> {
                    if (listener != null) {
                        listener.onReplyClick(comment);
                    }
                });
            }
            if (holder.tvReportComment != null) {
                holder.tvReportComment.setVisibility(View.VISIBLE);
                holder.tvReportComment.setOnClickListener(v -> {
                    if (listener != null) {
                        listener.onReportClick(comment);
                    }
                });
            }
        }

        View.OnClickListener userClickListener = v -> {
            if (listener != null) {
                listener.onUserClick(comment);
            } else {
                Intent intent = new Intent(v.getContext(), UserPageActivity.class);
                intent.putExtra("user_id", comment.getUserId());
                v.getContext().startActivity(intent);
            }
        };

        holder.imgCommentAuthorAvatar.setOnClickListener(userClickListener);
        holder.tvCommentAuthorName.setOnClickListener(userClickListener);
        holder.tvCommentLikesCount.setOnClickListener(userClickListener);
    }

    private static final String[] ALL_REACTION_EMOJIS = new String[]{
            "👍", "❤️", "🥰", "😄", "😮", "😢", "😡"
    };

    private void showReactionPopup(android.content.Context context, Comment comment) {
        View dialogView = LayoutInflater.from(context).inflate(R.layout.dialog_reaction_picker, null);
        AlertDialog dialog = new AlertDialog.Builder(context)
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
                tv.setGravity(android.view.Gravity.CENTER);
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
                    DialogUtils.safeDismiss(dialog);
                });
                container.addView(tv);
            }
        }

        dialog.show();
    }

    @Override
    public int getItemCount() {
        return commentList.size();
    }

    private String formatTime(String dateTime, android.content.Context context) {
        try {
            if (dateTime == null || dateTime.trim().isEmpty()) {
                return context != null ? context.getString(R.string.adapter_time_just_now) : "À l'instant";
            }
            SimpleDateFormat inputFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault());
            Date date = inputFormat.parse(dateTime);
            if (date == null) return context != null ? context.getString(R.string.adapter_time_just_now) : "À l'instant";

            SimpleDateFormat outputFormat = new SimpleDateFormat("dd/MM à HH:mm", Locale.getDefault());
            return outputFormat.format(date);
        } catch (Exception e) {
            return context != null ? context.getString(R.string.adapter_time_just_now) : "À l'instant";
        }
    }

    public static class CommentViewHolder extends RecyclerView.ViewHolder {

        View layoutCommentContainer;
        ImageView imgCommentAuthorAvatar;
        ImageView imgCommentImage;
        TextView tvCommentAuthorName;
        TextView tvCommentContent;
        TextView tvCommentTime;
        com.google.android.material.button.MaterialButton tvLikeComment;
        TextView tvCommentLikesCount;
        com.google.android.material.button.MaterialButton tvReplyComment;
        com.google.android.material.button.MaterialButton replySousComment;
        com.google.android.material.button.MaterialButton tvReportComment;
        TextView tvCommentReportCount;

        public CommentViewHolder(@NonNull View itemView) {
            super(itemView);

            layoutCommentContainer = itemView.findViewById(R.id.layoutCommentContainer);
            imgCommentAuthorAvatar = itemView.findViewById(R.id.imgCommentAuthorAvatar);
            imgCommentImage = itemView.findViewById(R.id.imgCommentImage);
            tvCommentAuthorName = itemView.findViewById(R.id.tvCommentAuthorName);
            tvCommentContent = itemView.findViewById(R.id.tvCommentContent);
            tvCommentTime = itemView.findViewById(R.id.tvCommentTime);
            tvLikeComment = itemView.findViewById(R.id.tvLikeComment);
            tvCommentLikesCount = itemView.findViewById(R.id.tvCommentLikesCount);
            tvReplyComment = itemView.findViewById(R.id.tvReplyComment);
            replySousComment = itemView.findViewById(R.id.reply_sous_comment);
            tvReportComment = itemView.findViewById(R.id.tvReportComment);
            tvCommentReportCount = itemView.findViewById(R.id.tvCommentReportCount);
        }
    }

    private void showImagePreviewDialog(android.content.Context context, String imagePath) {
        if (imagePath == null || imagePath.trim().isEmpty()) return;

        View dialogView = LayoutInflater.from(context)
                .inflate(R.layout.dialog_image_preview, null);
        ImageView imgEnlarged = dialogView.findViewById(R.id.imgEnlarged);
        android.widget.ImageButton ibClose = dialogView.findViewById(R.id.ibClosePreview);
        android.widget.ImageButton ibDownload = dialogView.findViewById(R.id.ibDownloadPreview);
        if (ibDownload != null) {
            ibDownload.bringToFront();
            ibDownload.setOnClickListener(v -> ImageUtils.downloadImageToGallery(context, imagePath));
        }
        View layoutPreviewBottom = dialogView.findViewById(R.id.layoutPreviewBottom);
        if (layoutPreviewBottom != null) {
            layoutPreviewBottom.setVisibility(View.GONE);
        }

        ImageUtils.loadFullImage(context, imagePath, imgEnlarged);
        if (imgEnlarged != null) {
            ImageUtils.enablePinchToZoom(imgEnlarged);
        }

        AlertDialog dialog = new AlertDialog.Builder(context, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
                .setView(dialogView)
                .create();

        if (ibClose != null) {
            ibClose.bringToFront();
            ibClose.setOnClickListener(v -> DialogUtils.safeDismiss(dialog));
        }

        dialog.show();
    }

    private android.text.SpannableString formatCommentContent(String content, android.content.Context context) {
        if (content == null) return new android.text.SpannableString("");
        android.text.SpannableString spannable = new android.text.SpannableString(content);

        UserRepository uRepo = new UserRepository(context);
        List<User> allUsers = uRepo.getAllUsers();

        for (User u : allUsers) {
            String name = u.getName();
            if (name != null && !name.trim().isEmpty()) {
                int index = content.indexOf(name);
                while (index != -1) {
                    int end = index + name.length();
                    spannable.setSpan(new android.text.style.ForegroundColorSpan(androidx.core.content.ContextCompat.getColor(context, R.color.text_color_bleu)), index, end, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    spannable.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD), index, end, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    spannable.setSpan(new android.text.style.ClickableSpan() {
                        @Override
                        public void onClick(@NonNull View widget) {
                            Intent intent = new Intent(context, UserPageActivity.class);
                            intent.putExtra("user_id", u.getId());
                            context.startActivity(intent);
                        }
                        @Override
                        public void updateDrawState(@NonNull android.text.TextPaint ds) {
                            super.updateDrawState(ds);
                            ds.setColor(androidx.core.content.ContextCompat.getColor(context, R.color.text_color_bleu));
                            ds.setUnderlineText(false);
                        }
                    }, index, end, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);

                    index = content.indexOf(name, end);
                }
            }
        }
        return spannable;
    }
}
