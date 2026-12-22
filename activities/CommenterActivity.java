package td.teladoum.baobab.activities;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;

import es.dmoral.toasty.Toasty;
import td.teladoum.baobab.R;
import td.teladoum.baobab.adapters.CommentScreenAdapter;
import td.teladoum.baobab.models.Comment;
import td.teladoum.baobab.models.LoadMoreCommentsItem;
import td.teladoum.baobab.models.LoadMoreRepliesItem;
import td.teladoum.baobab.models.Post;
import td.teladoum.baobab.utils.CommentDraftManager;
import td.teladoum.baobab.utils.ImageUtils;
import td.teladoum.baobab.utils.SessionManager;
import td.teladoum.baobab.viewmodels.CommentViewModel;

/**
 * Activité refondue d'affichage et d'ajout de commentaires (Architecture MVVM + Threads Facebook + Brouillons persistants).
 */
public class CommenterActivity extends AppCompatActivity {

    private CommentViewModel commentViewModel;
    private CommentDraftManager commentDraftManager;
    private SessionManager sessionManager;

    private RecyclerView rvCommentScreen;
    private CommentScreenAdapter commentScreenAdapter;

    private LinearLayout layoutReplyingTo;
    private TextView tvReplyingToUser;
    private ImageButton ibCancelReply;

    private EditText etCommentInput;
    private ImageButton btnSendComment, ibAttachImage;
    private View layoutCommentImagePreview;
    private android.widget.ImageView imgCommentImagePreview;
    private ImageButton ibCancelCommentImage;
    private Uri selectedCommentImageUri = null;

    private int postId;
    private int currentUserId;

    private Comment replyingToComment;
    private Integer replyingToCommentId;

    private final ActivityResultLauncher<Intent> commentGalleryLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    Uri uri = result.getData().getData();
                    if (uri != null) {
                        selectedCommentImageUri = uri;
                        if (layoutCommentImagePreview != null) layoutCommentImagePreview.setVisibility(View.VISIBLE);
                        if (imgCommentImagePreview != null) {
                            ImageUtils.loadFullImage(this, uri.toString(), imgCommentImagePreview);
                        }
                        Toasty.info(this, getString(R.string.comment_image_attached_toast), Toasty.LENGTH_SHORT).show();
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_commenter);

        td.teladoum.baobab.utils.WindowUtils.setupEdgeToEdge(this);

        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (controller != null) {
            controller.setAppearanceLightStatusBars(true);
            controller.setAppearanceLightNavigationBars(true);
        }

