package td.teladoum.baobab.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.viewpager2.widget.ViewPager2;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import es.dmoral.toasty.Toasty;
import td.teladoum.baobab.R;
import td.teladoum.baobab.adapters.FullScreenImagePagerAdapter;
import td.teladoum.baobab.models.Post;
import td.teladoum.baobab.repositories.PostRepository;
import td.teladoum.baobab.utils.ImageUtils;
import td.teladoum.baobab.utils.SessionManager;
import td.teladoum.baobab.utils.TimeUtils;

public class FullScreenImageActivity extends AppCompatActivity {

    private FrameLayout rootLayout;
    private View backgroundDim;
    private ViewPager2 viewPagerImages;
    private ImageButton btnClose, btnMoreOptions;
    private TextView tvImageCounter;

    private boolean isAnimating = false;
    private static final String KEY_IS_ANIMATING = "is_animating";

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_full_screen_image);

        rootLayout = findViewById(R.id.rootLayout);
        backgroundDim = findViewById(R.id.backgroundDim);
        viewPagerImages = findViewById(R.id.viewPagerImages);
        btnClose = findViewById(R.id.btnClose);
        btnMoreOptions = findViewById(R.id.btnMoreOptions);
        tvImageCounter = findViewById(R.id.tvImageCounter);

        boolean wasAnimating =
                savedInstanceState != null
                        && savedInstanceState.getBoolean(
                                KEY_IS_ANIMATING,
                                false);

        if (wasAnimating) {
            if (rootLayout != null) {
                rootLayout.animate().cancel();
                rootLayout.setTranslationY(0f);
                rootLayout.setScaleX(1f);
                rootLayout.setScaleY(1f);
            }
            if (backgroundDim != null) {
                backgroundDim.animate().cancel();
                backgroundDim.setAlpha(1f);
            }
            if (tvImageCounter != null) {
                tvImageCounter.animate().cancel();
                tvImageCounter.setAlpha(1f);
            }
            if (btnClose != null) {
                btnClose.animate().cancel();
                btnClose.setAlpha(1f);
            }
            if (btnMoreOptions != null) {
                btnMoreOptions.animate().cancel();
                btnMoreOptions.setAlpha(1f);
            }
            isAnimating = false;
        } else {
            // Explicit initial state initialization
            if (backgroundDim != null) {
                backgroundDim.setAlpha(1f);
            }
            if (rootLayout != null) {
                rootLayout.setTranslationY(0f);
                rootLayout.setScaleX(1f);
                rootLayout.setScaleY(1f);
            }
            if (tvImageCounter != null) {
                tvImageCounter.setAlpha(1f);
            }
            if (btnClose != null) {
                btnClose.setAlpha(1f);
            }
            if (btnMoreOptions != null) {
                btnMoreOptions.setAlpha(1f);
            }
        }

        ArrayList<String> imageList =
                getIntent().getStringArrayListExtra("image_list");

        if (imageList == null || imageList.isEmpty()) {
            String singlePath = getIntent().getStringExtra("image_path");
            imageList = new ArrayList<>();
            if (singlePath != null && !singlePath.isEmpty()) {
                imageList.add(singlePath);
            }
        }

        final ArrayList<String> finalImageList = imageList;

        int startPosition =
                getIntent().getIntExtra(
                        "start_position",
                        0);

        if (!finalImageList.isEmpty()) {

            FullScreenImagePagerAdapter adapter =
                    new FullScreenImagePagerAdapter(
                            finalImageList,
                            new FullScreenImagePagerAdapter
                                    .OnVerticalSwipeListener() {

                                @Override
                                public void onVerticalDrag(
                                        float deltaY) {

                                    if (isAnimating) {
                                        return;
                                    }

                                    rootLayout.setTranslationY(deltaY);

                                    float scale =
                                            Math.max(
                                                    0.85f,
                                                    1f - Math.abs(deltaY) / 2500f);

                                    rootLayout.setScaleX(scale);
                                    rootLayout.setScaleY(scale);

                                    float alpha =
                                            1f - Math.min(
                                                    Math.abs(deltaY) / 900f,
                                                    0.85f);

                                    backgroundDim.setAlpha(alpha);
                                    tvImageCounter.setAlpha(alpha);
                                    btnClose.setAlpha(alpha);
                                    if (btnMoreOptions != null) btnMoreOptions.setAlpha(alpha);
                                }

                                @Override
                                public void onVerticalRelease(
                                        float deltaY,
                                        float velocityY) {

                                    if (isAnimating) {
                                        return;
                                    }

                                    boolean dismissByDistance;

                                    if (deltaY > 0) {
                                        dismissByDistance =
                                                deltaY > 220;
                                    } else {
                                        dismissByDistance =
                                                Math.abs(deltaY) > 420;
                                    }

                                    boolean dismissByVelocity;

                                    if (velocityY > 0) {
                                        dismissByVelocity =
                                                velocityY > 1500f;
                                    } else {
                                        dismissByVelocity =
                                                Math.abs(velocityY) > 2500f;
                                    }

                                    if (dismissByDistance
                                            || dismissByVelocity) {

                                        animateDismiss(deltaY);

                                    } else {

                                        animateRestore();
                                    }
                                }
                            });

            viewPagerImages.setAdapter(adapter);

            if (startPosition >= 0 && startPosition < finalImageList.size()) {
                viewPagerImages.setCurrentItem(
                        startPosition,
                        false);
            }

            if (finalImageList.size() <= 1) {
                tvImageCounter.setVisibility(TextView.GONE);
            } else {
                tvImageCounter.setVisibility(TextView.VISIBLE);
                tvImageCounter.setText(
                        (startPosition + 1)
                                + " / "
                                + finalImageList.size());
            }

            viewPagerImages.registerOnPageChangeCallback(
                    new ViewPager2.OnPageChangeCallback() {

                        @Override
                        public void onPageSelected(int position) {

                            super.onPageSelected(position);

                            tvImageCounter.setText(
                                    (position + 1)
                                            + " / "
                                            + finalImageList.size());
                        }
                    });
        }

        if (btnClose != null) {
            btnClose.setOnClickListener(v -> finish());
        }

        if (btnMoreOptions != null) {
            btnMoreOptions.setOnClickListener(v -> {
                int currentItem = viewPagerImages.getCurrentItem();
                String currentImagePath = (finalImageList != null && currentItem >= 0 && currentItem < finalImageList.size())
                        ? finalImageList.get(currentItem) : null;

                int postId = getIntent().getIntExtra("post_id", -1);
                SessionManager sessionManager = new SessionManager(this);
                int currentUserId = sessionManager.getUserId();
                PostRepository postRepository = new PostRepository(this);

                boolean isAuthor = false;
                Post post = null;
                if (postId != -1) {
                    List<Post> allPosts = postRepository.getAllPosts(currentUserId);
                    for (Post p : allPosts) {
                        if (p.getId() == postId) {
                            post = p;
                            break;
                        }
                    }
                }
                if (post != null && post.getUserId() == currentUserId) {
                    isAuthor = true;
                }

                java.util.List<String> optionList = new java.util.ArrayList<>();
                optionList.add("Enregistrer sur le téléphone");
                optionList.add("Partager en externe");

                if (isAuthor && postId != -1) {
                    optionList.add("Modifier la publication");
                    optionList.add("Supprimer la publication");
                } else {
                    optionList.add("Signaler la publication");
                }
                optionList.add("Annuler");

                String[] options = optionList.toArray(new String[0]);
                final Post targetPost = post;

                new androidx.appcompat.app.AlertDialog.Builder(this)
                        .setTitle("Options")
                        .setItems(options, (dialog, which) -> {
                            String selected = options[which];
                            if (selected.equals("Enregistrer sur le téléphone")) {
                                saveImageToPhone(currentImagePath);
                            } else if (selected.equals("Partager en externe")) {
                                shareImageExternally(currentImagePath);
                            } else if (selected.equals("Modifier la publication") && targetPost != null) {
                                showEditPostDialog(targetPost, postRepository);
                            } else if (selected.equals("Supprimer la publication") && postId != -1) {
                                new androidx.appcompat.app.AlertDialog.Builder(this)
                                        .setTitle("Supprimer")
                                        .setMessage("Voulez-vous vraiment supprimer cette publication ?")
                                        .setPositiveButton("Supprimer", (d, w) -> {
                                            boolean deleted = postRepository.deletePost(postId, currentUserId);
                                            if (deleted) {
                                                Toasty.success(this, "Publication supprimée", Toast.LENGTH_SHORT).show();
                                                finish();
                                            } else {
                                                Toasty.error(this, "Erreur de suppression", Toast.LENGTH_SHORT).show();
                                            }
                                        })
                                        .setNegativeButton("Annuler", null)
                                        .show();
                            } else if (selected.equals("Signaler la publication")) {
                                reportPhoto();
                            }
                        })
                        .show();
            });
        }

        // Facebook-style bottom overlay initialization
        View layoutBottomContainer = findViewById(R.id.layoutBottomContainer);
        ImageView imgAuthorAvatar = findViewById(R.id.imgAuthorAvatar);
        TextView tvAuthorName = findViewById(R.id.tvAuthorName);
        TextView tvPostTime = findViewById(R.id.tvPostTime);
        TextView tvReactionBadge = findViewById(R.id.tvReactionBadge);
        TextView tvPostCaption = findViewById(R.id.tvPostCaption);
        TextView tvPostStats = findViewById(R.id.tvPostStats);
        ImageButton ibLikeAction = findViewById(R.id.ibLikeAction);
        ImageButton ibCommentAction = findViewById(R.id.ibCommentAction);
        ImageButton ibShareAction = findViewById(R.id.ibShareAction);
        ImageButton ibSaveAction = findViewById(R.id.ibSaveAction);

        int postId = getIntent().getIntExtra("post_id", -1);
        if (postId != -1 && layoutBottomContainer != null) {
            layoutBottomContainer.setVisibility(View.VISIBLE);

            String authorName = getIntent().getStringExtra("author_name");
            String authorAvatar = getIntent().getStringExtra("author_avatar");
            String caption = getIntent().getStringExtra("caption");
            String createdAt = getIntent().getStringExtra("created_at");
            int likesCount = getIntent().getIntExtra("likes_count", 0);
            int commentsCount = getIntent().getIntExtra("comments_count", 0);
            int sharesCount = getIntent().getIntExtra("shares_count", 0);
            boolean isLiked = getIntent().getBooleanExtra("is_liked", false);

            if (tvAuthorName != null && authorName != null) tvAuthorName.setText(authorName);
            if (tvPostTime != null && createdAt != null) tvPostTime.setText(TimeUtils.getRelativeTimeText(createdAt));
            if (imgAuthorAvatar != null && authorAvatar != null && !authorAvatar.isEmpty()) {
                ImageUtils.loadProfileImage(this, authorAvatar, imgAuthorAvatar);
            }
            if (tvPostCaption != null) {
                if (caption != null && !caption.trim().isEmpty()) {
                    tvPostCaption.setVisibility(View.VISIBLE);
                    tvPostCaption.setText(caption);
                } else {
                    tvPostCaption.setVisibility(View.GONE);
                }
            }

            final int[] currentLikes = {likesCount};
            final boolean[] currentIsLiked = {isLiked};

            Runnable updateStats = () -> {
                if (tvPostStats != null) {
                    tvPostStats.setText("👍 " + currentLikes[0] + "    💬 " + commentsCount + "    ↪️ " + sharesCount);
                }
                if (ibLikeAction != null) {
                    ibLikeAction.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                            androidx.core.content.ContextCompat.getColor(this, currentIsLiked[0] ? R.color.color_green_action : R.color.color_overlay_80000000)
                    ));
                }
                if (tvReactionBadge != null) {
                    if (currentIsLiked[0]) {
                        tvReactionBadge.setVisibility(View.VISIBLE);
                        tvReactionBadge.setText("👍");
                    } else {
                        tvReactionBadge.setVisibility(View.GONE);
                    }
                }
            };
            updateStats.run();

            PostRepository postRepository = new PostRepository(this);
            SessionManager sessionManager = new SessionManager(this);

            if (ibLikeAction != null) {
                ibLikeAction.setOnClickListener(v -> {
                    boolean nowLiked = postRepository.toggleLikePost(postId, sessionManager.getUserId());
                    currentIsLiked[0] = nowLiked;
                    currentLikes[0] += nowLiked ? 1 : -1;
                    if (currentLikes[0] < 0) currentLikes[0] = 0;
                    updateStats.run();
                    Toasty.success(this, nowLiked ? R.string.toast_like_added : R.string.toast_like_removed, Toast.LENGTH_SHORT).show();
                });
            }

            if (ibCommentAction != null) {
                ibCommentAction.setOnClickListener(v -> {
                    Intent intent = new Intent(this, CommenterActivity.class);
                    intent.putExtra("post_id", postId);
                    startActivity(intent);
                });
            }

            if (ibShareAction != null) {
                ibShareAction.setOnClickListener(v -> {
                    postRepository.recordPostShare(postId, sessionManager.getUserId());
                    td.teladoum.baobab.helpers.PostShareHelper.share(
                            FullScreenImageActivity.this, postId, authorName, caption);
                });
            }

            if (ibSaveAction != null) {
                boolean isSaved = sessionManager.getSavedPostIds(sessionManager.getUserId()).contains(String.valueOf(postId));
                ibSaveAction.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                        androidx.core.content.ContextCompat.getColor(this, isSaved ? R.color.text_color_bleu : R.color.color_overlay_80000000)
                ));
                ibSaveAction.setOnClickListener(v -> {
                    boolean savedNow = postRepository.toggleSavePost(postId, sessionManager.getUserId());
                    ibSaveAction.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                            androidx.core.content.ContextCompat.getColor(this, savedNow ? R.color.text_color_bleu : R.color.color_overlay_80000000)
                    ));
                    Toasty.success(this, savedNow ? R.string.adapter_post_toast_saved : R.string.adapter_post_toast_unsaved, Toast.LENGTH_SHORT).show();
                });
            }
        } else {
            if (layoutBottomContainer != null) {
                layoutBottomContainer.setVisibility(View.GONE);
            }
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(KEY_IS_ANIMATING, isAnimating);
    }

    private void animateRestore() {
        isAnimating = true;

        if (rootLayout != null) {
            rootLayout.animate().cancel();
            rootLayout.animate()
                    .translationY(0f)
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(280)
                    .setInterpolator(
                            new android.view.animation
                                    .OvershootInterpolator(
                                            0.6f))
                    .withEndAction(() -> {
                        isAnimating = false;
                        if (rootLayout != null) {
                            rootLayout.setTranslationY(0f);
                            rootLayout.setScaleX(1f);
                            rootLayout.setScaleY(1f);
                        }
                    })
                    .start();
        }

        if (backgroundDim != null) {
            backgroundDim.animate().cancel();
            backgroundDim.animate()
                    .alpha(1f)
                    .setDuration(280)
                    .withEndAction(() -> {
                        if (backgroundDim != null) {
                            backgroundDim.setAlpha(1f);
                        }
                    })
                    .start();
        }

        if (tvImageCounter != null) {
            tvImageCounter.animate().cancel();
            tvImageCounter.animate()
                    .alpha(1f)
                    .setDuration(280)
                    .start();
        }

        if (btnClose != null) {
            btnClose.animate().cancel();
            btnClose.animate()
                    .alpha(1f)
                    .setDuration(280)
                    .start();
        }

        if (btnMoreOptions != null) {
            btnMoreOptions.animate().cancel();
            btnMoreOptions.animate()
                    .alpha(1f)
                    .setDuration(280)
                    .start();
        }
    }

    private void animateDismiss(float deltaY) {
        isAnimating = true;

        if (rootLayout != null) {
            rootLayout.animate().cancel();
        }
        if (backgroundDim != null) {
            backgroundDim.animate().cancel();
        }

        if (rootLayout != null) {
            rootLayout.animate()
                    .translationY(
                            deltaY > 0
                                    ? rootLayout.getHeight()
                                    : -rootLayout.getHeight())
                    .scaleX(0.85f)
                    .scaleY(0.85f)
                    .setDuration(180)
                    .withEndAction(() -> {
                        isAnimating = false;
                        finish();
                    })
                    .start();
        } else {
            finish();
        }

        if (backgroundDim != null) {
            backgroundDim.animate()
                    .alpha(0f)
                    .setDuration(180)
                    .start();
        }
    }

    private void showEditPostDialog(Post post, PostRepository postRepository) {
        if (post == null) return;
        android.widget.EditText input = new android.widget.EditText(this);
        input.setText(post.getContent() != null ? post.getContent() : "");
        input.setHint("Modifier le texte...");
        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        input.setPadding(pad, pad, pad, pad);

        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Modifier la publication")
                .setView(input)
                .setPositiveButton("Enregistrer", (dialog, which) -> {
                    String newText = input.getText().toString().trim();
                    SessionManager sm = new SessionManager(this);
                    boolean updated = postRepository.updatePost(post.getId(), sm.getUserId(), newText, post.getImagePath());
                    if (updated) {
                        Toasty.success(this, "Publication modifiée !", Toast.LENGTH_SHORT).show();
                        post.setContent(newText);
                        TextView tvPostCaption = findViewById(R.id.tvPostCaption);
                        if (tvPostCaption != null) {
                            if (!newText.isEmpty()) {
                                tvPostCaption.setVisibility(View.VISIBLE);
                                tvPostCaption.setText(newText);
                            } else {
                                tvPostCaption.setVisibility(View.GONE);
                            }
                        }
                    } else {
                        Toasty.error(this, "Erreur de modification", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Annuler", null)
                .show();
    }

    private void saveImageToPhone(String imagePath) {
        if (imagePath == null) return;
        try {
            ImageUtils.downloadImageToGallery(this, imagePath);
        } catch (Exception e) {
            Toasty.error(this, "Erreur: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void shareImageExternally(String imagePath) {
        if (imagePath == null) return;
        try {
            android.net.Uri uri;
            if (imagePath.startsWith("http://") || imagePath.startsWith("https://")) {
                uri = android.net.Uri.parse(imagePath);
            } else {
                File file = new File(imagePath);
                if (file.exists()) {
                    uri = androidx.core.content.FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", file);
                } else {
                    uri = android.net.Uri.parse(imagePath);
                }
            }
            Intent shareIntent = new Intent(Intent.ACTION_SEND);
            shareIntent.setType("image/*");
            shareIntent.putExtra(Intent.EXTRA_STREAM, uri);
            shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(shareIntent, "Partager la photo"));
        } catch (Exception e) {
            Toasty.error(this, "Erreur de partage: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void reportPhoto() {
        Toasty.success(this, "Photo signalée. Merci pour votre retour.", Toast.LENGTH_SHORT).show();
    }

    @Override
    public void finish() {
        super.finish();

        overridePendingTransition(
                android.R.anim.fade_in,
                android.R.anim.fade_out);
    }
}
