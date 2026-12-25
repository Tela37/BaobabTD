package td.teladoum.baobab.adapters;

import android.content.Intent;
import androidx.core.content.ContextCompat;
import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import com.google.android.material.button.MaterialButton;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

import td.teladoum.baobab.R;
import td.teladoum.baobab.activities.AcceuilActivity;
import td.teladoum.baobab.activities.CommenterActivity;
import td.teladoum.baobab.activities.FullScreenImageActivity;
import td.teladoum.baobab.activities.UserPageActivity;
import td.teladoum.baobab.helpers.GeminiHelper;
import td.teladoum.baobab.models.Post;
import td.teladoum.baobab.models.User;
import td.teladoum.baobab.repositories.PostRepository;
import td.teladoum.baobab.repositories.UserRepository;
import td.teladoum.baobab.utils.ImageUtils;
import td.teladoum.baobab.utils.TimeUtils;
import td.teladoum.baobab.utils.ToastUtils;

/**
 * Adaptateur RecyclerView pour l'affichage des publications (posts) sur le fil d'actualité.
 * Gère les photos, vidéos, textes, j'aime, réactions émojis (❤️, 😂, 👍, etc.), commentaires, partages,
 * l'édition/suppression pour l'auteur, le zoom d'image et la lecture vidéo.
 */
public class PostAdapter extends RecyclerView.Adapter<PostAdapter.PostViewHolder> {

    private final List<Post> postList;
    private final int currentUserId;
    private final OnPostClickListener listener;

    public interface OnPostClickListener {
        void onLikeClick(Post post);
        void onReactionClick(Post post, String reactionType);
        void onCommentClick(Post post);
        void onShareClick(Post post);
        void onReportClick(Post post);
        void onEditClick(Post post);
        void onDeleteClick(Post post);
        void onImageClick(String imagePath);
        void onImageClick(Post post);
        void onVideoClick(String videoPath);
    }

    public PostAdapter(List<Post> postList, int currentUserId, OnPostClickListener listener) {
        this.postList = postList;
        this.currentUserId = currentUserId;
        this.listener = listener;
        setHasStableIds(true);
    }

    @Override
    public long getItemId(int position) {
        if (postList != null && position >= 0 && position < postList.size()) {
            Post post = postList.get(position);
            return post != null ? post.getId() : position;
        }
        return position;
    }

    public void updatePosts(List<Post> newPosts) {
        if (newPosts == null) return;
        // Les Post du cache sont mutables : DiffUtil peut considérer deux versions
        // comme identiques et ne pas rafraîchir le bouton J'aime.
        if (newPosts != this.postList) {
            this.postList.clear();
            this.postList.addAll(newPosts);
        }
        notifyDataSetChanged();
    }

    private static class PostDiffCallback extends androidx.recyclerview.widget.DiffUtil.Callback {
        private final List<Post> oldList;
        private final List<Post> newList;

        public PostDiffCallback(List<Post> oldList, List<Post> newList) {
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
            Post oldPost = oldList.get(oldItemPosition);
            Post newPost = newList.get(newItemPosition);
            return oldPost != null && newPost != null && oldPost.getId() == newPost.getId();
        }

        @Override
        public boolean areContentsTheSame(int oldItemPosition, int newItemPosition) {
            Post oldPost = oldList.get(oldItemPosition);
            Post newPost = newList.get(newItemPosition);
            if (oldPost == null || newPost == null) return false;

            return oldPost.getLikesCount() == newPost.getLikesCount()
                    && oldPost.isLikedByCurrentUser() == newPost.isLikedByCurrentUser()
                    && java.util.Objects.equals(oldPost.getContent(), newPost.getContent())
                    && java.util.Objects.equals(oldPost.getUserReactionType(), newPost.getUserReactionType());
        }
    }

