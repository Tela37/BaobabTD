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

import java.util.ArrayList;

import es.dmoral.toasty.Toasty;
import td.teladoum.baobab.R;
import td.teladoum.baobab.adapters.FullScreenImagePagerAdapter;
import td.teladoum.baobab.repositories.PostRepository;
import td.teladoum.baobab.utils.ImageUtils;
import td.teladoum.baobab.utils.SessionManager;
import td.teladoum.baobab.utils.TimeUtils;

public class FullScreenImageActivity extends AppCompatActivity {

    private FrameLayout rootLayout;
    private View backgroundDim;
    private ViewPager2 viewPagerImages;
    private ImageButton btnClose;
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

    @Override
    public void finish() {
        super.finish();

        overridePendingTransition(
                android.R.anim.fade_in,
                android.R.anim.fade_out);
    }
}
