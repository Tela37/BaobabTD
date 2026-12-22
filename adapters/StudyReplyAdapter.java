package td.teladoum.baobab.adapters;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import td.teladoum.baobab.R;
import td.teladoum.baobab.models.StudyReply;
import td.teladoum.baobab.utils.DateUtils;
import td.teladoum.baobab.utils.ImageUtils;

public class StudyReplyAdapter extends ListAdapter<StudyReply, StudyReplyAdapter.ViewHolder> {

    private final int currentUserId;
    private final OnReplyActionListener listener;

    private static final Map<String, String> REACTION_MAP = new HashMap<>();
    static {
        REACTION_MAP.put("👍", "LIKE");
        REACTION_MAP.put("❤️", "LOVE");
        REACTION_MAP.put("🥰", "CARE");
        REACTION_MAP.put("😄", "HAHA");
        REACTION_MAP.put("😮", "WOW");
        REACTION_MAP.put("😢", "SAD");
        REACTION_MAP.put("😡", "ANGRY");
    }

    public interface OnReplyActionListener {
        void onEditReply(StudyReply reply);
        void onReportReply(StudyReply reply);
        void onLikeReply(StudyReply reply);
        void onReactionReply(StudyReply reply, String reactionType);
    }

    public static final DiffUtil.ItemCallback<StudyReply> DIFF_CALLBACK = new DiffUtil.ItemCallback<StudyReply>() {
        @Override
        public boolean areItemsTheSame(@NonNull StudyReply oldItem, @NonNull StudyReply newItem) {
            return oldItem.getId() == newItem.getId();
        }

        @Override
        public boolean areContentsTheSame(@NonNull StudyReply oldItem, @NonNull StudyReply newItem) {
            return Objects.equals(oldItem.getContent(), newItem.getContent())
                    && Objects.equals(oldItem.getAuthorName(), newItem.getAuthorName())
                    && Objects.equals(oldItem.getAuthorProfileImage(), newItem.getAuthorProfileImage())
                    && Objects.equals(oldItem.getImagePath(), newItem.getImagePath())
                    && Objects.equals(oldItem.getCreatedAt(), newItem.getCreatedAt())
                    && Objects.equals(oldItem.getUserReactionType(), newItem.getUserReactionType())
                    && oldItem.getLikesCount() == newItem.getLikesCount()
                    && oldItem.isLikedByCurrentUser() == newItem.isLikedByCurrentUser();
        }

        @Override
        public Object getChangePayload(@NonNull StudyReply oldItem, @NonNull StudyReply newItem) {
            Bundle bundle = new Bundle();
            if (oldItem.getLikesCount() != newItem.getLikesCount()) {
                bundle.putInt("likes", newItem.getLikesCount());
            }
            if (oldItem.isLikedByCurrentUser() != newItem.isLikedByCurrentUser()) {
                bundle.putBoolean("liked", newItem.isLikedByCurrentUser());
            }
            if (!Objects.equals(oldItem.getUserReactionType(), newItem.getUserReactionType())) {
                bundle.putString("reaction", newItem.getUserReactionType());
            }
            return bundle.size() == 0 ? null : bundle;
        }
    };

    public StudyReplyAdapter(int currentUserId, OnReplyActionListener listener) {
        super(DIFF_CALLBACK);
        this.currentUserId = currentUserId;
        this.listener = listener;
    }

    public StudyReplyAdapter(List<StudyReply> initialList, int currentUserId, OnReplyActionListener listener) {
        super(DIFF_CALLBACK);
        this.currentUserId = currentUserId;
        this.listener = listener;
        submitList(initialList != null ? new ArrayList<>(initialList) : null);
    }

    public void updateData(List<StudyReply> newList) {
        submitList(newList != null ? new ArrayList<>(newList) : null);
    }