    @NonNull
    @Override
    public PostViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_post, parent, false);
        return new PostViewHolder(view);
    }

    @Override
    public void onViewRecycled(@NonNull PostViewHolder holder) {
        super.onViewRecycled(holder);
        if (holder.btnLikePost != null) {
            holder.btnLikePost.animate().cancel();
            holder.btnLikePost.setScaleX(1f);
            holder.btnLikePost.setScaleY(1f);
        }
    }

    @Override
    public void onBindViewHolder(@NonNull PostViewHolder holder, int position) {
        Post post = postList.get(position);

        String displayName = (post.getAuthorName() != null ? post.getAuthorName() : holder.itemView.getContext().getString(R.string.adapter_post_default_user));
        if (post.isPinned()) {
            displayName = "📌 " + displayName;
        }
        UserRepository userRepo = new UserRepository(holder.itemView.getContext());
        if (userRepo.getActiveRewardBadgesCount(post.getUserId()) > 0) {
            displayName += " 🏆";
        }
        User postAuthor = userRepo.getUserById(post.getUserId());
        boolean isVerified = postAuthor != null && postAuthor.isVerified();
        CharSequence formattedName = ImageUtils.formatNameWithVerifiedBadge
                (holder.itemView.getContext(), displayName, isVerified);
        holder.tvPostAuthorName.setText(formattedName);
        holder.tvPostTime.setText(formatTime(post.getCreatedAt(), holder.itemView.getContext()));

        if (holder.layoutMurDeUser2 != null) {
            if (post.getWallUserId() > 0 && post.getWallUserName() != null && !post.getWallUserName().trim().isEmpty()) {
                holder.layoutMurDeUser2.setVisibility(View.VISIBLE);
                if (holder.publicationMurU2 != null) {
                    holder.publicationMurU2.setText(holder.itemView.getContext().getString(R.string.post_wall_publication_format, displayName));
                }
                if (holder.nomDeUser2 != null) {
                    holder.nomDeUser2.setText(post.getWallUserName() + ")");
                }
            } else {
                holder.layoutMurDeUser2.setVisibility(View.GONE);
            }
        }


        ImageUtils.loadProfileImage(holder.itemView.getContext(),
                post.getAuthorProfileImage(), holder.imgPostAuthorAvatar);

        td.teladoum.baobab.repositories.StoryRepository storyRepo = new td.teladoum.baobab.repositories.StoryRepository(holder.itemView.getContext());
        boolean hasStory = storyRepo.userHasActiveStory(post.getUserId());
        if (holder.viewStoryRing != null) {
            if (hasStory) {
                holder.viewStoryRing.setVisibility(View.VISIBLE);
                boolean hasUnseen = storyRepo.userHasUnseenStory(post.getUserId(), currentUserId);
                holder.viewStoryRing.setBackgroundResource(hasUnseen ? R.drawable.bg_story_ring_blue : R.drawable.bg_story_ring_gray);
            } else {
                holder.viewStoryRing.setVisibility(View.GONE);
            }
        }

        View.OnClickListener authorClickListener = v -> {
            Intent intent = new Intent(v.getContext(), UserPageActivity.class);
            intent.putExtra("user_id", post.getUserId());
            v.getContext().startActivity(intent);
        };
        holder.imgPostAuthorAvatar.setOnClickListener(authorClickListener);
        holder.tvPostAuthorName.setOnClickListener(authorClickListener);
        if (holder.viewStoryRing != null) {
            holder.viewStoryRing.setOnClickListener(authorClickListener);
        }

        View.OnClickListener postClickListener = v -> {
            Intent intent = new Intent(v.getContext(), CommenterActivity.class);
            intent.putExtra("post_id", post.getId());
            v.getContext().startActivity(intent);
        };

        if (post.getContent() != null && !post.getContent().trim().isEmpty()) {
            holder.tvPostContent.setVisibility(View.VISIBLE);
            setupClickableSpans(holder.tvPostContent, post.getContent(), holder.itemView.getContext());
            holder.tvPostContent.setOnClickListener(postClickListener);
        } else {
            holder.tvPostContent.setVisibility(View.GONE);
        }

        // Image(s) du post (Support 4-quadrant Facebook style)
        List<String> imageList = post.getImageList();
        if (imageList.isEmpty() && post.getImagePath() != null && !post.getImagePath().trim().isEmpty() && !post.getImagePath().equalsIgnoreCase("null")) {
            imageList.add(post.getImagePath().trim());
        }

        if (!imageList.isEmpty()) {
            if (imageList.size() == 1) {
                if (holder.layoutPostMultiImageGrid != null) {
                    holder.layoutPostMultiImageGrid.setVisibility(View.GONE);
                }
                if (holder.layoutPostImageContainer != null) {
                    holder.layoutPostImageContainer.setVisibility(View.VISIBLE);
                }
                holder.imgPostImage.setVisibility(View.VISIBLE);

                ImageUtils.loadFullImage(holder.itemView.getContext(),
                        imageList.get(0),
                        holder.imgPostImage);

                holder.imgPostImage.post(() -> {

                    android.graphics.drawable.Drawable drawable =
                            holder.imgPostImage.getDrawable();

                    if (drawable == null) return;

                    int imageWidth = drawable.getIntrinsicWidth();
                    int imageHeight = drawable.getIntrinsicHeight();

                    if (imageWidth <= 0 || imageHeight <= 0) return;

                    int screenWidth =
                            holder.itemView.getResources()
                                    .getDisplayMetrics().widthPixels;

                    int calculatedHeight =
                            (int) (((float) imageHeight / imageWidth) * screenWidth);

                    int minHeight =
                            (int) (220 * holder.itemView.getResources()
                                    .getDisplayMetrics().density);

                    int maxHeight =
                            (int) (650 * holder.itemView.getResources()
                                    .getDisplayMetrics().density);

                    calculatedHeight =
                            Math.max(minHeight,
                                    Math.min(calculatedHeight, maxHeight));

                    ViewGroup.LayoutParams params =
                            holder.imgPostImage.getLayoutParams();

                    params.height = calculatedHeight;

                    holder.imgPostImage.setLayoutParams(params);
                });

                if (post.isSensitive()) {
                    if (holder.layoutSensitiveOverlay != null) {
                        holder.layoutSensitiveOverlay.setVisibility(View.VISIBLE);
                    }
                    holder.imgPostImage.setAlpha(0.2f);
                    if (holder.btnRevealSensitive != null) {
                        holder.btnRevealSensitive.setOnClickListener(v -> {
                            if (holder.layoutSensitiveOverlay != null) {
                                holder.layoutSensitiveOverlay.setVisibility(View.GONE);
                            }
                            holder.imgPostImage.setAlpha(1.0f);
                        });
                    }
                } else {
                    if (holder.layoutSensitiveOverlay != null) {
                        holder.layoutSensitiveOverlay.setVisibility(View.GONE);
                    }
                    holder.imgPostImage.setAlpha(1.0f);
                }

                View.OnClickListener singleImageClickListener = v -> {

                    if (!post.isSensitive() ||
                            (holder.layoutSensitiveOverlay != null &&
                                    holder.layoutSensitiveOverlay.getVisibility() == View.GONE)) {

                        Intent intent = new Intent(
                                holder.itemView.getContext(),
                                FullScreenImageActivity.class);

                        intent.putExtra(
                                "image_path",
                                imageList.get(0));
                        putPostExtras(intent, post);

                        holder.itemView.getContext()
                                .startActivity(intent);
                    }
                };

                holder.imgPostImage.setOnClickListener(singleImageClickListener);
                if (holder.layoutPostImageContainer != null) {
                    holder.layoutPostImageContainer.setOnClickListener(singleImageClickListener);
                }

                View.OnLongClickListener singleImageLongClickListener = v -> {
                    if (post.getUserId() == currentUserId) {
                        showPostActionDialog(holder.itemView.getContext(), post);
                        return true;
                    }
                    return false;
                };
                holder.imgPostImage.setOnLongClickListener(singleImageLongClickListener);
                if (holder.layoutPostImageContainer != null) {
                    holder.layoutPostImageContainer.setOnLongClickListener(singleImageLongClickListener);
                }
            } else {
                if (holder.layoutPostImageContainer != null) {
                    holder.layoutPostImageContainer.setVisibility(View.GONE);
                }
                if (holder.layoutPostMultiImageGrid != null) {
                    holder.layoutPostMultiImageGrid.setVisibility(View.VISIBLE);
                }

                ImageView[] grids = new ImageView[]{holder.imgGrid1, holder.imgGrid2, holder.imgGrid3, holder.imgGrid4};
                for (int i = 0; i < 4; i++) {
                    if (grids[i] != null) {
                        if (i < imageList.size()) {
                            grids[i].setVisibility(View.VISIBLE);
                            ImageUtils.loadPostImage(holder.itemView.getContext(), imageList.get(i), grids[i]);
                        } else {
                            grids[i].setVisibility(View.GONE);
                        }
                    }
                }

                if (holder.tvMorePhotosOverlay != null) {
                    if (imageList.size() > 4) {
                        holder.tvMorePhotosOverlay.setVisibility(View.VISIBLE);
                        int remaining = imageList.size() - 4;
                        holder.tvMorePhotosOverlay.setText(holder.itemView.getContext().getString(R.string.more_photos_format, remaining));
                    } else {
                        holder.tvMorePhotosOverlay.setVisibility(View.GONE);
                    }
                }

                if (holder.layoutPostMultiImageGrid != null) {
                    holder.layoutPostMultiImageGrid.setOnClickListener(v -> openGallery(holder, imageList, 0, post));
                }
                if (holder.imgGrid1 != null) {
                    holder.imgGrid1.setOnClickListener(v -> openGallery(holder, imageList, 0, post));
                }
                if (holder.imgGrid2 != null) {
                    holder.imgGrid2.setOnClickListener(v -> openGallery(holder, imageList, 1, post));
                }
                if (holder.imgGrid3 != null) {
                    holder.imgGrid3.setOnClickListener(v -> openGallery(holder, imageList, 2, post));
                }
                if (holder.imgGrid4 != null) {
                    holder.imgGrid4.setOnClickListener(v -> openGallery(holder, imageList, 3, post));
                }
                if (holder.tvMorePhotosOverlay != null) {
                    holder.tvMorePhotosOverlay.setOnClickListener(v -> openGallery(holder, imageList, 0, post));
                }
            }
        } else {
            if (holder.layoutPostImageContainer != null) {
                holder.layoutPostImageContainer.setVisibility(View.GONE);
            }
            if (holder.layoutPostMultiImageGrid != null) {
                holder.layoutPostMultiImageGrid.setVisibility(View.GONE);
            }
            holder.imgPostImage.setOnClickListener(null);
            holder.imgPostImage.setOnLongClickListener(null);
        }

        // Vidéo du post
        if (post.getVideoPath() != null && !post.getVideoPath().trim().isEmpty()) {
            if (holder.layoutPostVideo != null) {
                holder.layoutPostVideo.setVisibility(View.VISIBLE);
                if (holder.imgPostVideoThumbnail != null) {
                    ImageUtils.loadVideoThumbnail(holder.itemView.getContext(), post.getVideoPath(), holder.imgPostVideoThumbnail);
                }
                View.OnClickListener videoClickListener = v -> {
                    if (listener != null) {
                        listener.onVideoClick(post.getVideoPath());
                    }
                };
                holder.layoutPostVideo.setOnClickListener(videoClickListener);
                if (holder.ibPlayPostVideo != null) {
                    holder.ibPlayPostVideo.setOnClickListener(videoClickListener);
                }
            }
        } else {
            if (holder.layoutPostVideo != null) {
                holder.layoutPostVideo.setVisibility(View.GONE);
            }
        }

        UserRepository uRepo = new UserRepository(holder.itemView.getContext());
        User currentUser = uRepo.getUserById(currentUserId);
        boolean isAdmin = currentUser != null && (currentUser.isAdmin() || uRepo.isSuperAdmin(currentUserId));
        if (holder.tvPostReportCount != null) {
            if (isAdmin && post.getReportCount() > 0) {
                holder.tvPostReportCount.setText(holder.itemView.getContext().getString(R.string.adapter_post_reports, post.getReportCount()));
                holder.tvPostReportCount.setVisibility(View.VISIBLE);
            } else {
                holder.tvPostReportCount.setVisibility(View.GONE);
            }
        }

        bindReactions(holder, post);

        // ============================================
        // BAOBABTD : BOUTON J'AIME STYLE FACEBOOK
        // Couleur principale : VERT
        // ============================================

        String reaction = post.getUserReactionType();

        boolean isLike =
                "LIKE".equalsIgnoreCase(reaction)
                        || "👍".equals(reaction)
                        || ((reaction == null || reaction.trim().isEmpty())
                        && post.isLikedByCurrentUser());

        int greenColor = ContextCompat.getColor(holder.itemView.getContext(), R.color.colorPrimary);
        int grayColor = ContextCompat.getColor(holder.itemView.getContext(), R.color.color_757575);

        // Ne jamais afficher le mot LIKE/J'aime dans le bouton.
        // La réaction choisie reste identifiée par son emoji.
        holder.btnLikePost.setIcon(null);
        holder.btnLikePost.setText("");
        holder.btnLikePost.setIconTint(null);
        holder.btnLikePost.setContentDescription("J'aime");
        if ("LOVE".equalsIgnoreCase(reaction) || "❤️".equals(reaction)) {
            holder.btnLikePost.setText("❤️");
            holder.btnLikePost.setContentDescription("J'adore");
        } else if ("HAHA".equalsIgnoreCase(reaction) || "😄".equals(reaction) || "😆".equals(reaction)) {
            holder.btnLikePost.setText("😄");
            holder.btnLikePost.setContentDescription("Haha");
        } else if ("WOW".equalsIgnoreCase(reaction) || "😮".equals(reaction)) {
            holder.btnLikePost.setText("😮");
            holder.btnLikePost.setContentDescription("Waouh");
        } else if ("SAD".equalsIgnoreCase(reaction) || "😢".equals(reaction)) {
            holder.btnLikePost.setText("😢");
            holder.btnLikePost.setContentDescription("Triste");
        } else if ("ANGRY".equalsIgnoreCase(reaction) || "😡".equals(reaction)) {
            holder.btnLikePost.setText("😡");
            holder.btnLikePost.setContentDescription("Colère");
        } else if ("CARE".equalsIgnoreCase(reaction) || "🥰".equals(reaction)) {
            holder.btnLikePost.setText("🥰");
            holder.btnLikePost.setContentDescription("Solidaire");
        } else if (isLike) {
            holder.btnLikePost.setIconResource(R.drawable.ic_like_facebook_active);
            holder.btnLikePost.setIconTint(android.content.res.ColorStateList.valueOf(greenColor));
            holder.btnLikePost.setContentDescription("Annuler J'aime");
        } else {
            holder.btnLikePost.setIconResource(R.drawable.ic_like_facebook);
            holder.btnLikePost.setIconTint(null);
        }
        // Espacement entre l'icône et le texte
        int spacing = (int) (
                6 * holder.itemView.getResources()
                        .getDisplayMetrics().density
        );

        holder.btnLikePost.setCompoundDrawablePadding(spacing);

        int likesCount = Math.max(0, post.getLikesCount());
        if (holder.btnLikePost != null) {
            String currentText = holder.btnLikePost.getText().toString();
            if (!currentText.isEmpty() && !currentText.matches("\\d+")) {
                holder.btnLikePost.setText(currentText + (likesCount > 0 ? " " + likesCount : ""));
            } else {
                holder.btnLikePost.setText(likesCount > 0 ? String.valueOf(likesCount) : "");
            }
        }

        holder.btnLikePost.setOnClickListener(v -> {
            animateLikeButton(holder.btnLikePost);
            if (listener != null) {
                listener.onLikeClick(post);
            }
        });
        holder.btnLikePost.setOnLongClickListener(v -> {
            if (post.isLikedByCurrentUser() ||
                    (post.getUserReactionType() != null &&
                            !post.getUserReactionType().trim().isEmpty() &&
                            !"UNLIKE".equalsIgnoreCase(post.getUserReactionType()))) {
                if (listener != null) listener.onReactionClick(post, "UNLIKE");
            } else {
                showReactionPopup(holder.itemView.getContext(), post);
            }
            return true;
        });

        if (holder.btnCommentPost != null) {
            int cCount = Math.max(0, post.getCommentsCount());
            holder.btnCommentPost.setText(cCount > 0 ? String.valueOf(cCount) : "");
            holder.btnCommentPost.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onCommentClick(post);
                }
            });
        }

        if (holder.btnSharePost != null) {
            int sCount = Math.max(0, post.getSharesCount());
            holder.btnSharePost.setText(sCount > 0 ? String.valueOf(sCount) : "");
            holder.btnSharePost.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onShareClick(post);
                }
            });
        }

        if (holder.btnSavePost != null) {
            holder.btnSavePost.setOnClickListener(v -> {
                PostRepository repo = new PostRepository(holder.itemView.getContext());
                boolean saved = repo.toggleSavePost(post.getId(), currentUserId);
                ToastUtils.showInfo(holder.itemView.getContext(), saved ? "Publication enregistrée" : "Publication retirée des enregistrés");
            });
        }

        if (post.getUserId() == currentUserId) {
            if (holder.ibEditPost != null) {
                holder.ibEditPost.setVisibility(View.VISIBLE);
                holder.ibEditPost.setOnClickListener(v -> {
                    if (listener != null) {
                        listener.onEditClick(post);
                    }
                });
            }
            if (holder.ibDeletePost != null) {
                holder.ibDeletePost.setVisibility(View.VISIBLE);
                holder.ibDeletePost.setOnClickListener(v -> {
                    if (listener != null) {
                        listener.onDeleteClick(post);
                    }
                });
            }
        } else {
            if (holder.ibEditPost != null) {
                holder.ibEditPost.setVisibility(View.GONE);
            }
            if (holder.ibDeletePost != null) {
                holder.ibDeletePost.setVisibility(View.GONE);
            }
        }

        holder.itemView.setOnLongClickListener(v -> {
            showPostActionDialog(holder.itemView.getContext(), post);
            return true;
        });
    }

    private void showPostActionDialog(android.content.Context context, Post post) {
        boolean isEditable = (post.getUserId() == currentUserId);
        List<String> options = new java.util.ArrayList<>();

        if (post.getUserId() == currentUserId) {
            options.add(post.isPinned() ? context.getString(R.string.adapter_post_action_unpin_profile) : context.getString(R.string.adapter_post_action_pin_profile));
            if (isEditable) {
                options.add(context.getString(R.string.adapter_post_action_edit));
            }
            options.add(context.getString(R.string.adapter_post_action_delete));
        }

        List<String> extractedUrls = new java.util.ArrayList<>();
        if (post.getContent() != null) {
            java.util.regex.Matcher m = android.util.Patterns.WEB_URL.matcher(post.getContent());
            while (m.find()) {
                String url = m.group();
                if (!extractedUrls.contains(url)) {
                    extractedUrls.add(url);
                }
            }
        }

        if (!extractedUrls.isEmpty()) {
            options.add(context.getString(R.string.adapter_post_action_open_link, extractedUrls.get(0)));
            options.add(context.getString(R.string.adapter_post_action_copy_link));
        }

        options.add(post.isSavedByCurrentUser() ? context.getString(R.string.adapter_post_action_unsave) : context.getString(R.string.adapter_post_action_save));

        boolean hasTextContent = post.getContent() != null && !post.getContent().trim().isEmpty();
        if (hasTextContent) {
            options.add(context.getString(R.string.adapter_post_action_translate));
        }

        options.add(context.getString(R.string.cancel));

        String[] items = options.toArray(new String[0]);

        AlertDialog dialog = new AlertDialog.Builder(context)
                .setTitle(context.getString(R.string.adapter_post_dialog_title))
                .setItems(items, (dialog1, which) -> {
                    String selected = items[which];
                    PostRepository repo = new PostRepository(context);

                    if (selected.contains("Épingler") || selected.contains("Désépingler")) {
                        boolean pinned = repo.togglePinPost(post.getId(), currentUserId);
                        ToastUtils.showInfo(context, pinned ? context.getString(R.string.adapter_post_toast_pinned) : context.getString(R.string.adapter_post_toast_unpinned));
                    } else if (selected.contains("Modifier")) {
                        if (listener != null) {
                            listener.onEditClick(post);
                        }
                    } else if (selected.contains("Supprimer")) {
                        if (listener != null) {
                            listener.onDeleteClick(post);
                        }
                    } else if (selected.contains("Ouvrir le lien")) {
                        if (!extractedUrls.isEmpty()) {
                            String urlToOpen = extractedUrls.get(0);
                            if (!urlToOpen.startsWith("http://") && !urlToOpen.startsWith("https://")) {
                                urlToOpen = "https://" + urlToOpen;
                            }
                            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(urlToOpen));
                            context.startActivity(intent);
                        }
                    } else if (selected.contains("Copier le lien")) {
                        if (!extractedUrls.isEmpty()) {
                            android.content.ClipboardManager clipboard = (android.content.ClipboardManager) context.getSystemService(android.content.Context.CLIPBOARD_SERVICE);
                            android.content.ClipData clip = android.content.ClipData.newPlainText(context.getString(R.string.adapter_post_link_clip_label), extractedUrls.get(0));
                            if (clipboard != null) clipboard.setPrimaryClip(clip);
                            ToastUtils.showSuccess(context, context.getString(R.string.adapter_post_toast_link_copied));
                        }
                    } else if (selected.contains("Enregistrer") || selected.contains("Retirer des enregistrés")) {
                        boolean saved = repo.toggleSavePost(post.getId(), currentUserId);
                        ToastUtils.showInfo(context, saved ? context.getString(R.string.adapter_post_toast_saved) : context.getString(R.string.adapter_post_toast_unsaved));
                    } else if (selected.contains("Traduire")) {
                        GeminiHelper.showTranslateDialog(context, post.getContent());
                    }
                })
                .show();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(R.drawable.bg_rounded_dialog);
        }
    }

    private static final String[] ALL_REACTION_EMOJIS = new String[]{
            "👍", "❤️", "🥰", "😄", "😮", "😢", "😡"
    };

    private void showReactionPopup(android.content.Context context, Post post) {
        if (post == null) return;
        // La liste d'émojis dépasse la largeur d'une rangée. Une grille
        // défilante garantit que chaque réaction est visible et cliquable.
        android.widget.GridLayout grid = new android.widget.GridLayout(context);
        grid.setColumnCount(5);
        int padding = (int) (8 * context.getResources().getDisplayMetrics().density);
        grid.setPadding(padding, padding, padding, padding);
        android.widget.ScrollView scroll = new android.widget.ScrollView(context);
        scroll.setFillViewport(false);
        scroll.addView(grid);
        AlertDialog dialog = new AlertDialog.Builder(context)
                .setTitle(context.getString(R.string.adapter_post_choose_reaction))
                .setView(scroll)
                .create();
        final int cell = (int) (52 * context.getResources().getDisplayMetrics().density);
        for (String emoji : ALL_REACTION_EMOJIS) {
            TextView tv = new TextView(context);
            tv.setGravity(android.view.Gravity.CENTER);
            tv.setText(emoji);
            tv.setTextSize(25f);
            tv.setContentDescription(context.getString(R.string.adapter_post_react_with_format, emoji));
            tv.setClickable(true);
            tv.setFocusable(true);
            android.util.TypedValue background = new android.util.TypedValue();
            if (context.getTheme().resolveAttribute(
                    android.R.attr.selectableItemBackground, background, true)) {
                tv.setBackgroundResource(background.resourceId);
            }
            grid.addView(tv, new android.widget.GridLayout.LayoutParams(
                    android.widget.GridLayout.spec(android.widget.GridLayout.UNDEFINED),
                    android.widget.GridLayout.spec(android.widget.GridLayout.UNDEFINED)));
            tv.getLayoutParams().width = cell;
            tv.getLayoutParams().height = cell;
            tv.setOnClickListener(v -> {
                String type = emoji;
                if ("👍".equals(emoji)) type = "LIKE";
                else if ("❤️".equals(emoji)) type = "LOVE";
                else if ("🥰".equals(emoji)) type = "CARE";
                else if ("😄".equals(emoji)) type = "HAHA";
                else if ("😮".equals(emoji)) type = "WOW";
                else if ("😢".equals(emoji)) type = "SAD";
                else if ("😡".equals(emoji)) type = "ANGRY";
                String current = post.getUserReactionType();
                if (type.equalsIgnoreCase(current) ||
                        ("LIKE".equals(type) && current == null && post.isLikedByCurrentUser())) {
                    type = "UNLIKE";
                }
                dialog.dismiss();
                if (listener != null) listener.onReactionClick(post, type);
            });
        }
        int maxHeight = (int) (context.getResources().getDisplayMetrics().heightPixels * 0.6f);
        scroll.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                Math.min(maxHeight, cell * 7 + padding * 2)));
        dialog.show();
    }

    @Override
    public int getItemCount() {
        return postList.size();
    }

    /**
     * Formate et configure les hashtags (#) et mentions (@) cliquables dans un TextView.
     * Les hashtags ouvrent le filtre de recherche et les mentions redirigent vers le profil de l'utilisateur.
     */
    public static void setupClickableSpans(TextView textView, String content, android.content.Context context) {
        if (textView == null || content == null || content.trim().isEmpty()) return;

        android.text.SpannableString spannableString = new android.text.SpannableString(content);
        java.util.regex.Pattern pattern = java.util.regex.Pattern.compile("(#\\w+|@\\w+)");
        java.util.regex.Matcher matcher = pattern.matcher(content);

        while (matcher.find()) {
            final String match = matcher.group();
            int start = matcher.start();
            int end = matcher.end();

            android.text.style.ClickableSpan clickableSpan = new android.text.style.ClickableSpan() {
                @Override
                public void onClick(@NonNull View widget) {
                    if (match.startsWith("#")) {
                        if (context instanceof AcceuilActivity) {
                            ((AcceuilActivity) context).filterPostsByTag(match);
                        } else {
                            Intent intent = new Intent(context, AcceuilActivity.class);
                            intent.putExtra("search_query", match);
                            context.startActivity(intent);
                        }
                    } else if (match.startsWith("@")) {
                        String username = match.substring(1);
                        Intent intent = new Intent(context, UserPageActivity.class);
                        intent.putExtra("user_name", username);
                        context.startActivity(intent);
                    }
                }

                @Override
                public void updateDrawState(@NonNull android.text.TextPaint ds) {
                    super.updateDrawState(ds);
                    ds.setUnderlineText(false);
                    if (match.startsWith("#")) {
                        ds.setColor(androidx.core.content.ContextCompat.getColor(textView.getContext(), R.color.text_color_bleu));
                    } else {
                        ds.setColor(androidx.core.content.ContextCompat.getColor(textView.getContext(), R.color.green));
                    }
                }
            };

            spannableString.setSpan(clickableSpan, start, end, android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        }

        textView.setText(spannableString);
        textView.setMovementMethod(android.text.method.LinkMovementMethod.getInstance());
    }

    private String formatTime(String dateTime, android.content.Context context) {
        return TimeUtils.getRelativeTimeText(dateTime);
    }

    private void openGallery(PostViewHolder holder, List<String> imageList, int startPosition, Post post) {
        Intent intent = new Intent(holder.itemView.getContext(), FullScreenImageActivity.class);
        intent.putStringArrayListExtra("image_list", new java.util.ArrayList<>(imageList));
        intent.putExtra("start_position", startPosition);
        putPostExtras(intent, post);
        holder.itemView.getContext().startActivity(intent);
    }

    private void putPostExtras(Intent intent, Post post) {
        if (post == null) return;
        intent.putExtra("post_id", post.getId());
        intent.putExtra("author_name", post.getAuthorName());
        intent.putExtra("author_avatar", post.getAuthorProfileImage());
        intent.putExtra("caption", post.getContent());
        intent.putExtra("created_at", post.getCreatedAt());
        intent.putExtra("likes_count", post.getLikesCount());
        intent.putExtra("comments_count", post.getCommentsCount());
        intent.putExtra("shares_count", post.getSharesCount());
        intent.putExtra("is_liked", post.isLikedByCurrentUser());
        intent.putExtra("user_reaction", post.getUserReactionType());
    }

    public static class PostViewHolder extends RecyclerView.ViewHolder {

        ImageView imgPostAuthorAvatar;
        TextView tvPostAuthorName;
        TextView tvPostTime;
        ImageButton ibEditPost;
        ImageButton ibDeletePost;
        TextView tvPostContent;
        ImageView imgPostImage;
        View layoutPostImageContainer;
        View layoutSensitiveOverlay;
        Button btnRevealSensitive;

        View layoutPostMultiImageGrid;
        ImageView imgGrid1, imgGrid2, imgGrid3, imgGrid4;
        TextView tvMorePhotosOverlay;

        View layoutPostVideo;
        ImageView imgPostVideoThumbnail;
        ImageView ibPlayPostVideo;

        MaterialButton btnLikePost;
        MaterialButton btnCommentPost;
        MaterialButton btnSharePost;
        MaterialButton btnSavePost;
        TextView tvLikesCount;
        TextView tvSharesCount;
        TextView tvPostReportCount;
        TextView tvReaction1, tvReaction2;
        View viewStoryRing;
        View layoutMurDeUser2;
        TextView publicationMurU2;
        TextView nomDeUser2;

        public PostViewHolder(@NonNull View itemView) {
            super(itemView);

            imgPostAuthorAvatar = itemView.findViewById(R.id.imgPostAuthorAvatar);
            tvPostAuthorName = itemView.findViewById(R.id.tvPostAuthorName);
            tvPostTime = itemView.findViewById(R.id.tvPostTime);
            ibEditPost = itemView.findViewById(R.id.ibEditPost);
            ibDeletePost = itemView.findViewById(R.id.ibDeletePost);
            tvPostContent = itemView.findViewById(R.id.tvPostContent);
            imgPostImage = itemView.findViewById(R.id.imgPostImage);
            layoutPostImageContainer = itemView.findViewById(R.id.layoutPostImageContainer);
            layoutSensitiveOverlay = itemView.findViewById(R.id.layoutSensitiveOverlay);
            btnRevealSensitive = itemView.findViewById(R.id.btnRevealSensitive);

            layoutPostMultiImageGrid = itemView.findViewById(R.id.layoutPostMultiImageGrid);
            imgGrid1 = itemView.findViewById(R.id.imgGrid1);
            imgGrid2 = itemView.findViewById(R.id.imgGrid2);
            imgGrid3 = itemView.findViewById(R.id.imgGrid3);
            imgGrid4 = itemView.findViewById(R.id.imgGrid4);
            tvMorePhotosOverlay = itemView.findViewById(R.id.tvMorePhotosOverlay);

            layoutPostVideo = itemView.findViewById(R.id.layoutPostVideo);
            imgPostVideoThumbnail = itemView.findViewById(R.id.imgPostVideoThumbnail);
            ibPlayPostVideo = itemView.findViewById(R.id.ibPlayPostVideo);

            btnLikePost = itemView.findViewById(R.id.btnLikePost);
            btnCommentPost = itemView.findViewById(R.id.btnCommentPost);
            btnSharePost = itemView.findViewById(R.id.btnSharePost);
            btnSavePost = itemView.findViewById(R.id.btnSavePost);
            tvLikesCount = itemView.findViewById(R.id.tvLikesCount);
            tvSharesCount = itemView.findViewById(R.id.tvSharesCount);
            tvPostReportCount = itemView.findViewById(R.id.tvPostReportCount);
            tvReaction1 = itemView.findViewById(R.id.tvReaction1);
            tvReaction2 = itemView.findViewById(R.id.tvReaction2);
            viewStoryRing = itemView.findViewById(R.id.viewStoryRing);
            layoutMurDeUser2 = itemView.findViewById(R.id.layout_mur_de_user2);
            publicationMurU2 = itemView.findViewById(R.id.publicationMurU2);
            nomDeUser2 = itemView.findViewById(R.id.nom_de_user2);
        }
    }

    private void bindReactions(PostViewHolder holder, Post post) {
        int likesCount = Math.max(0, post.getLikesCount());
        String myReaction = post.getUserReactionType();

        if (holder.btnLikePost != null) {
            String currentLikeText = holder.btnLikePost.getText().toString();
            String countStr = likesCount > 0 ? " " + likesCount : "";
            if (!currentLikeText.isEmpty() && !currentLikeText.matches("\\d+")) {
                holder.btnLikePost.setText(currentLikeText + countStr);
            } else {
                holder.btnLikePost.setText(likesCount > 0 ? String.valueOf(likesCount) : "");
            }
        }

        List<String> emojis = new ArrayList<>();
        List<String> repositoryEmojis = PostRepository.getReactionEmojisForPost(post.getId());
        if (repositoryEmojis != null) {
            emojis.addAll(repositoryEmojis);
        }

        String myEmoji = getReactionEmoji(myReaction);
        if (myEmoji.isEmpty() && post.isLikedByCurrentUser()) {
            myEmoji = "👍";
        }

        if (!myEmoji.isEmpty() && !emojis.contains(myEmoji)) {
            emojis.add(0, myEmoji);
        }

        List<String> uniqueEmojis = new ArrayList<>();
        for (String emoji : emojis) {
            if (emoji != null && !emoji.trim().isEmpty() && !uniqueEmojis.contains(emoji)) {
                uniqueEmojis.add(emoji);
            }
        }

        if (holder.tvReaction1 != null) {
            if (!uniqueEmojis.isEmpty()) {
                holder.tvReaction1.setText(uniqueEmojis.get(0));
                holder.tvReaction1.setVisibility(View.VISIBLE);
            } else if (likesCount > 0) {
                holder.tvReaction1.setText("👍");
                holder.tvReaction1.setVisibility(View.VISIBLE);
            } else {
                holder.tvReaction1.setText("");
                holder.tvReaction1.setVisibility(View.GONE);
            }
        }

        if (holder.tvReaction2 != null) {
            if (uniqueEmojis.size() > 1) {
                holder.tvReaction2.setText(uniqueEmojis.get(1));
                holder.tvReaction2.setVisibility(View.VISIBLE);
            } else {
                holder.tvReaction2.setText("");
                holder.tvReaction2.setVisibility(View.GONE);
            }
        }
    }

    public void refreshPostReactions(long postId) {
        for (int i = 0; i < postList.size(); i++) {
            Post post = postList.get(i);
            if (post != null && post.getId() == postId) {
                notifyItemChanged(i);
                return;
            }
        }
    }

    private void animateLikeButton(MaterialButton button) {
        if (button == null) {
            return;
        }
        button.animate().cancel();
        button.setScaleX(1f);
        button.setScaleY(1f);
        button.animate()
                .scaleX(1.10f)
                .scaleY(1.10f)
                .setDuration(110)
                .withEndAction(() -> {
                    button.animate()
                            .scaleX(1f)
                            .scaleY(1f)
                            .setDuration(130)
                            .start();
                })
                .start();
    }

    private String getReactionEmoji(String reactionType) {
        if (reactionType == null) return "";
        String upper = reactionType.toUpperCase();
        if (upper.equals("LIKE") || upper.contains("THUMB") || upper.contains("👍")) return "👍";
        if (upper.contains("LOVE") || upper.contains("❤️")) return "❤️";
        if (upper.contains("HAHA") || upper.contains("😄") || upper.contains("😆")) return "😄";
        if (upper.contains("WOW") || upper.contains("😮")) return "😮";
        if (upper.contains("SAD") || upper.contains("😢")) return "😢";
        if (upper.contains("ANGRY") || upper.contains("😡")) return "😡";
        if (upper.contains("CARE") || upper.contains("🥰")) return "🥰";
        if (upper.equalsIgnoreCase("UNLIKE")) return "";
        return "👍";
    }
}