        Toolbar toolbar = findViewById(R.id.toolbarCommenter);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            toolbar.setNavigationOnClickListener(v -> finish());
        }

        postId = getIntent().getIntExtra("post_id", -1);
        int commentId = getIntent().getIntExtra("comment_id", -1);
        if (postId == -1 && commentId == -1) {
            finish();
            return;
        }

        sessionManager = new SessionManager(this);
        currentUserId = sessionManager.getUserId();
        commentDraftManager = new CommentDraftManager(this);

        initViews();
        setupRecyclerView();
        setupViewModel();

        restoreDrafts();
    }

    private void initViews() {
        rvCommentScreen = findViewById(R.id.rvCommentScreen);
        layoutReplyingTo = findViewById(R.id.layoutReplyingTo);
        tvReplyingToUser = findViewById(R.id.tvReplyingToUser);
        ibCancelReply = findViewById(R.id.ibCancelReply);
        etCommentInput = findViewById(R.id.etCommentInput);
        btnSendComment = findViewById(R.id.btnSendComment);
        ibAttachImage = findViewById(R.id.ibAttachImage);
        layoutCommentImagePreview = findViewById(R.id.layoutCommentImagePreview);
        imgCommentImagePreview = findViewById(R.id.imgCommentImagePreview);
        ibCancelCommentImage = findViewById(R.id.ibCancelCommentImage);

        ibCancelReply.setOnClickListener(v -> cancelReplyMode());

        ibAttachImage.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_PICK);
            intent.setType("image/*");
            commentGalleryLauncher.launch(intent);
        });

        ibCancelCommentImage.setOnClickListener(v -> {
            selectedCommentImageUri = null;
            if (layoutCommentImagePreview != null) layoutCommentImagePreview.setVisibility(View.GONE);
        });

        btnSendComment.setOnClickListener(v -> submitComment());
    }

    private void setupRecyclerView() {
        commentScreenAdapter = new CommentScreenAdapter(currentUserId, new CommentScreenAdapter.OnCommentScreenListener() {
            @Override
            public void onLikePost(Post post) {
                if (post != null) {
                    commentViewModel.toggleLikePost(post.getId(), currentUserId);
                }
            }

            @Override
            public void onSharePost(Post post) {
                sharePost();
            }

            @Override
            public void onCommentPost(Post post) {
                if (etCommentInput != null) {
                    etCommentInput.requestFocus();
                    android.view.inputmethod.InputMethodManager imm = (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
                    if (imm != null) {
                        imm.showSoftInput(etCommentInput, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
                    }
                }
            }

            @Override
            public void onReportPost(Post post) {
                new androidx.appcompat.app.AlertDialog.Builder(CommenterActivity.this)
                        .setTitle(R.string.btn_report_action)
                        .setMessage("Voulez-vous signaler cette publication ?")
                        .setPositiveButton("Signaler", (dialog, which) -> {
                            commentViewModel.reportPost(postId, currentUserId, "Contenu inapproprié", () -> {
                                Toasty.success(CommenterActivity.this, "Publication signalée", Toasty.LENGTH_SHORT).show();
                            }, () -> {
                                Toasty.error(CommenterActivity.this, "Erreur lors du signalement", Toasty.LENGTH_SHORT).show();
                            });
                        })
                        .setNegativeButton("Annuler", null)
                        .show();
            }

            @Override
            public void onLikeComment(Comment comment) {
                if (comment != null) {
                    commentViewModel.toggleLike(comment.getId(), currentUserId, postId);
                }
            }

            @Override
            public void onReactionClick(Comment comment, String reactionType) {
                if (comment != null) {
                    commentViewModel.setCommentReaction(comment.getId(), currentUserId, postId, reactionType);
                }
            }

            @Override
            public void onReplyComment(Comment comment) {
                startReply(comment);
            }

            @Override
            public void onEditComment(Comment comment) {
                if (comment == null || comment.isDeleted()) return;
                EditText input = new EditText(CommenterActivity.this);
                input.setText(comment.getContent());
                input.setSelection(input.getText().length());

                new androidx.appcompat.app.AlertDialog.Builder(CommenterActivity.this)
                        .setTitle("Modifier le commentaire")
                        .setView(input)
                        .setPositiveButton("Modifier", (dialog, which) -> {
                            String newContent = input.getText().toString().trim();
                            if (!newContent.isEmpty()) {
                                commentViewModel.editComment(comment.getId(), postId, currentUserId, newContent, () -> {
                                    Toasty.success(CommenterActivity.this, "Commentaire modifié", Toasty.LENGTH_SHORT).show();
                                }, () -> {
                                    Toasty.error(CommenterActivity.this, "Erreur lors de la modification", Toasty.LENGTH_SHORT).show();
                                });
                            }
                        })
                        .setNegativeButton("Annuler", null)
                        .show();
            }

            @Override
            public void onReportComment(Comment comment) {
                if (comment == null) return;
                new androidx.appcompat.app.AlertDialog.Builder(CommenterActivity.this)
                        .setTitle("Signaler le commentaire")
                        .setMessage("Voulez-vous signaler ce commentaire ?")
                        .setPositiveButton("Signaler", (dialog, which) -> {
                            commentViewModel.reportComment(comment.getId(), currentUserId, postId, () -> {
                                Toasty.success(CommenterActivity.this, "Commentaire signalé", Toasty.LENGTH_SHORT).show();
                            }, () -> {
                                Toasty.error(CommenterActivity.this, "Erreur", Toasty.LENGTH_SHORT).show();
                            });
                        })
                        .setNegativeButton("Annuler", null)
                        .show();
            }

            @Override
            public void onUserClick(int userId) {
                Intent intent = new Intent(CommenterActivity.this, UserPageActivity.class);
                intent.putExtra("user_id", userId);
                startActivity(intent);
            }

            @Override
            public void onImageClick(ArrayList<String> imageList, int initialIndex) {
                if (imageList != null && !imageList.isEmpty()) {
                    Intent intent = new Intent(CommenterActivity.this, FullScreenImageActivity.class);
                    intent.putStringArrayListExtra("image_list", imageList);
                    intent.putExtra("initial_index", initialIndex);
                    startActivity(intent);
                }
            }

            @Override
            public void onLoadMoreReplies(LoadMoreRepliesItem item) {
             
                if (item == null || commentViewModel == null) {
                    return;
                }
             
                // Identifiant du commentaire dont on veut afficher
                // ou masquer les réponses.
                int parentCommentId = item.getParentCommentId();
             
                if (parentCommentId <= 0) {
                    return;
                }
             
                // Ouvrir ou fermer les réponses du commentaire.
                commentViewModel.toggleReplies(
                        parentCommentId,
                        currentUserId
                );
            }

            @Override
            public void onLoadMoreComments(LoadMoreCommentsItem item) {
             
                if (item == null || commentViewModel == null) {
                    return;
                }
             
                commentViewModel.loadMoreComments();
            }
        });

        rvCommentScreen.setLayoutManager(new LinearLayoutManager(this));
        rvCommentScreen.setAdapter(commentScreenAdapter);
    }

    private void setupViewModel() {
        commentViewModel = new ViewModelProvider(this).get(CommentViewModel.class);

        commentViewModel.getPostLiveData().observe(this, post -> {
            if (post != null) {
                commentScreenAdapter.setPost(post);
            }
        });

        commentViewModel.getCommentScreenItemsLiveData().observe(this, screenItems -> {
            commentScreenAdapter.updateItems(screenItems);
        });

        commentViewModel.loadPost(postId);
        commentViewModel.loadComments(postId, currentUserId);
        commentViewModel.listenToCloudComments(postId, 0);
    }

    private void startReply(Comment comment) {
        if (comment == null || comment.isDeleted()) return;
        replyingToComment = comment;
        replyingToCommentId = comment.getId();
        if (layoutReplyingTo != null) layoutReplyingTo.setVisibility(View.VISIBLE);
        if (tvReplyingToUser != null) {
            String author = comment.getAuthorName() != null ? comment.getAuthorName() : "Utilisateur";
            tvReplyingToUser.setText("↩ Réponse à " + author + " : " + comment.getContent());
        }
        commentDraftManager.saveReplyDraft(postId, etCommentInput.getText().toString(), replyingToCommentId);
        etCommentInput.requestFocus();
    }

    private void cancelReplyMode() {
        replyingToComment = null;
        replyingToCommentId = null;
        if (layoutReplyingTo != null) layoutReplyingTo.setVisibility(View.GONE);
        commentDraftManager.saveReplyDraft(postId, etCommentInput.getText().toString(), null);
    }

    private void submitComment() {
        String content = etCommentInput.getText().toString().trim();
        if (content.isEmpty() && selectedCommentImageUri == null) {
            Toasty.warning(this, getString(R.string.toast_enter_comment), Toasty.LENGTH_SHORT).show();
            return;
        }

        commentViewModel.submitComment(postId, currentUserId, content, selectedCommentImageUri, replyingToCommentId, () -> {
            etCommentInput.setText("");
            selectedCommentImageUri = null;
            if (layoutCommentImagePreview != null) layoutCommentImagePreview.setVisibility(View.GONE);
            cancelReplyMode();
            commentDraftManager.clearDrafts(postId);
            Toasty.success(this, getString(R.string.toast_comment_added), Toasty.LENGTH_SHORT).show();
            if (rvCommentScreen != null) rvCommentScreen.scrollToPosition(0);
        }, () -> {
            Toasty.error(this, getString(R.string.toast_comment_add_error), Toasty.LENGTH_SHORT).show();
        });
    }

    private void restoreDrafts() {
        String draft = commentDraftManager.getCommentDraft(postId);
        if (draft != null && !draft.isEmpty()) {
            etCommentInput.setText(draft);
            etCommentInput.setSelection(draft.length());
        }
        String replyDraft = commentDraftManager.getReplyDraft(postId);
        int replyId = commentDraftManager.getReplyingToCommentId(postId);
        if (replyId > 0) {
            replyingToCommentId = replyId;
            if (layoutReplyingTo != null) layoutReplyingTo.setVisibility(View.VISIBLE);
            if (replyDraft != null && !replyDraft.isEmpty()) {
                etCommentInput.setText(replyDraft);
                etCommentInput.setSelection(replyDraft.length());
            }
        }
    }

    private void saveDrafts() {
        if (etCommentInput != null) {
            String text = etCommentInput.getText().toString();
            if (replyingToCommentId != null && replyingToCommentId > 0) {
                commentDraftManager.saveReplyDraft(postId, text, replyingToCommentId);
            } else {
                commentDraftManager.saveCommentDraft(postId, text);
            }
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        saveDrafts();
    }

    private void sharePost() {
        Post post = commentViewModel.getPostLiveData().getValue();
        if (post == null) return;

        td.teladoum.baobab.helpers.PostShareHelper.share(this, post);
    }
}