    private void updateReactionUI(@NonNull ViewHolder holder, StudyReply r) {
        if (holder.tvLikeComment != null) {
            holder.tvLikeComment.setVisibility(View.VISIBLE);
            String reaction = r.getUserReactionType();
            if ("LOVE".equalsIgnoreCase(reaction)) {
                holder.tvLikeComment.setText(holder.itemView.getContext().getString(R.string.adapter_reaction_love));
                holder.tvLikeComment.setTextColor(android.graphics.Color.RED);
            } else if ("CARE".equalsIgnoreCase(reaction)) {
                holder.tvLikeComment.setText(holder.itemView.getContext().getString(R.string.adapter_reaction_care));
                holder.tvLikeComment.setTextColor(androidx.core.content.ContextCompat.getColor(holder.itemView.getContext(), R.color.color_orange_reaction));
            } else if ("HAHA".equalsIgnoreCase(reaction)) {
                holder.tvLikeComment.setText(holder.itemView.getContext().getString(R.string.adapter_reaction_haha));
                holder.tvLikeComment.setTextColor(androidx.core.content.ContextCompat.getColor(holder.itemView.getContext(), R.color.color_orange_reaction));
            } else if ("WOW".equalsIgnoreCase(reaction)) {
                holder.tvLikeComment.setText(holder.itemView.getContext().getString(R.string.adapter_reaction_wow));
                holder.tvLikeComment.setTextColor(androidx.core.content.ContextCompat.getColor(holder.itemView.getContext(), R.color.text_color_bleu));
            } else if ("SAD".equalsIgnoreCase(reaction)) {
                holder.tvLikeComment.setText(holder.itemView.getContext().getString(R.string.adapter_reaction_sad));
                holder.tvLikeComment.setTextColor(androidx.core.content.ContextCompat.getColor(holder.itemView.getContext(), R.color.color_purple_reaction));
            } else if ("ANGRY".equalsIgnoreCase(reaction)) {
                holder.tvLikeComment.setText(holder.itemView.getContext().getString(R.string.adapter_reaction_angry));
                holder.tvLikeComment.setTextColor(android.graphics.Color.RED);
            } else if ("LIKE".equalsIgnoreCase(reaction) || r.isLikedByCurrentUser()) {
                holder.tvLikeComment.setText(holder.itemView.getContext().getString(R.string.adapter_reaction_like));
                holder.tvLikeComment.setTextColor(androidx.core.content.ContextCompat
                        .getColor(holder.itemView.getContext(), R.color.color_like_red));
            } else {
                holder.tvLikeComment.setText(holder.itemView.getContext().getString(R.string.adapter_reaction_like_simple));
                holder.tvLikeComment.setTextColor(androidx.core.content.ContextCompat
                        .getColor(holder.itemView.getContext(), R.color.color_blue_action));
            }
        }
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position, @NonNull List<Object> payloads) {
        if (payloads.isEmpty()) {
            onBindViewHolder(holder, position);
            return;
        }

        Object payload = payloads.get(0);
        if (!(payload instanceof Bundle)) {
            onBindViewHolder(holder, position);
            return;
        }

        Bundle bundle = (Bundle) payload;
        StudyReply reply = getItem(position);

        if (bundle.containsKey("likesCount") || bundle.containsKey("likes")) {
            if (holder.tvCommentLikesCount != null) {
                if (reply.getLikesCount() > 0) {
                    holder.tvCommentLikesCount.setVisibility(View.VISIBLE);
                    holder.tvCommentLikesCount.setText(
                            holder.itemView.getContext().getString(
                                    R.string.adapter_likes_count_format,
                                    reply.getLikesCount()
                            )
                    );
                } else {
                    holder.tvCommentLikesCount.setVisibility(View.GONE);
                }
            }
        }

        if (bundle.containsKey("reaction") || bundle.containsKey("liked")) {
            updateReactionUI(holder, reply);
        }
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_comment, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        StudyReply r = getItem(position);

        holder.tvCommentAuthorName.setText(r.getAuthorName() != null ? r.getAuthorName() : holder.itemView.getContext().getString(R.string.adapter_reply_default_author));
        PostAdapter.setupClickableSpans(holder.tvCommentContent, r.getContent(), holder.itemView.getContext());
        holder.tvCommentTime.setText(DateUtils.formatRelativeDate(r.getCreatedAt(), holder.itemView.getContext()));

        ImageUtils.loadProfileImage(holder.itemView.getContext(), r.getAuthorProfileImage(), holder.imgCommentAuthorAvatar);

        if (r.getImagePath() != null && !r.getImagePath().trim().isEmpty()) {
            if (holder.imgCommentImage != null) {
                holder.imgCommentImage.setVisibility(View.VISIBLE);
                boolean isVideo = r.getImagePath().toLowerCase().endsWith(".mp4") || r.getImagePath().toLowerCase().contains("youtube") || r.getImagePath().toLowerCase().endsWith(".mov") || r.getImagePath().toLowerCase().endsWith(".avi");
                if (isVideo) {
                    ImageUtils.loadVideoThumbnail(holder.itemView.getContext(), r.getImagePath(), holder.imgCommentImage);
                } else {
                    ImageUtils.loadStoryImage(holder.itemView.getContext(), r.getImagePath(), holder.imgCommentImage);
                }
                holder.imgCommentImage.setOnClickListener(v -> {
                    if (isVideo) {
                        android.content.Intent intent = new android.content.Intent(v.getContext(), td.teladoum.baobab.activities.VideoPlayerActivity.class);
                        intent.putExtra("video_url", r.getImagePath());
                        intent.putExtra("video_title", v.getContext().getString(R.string.adapter_video_tutorial_title));
                        v.getContext().startActivity(intent);
                    } else {
                        ImageUtils.loadFullImage(v.getContext(), r.getImagePath(), holder.imgCommentImage);
                    }
                });
            }
        } else {
            if (holder.imgCommentImage != null) holder.imgCommentImage.setVisibility(View.GONE);
        }

        if (holder.tvReplyComment != null) {
            holder.tvReplyComment.setVisibility(View.VISIBLE);
            holder.tvReplyComment.setOnClickListener(v -> {
                if (listener != null) listener.onEditReply(r);
            });
        }

        if (holder.tvLikeComment != null) {
            holder.tvLikeComment.setVisibility(View.VISIBLE);
            String reaction = r.getUserReactionType();
            if ("LOVE".equalsIgnoreCase(reaction)) {
                holder.tvLikeComment.setText(holder.itemView.getContext().getString(R.string.adapter_reaction_love));
                holder.tvLikeComment.setTextColor(android.graphics.Color.RED);

            } else if ("CARE".equalsIgnoreCase(reaction)) {
                holder.tvLikeComment.setText(holder.itemView.getContext().getString(R.string.adapter_reaction_care));
                holder.tvLikeComment.setTextColor(androidx.core.content.ContextCompat.getColor(holder.itemView.getContext(), R.color.color_orange_reaction));
            }
            else if ("HAHA".equalsIgnoreCase(reaction)) {
                holder.tvLikeComment.setText(holder.itemView.getContext().getString(R.string.adapter_reaction_haha));
                holder.tvLikeComment.setTextColor(androidx.core.content.ContextCompat.getColor(holder.itemView.getContext(), R.color.color_orange_reaction));
            } else if ("WOW".equalsIgnoreCase(reaction)) {
                holder.tvLikeComment.setText(holder.itemView.getContext().getString(R.string.adapter_reaction_wow));
                holder.tvLikeComment.setTextColor(androidx.core.content.ContextCompat.getColor(holder.itemView.getContext(), R.color.text_color_bleu));
            } else if ("SAD".equalsIgnoreCase(reaction)) {
                holder.tvLikeComment.setText(holder.itemView.getContext().getString(R.string.adapter_reaction_sad));
                holder.tvLikeComment.setTextColor(androidx.core.content.ContextCompat.getColor(holder.itemView.getContext(), R.color.color_purple_reaction));
            } else if ("ANGRY".equalsIgnoreCase(reaction)) {
                holder.tvLikeComment.setText(holder.itemView.getContext().getString(R.string.adapter_reaction_angry));
                holder.tvLikeComment.setTextColor(android.graphics.Color.RED);
            } else if ("LIKE".equalsIgnoreCase(reaction) || r.isLikedByCurrentUser()) {
                holder.tvLikeComment.setText(holder.itemView.getContext().getString(R.string.adapter_reaction_like));
                holder.tvLikeComment.setTextColor(androidx.core.content.ContextCompat
                        .getColor(holder.itemView.getContext(), R.color.color_like_red));
            } else {
                holder.tvLikeComment.setText(holder.itemView.getContext().getString(R.string.adapter_reaction_like_simple));
                holder.tvLikeComment.setTextColor(androidx.core.content.ContextCompat
                        .getColor(holder.itemView.getContext(), R.color.color_blue_action));
            }

            holder.tvLikeComment.setOnClickListener(v -> {
                if (listener != null) listener.onLikeReply(r);
            });
            holder.tvLikeComment.setOnLongClickListener(v -> {
                showReactionPopup(holder.itemView.getContext(), r);
                return true;
            });
        }

        if (holder.tvCommentLikesCount != null) {
            if (r.getLikesCount() > 0) {
                holder.tvCommentLikesCount.setVisibility(View.VISIBLE);
                holder.tvCommentLikesCount.setText(holder.itemView.getContext().getString(R.string.adapter_likes_count_format, r.getLikesCount()));
            } else {
                holder.tvCommentLikesCount.setVisibility(View.GONE);
            }
        }

        if (holder.tvReportComment != null) {
            holder.tvReportComment.setVisibility(View.VISIBLE);
            holder.tvReportComment.setOnClickListener(v -> {
                if (listener != null) listener.onReportReply(r);
            });
        }

        holder.itemView.setOnLongClickListener(v -> {
            boolean isAuthor = (r.getUserId() == currentUserId);
            String[] options = isAuthor ? new String[]{v.getContext().getString(R.string.adapter_reply_action_edit), v.getContext().getString(R.string.adapter_btn_report), v.getContext().getString(R.string.cancel)}
                    : new String[]{v.getContext().getString(R.string.adapter_reply_action_report), v.getContext().getString(R.string.cancel)};

            new AlertDialog.Builder(v.getContext())
                    .setTitle(v.getContext().getString(R.string.adapter_reply_dialog_options_title))
                    .setItems(options, (dialog, which) -> {
                        if (isAuthor) {
                            switch (which) {
                                case 0:
                                    if (listener != null) listener.onEditReply(r);
                                    break;
                                case 1:
                                    if (listener != null) listener.onReportReply(r);
                                    break;
                            }
                        } else {
                            if (which == 0) {
                                if (listener != null) listener.onReportReply(r);
                            }
                        }
                    })
                    .show();
            return true;
        });
    }

    private void showReactionPopup(android.content.Context context, StudyReply reply) {
        View dialogView = LayoutInflater.from(context).inflate(R.layout.dialog_reaction_picker, null);
        AlertDialog dialog = new AlertDialog.Builder(context)
                .setView(dialogView)
                .create();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
        }

        android.widget.LinearLayout container = dialogView.findViewById(R.id.layoutReactionsContainer);
        if (container != null) {
            String[] emojis = new String[]{
                "👍", "❤️", "🥰", "😄", "😮", "😢", "😡",
                "👁️", "👍🏽", "☝🏽", "🐘", "🦣", "🦏", "🐓", "🐦", "🦅",
                "🍏", "⚽", "📚", "🔐", "🌟", "🐅", "🦮", "🐪", "🐫",
                "🐿️", "🦔", "🦌", "⭐"
            };
            for (String emoji : emojis) {
                TextView tv = new TextView(context);
                int size = (int) (44 * context.getResources().getDisplayMetrics().density);
                tv.setLayoutParams(new android.widget.LinearLayout.LayoutParams(size, size));
                tv.setGravity(android.view.Gravity.CENTER);
                tv.setText(emoji);
                tv.setTextSize(24f);
                android.util.TypedValue outValue = new android.util.TypedValue();
                context.getTheme().resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, outValue, true);
                tv.setBackgroundResource(outValue.resourceId);
                tv.setOnClickListener(v -> {
                    String type = REACTION_MAP.getOrDefault(emoji, emoji);
                    if (listener != null) listener.onReactionReply(reply, type);
                    dialog.dismiss();
                });
                container.addView(tv);
            }
        }

        dialog.show();
    }



    public static class ViewHolder extends RecyclerView.ViewHolder {
        ImageView imgCommentAuthorAvatar, imgCommentImage;
        TextView tvCommentAuthorName, tvCommentContent, tvCommentTime, tvCommentLikesCount;
        com.google.android.material.button.MaterialButton tvReplyComment, tvLikeComment, tvReportComment;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            imgCommentAuthorAvatar = itemView.findViewById(R.id.imgCommentAuthorAvatar);
            imgCommentImage = itemView.findViewById(R.id.imgCommentImage);
            tvCommentAuthorName = itemView.findViewById(R.id.tvCommentAuthorName);
            tvCommentContent = itemView.findViewById(R.id.tvCommentContent);
            tvCommentTime = itemView.findViewById(R.id.tvCommentTime);
            tvReplyComment = itemView.findViewById(R.id.tvReplyComment);
            tvLikeComment = itemView.findViewById(R.id.tvLikeComment);
            tvCommentLikesCount = itemView.findViewById(R.id.tvCommentLikesCount);
            tvReportComment = itemView.findViewById(R.id.tvReportComment);
        }
    }
}
