package td.teladoum.baobab.activities;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.ContextCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.canhub.cropper.CropImageContract;
import com.canhub.cropper.CropImageContractOptions;
import com.canhub.cropper.CropImageOptions;
import com.canhub.cropper.CropImageView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import es.dmoral.toasty.Toasty;
import td.teladoum.baobab.R;
import td.teladoum.baobab.adapters.PostAdapter;
import td.teladoum.baobab.adapters.UserPhotosAdapter;
import td.teladoum.baobab.adapters.UserVideosAdapter;
import td.teladoum.baobab.helpers.DialogUtils;
import td.teladoum.baobab.models.Post;
import td.teladoum.baobab.models.Story;
import td.teladoum.baobab.models.User;
import td.teladoum.baobab.models.UserStoryGroup;
import td.teladoum.baobab.repositories.ConversationRepository;
import td.teladoum.baobab.repositories.FriendRepository;
import td.teladoum.baobab.repositories.PostRepository;
import td.teladoum.baobab.repositories.StoryRepository;
import td.teladoum.baobab.repositories.UserRepository;
import td.teladoum.baobab.utils.ImageUtils;
import td.teladoum.baobab.utils.SessionManager;

/**
 * Activité de page de profil d'un utilisateur (Style Facebook complet).
 * Affiche la photo de couverture, l'avatar avec cadran story & indicateur de présence,
 * nom, bio, statistiques d'amis et publications, boutons Message et Ajouter,
 * ainsi que les informations de profil avec gestion de la confidentialité.
 */
public class UserPageActivity extends AppCompatActivity {

    private ImageView imgUser2Cover, imgProfileUserAvatar;
    private View viewStoryRing;
    private TextView tvUser2LastSeen, tvProfileUserName, tvUser2Badge, tvUser2Bio, tvUser2StatsSummary;
    private View cardQuickInfo;
    private TextView tvUser2Location, tvUser2Profession, tvUser2Dob, tvUser2Phone;
    private Button btnUser2AddFriend, btnUser2Message;

    private EditText etPostContent;
    private View layoutSelectedImage;
    private ImageView imgSelectedPostImage;
    private ImageButton btnRemoveSelectedImage;
    private ImageButton ibAttachImage;
    private Button btnPublishPost;
    private RecyclerView rvUserPosts;

    private UserRepository userRepository;
    private PostRepository postRepository;
    private td.teladoum.baobab.viewmodels.ProfileViewModel profileViewModel;
    private FriendRepository friendRepository;
    private StoryRepository storyRepository;
    private ConversationRepository conversationRepository;

    private int targetUserId = -1;
    private int currentUserId;
    private String savedPostImagePath;

    private PostAdapter postAdapter;
    private TextView tvUserPagePhoto;
    private final List<Post> userPostsList = new ArrayList<>();
    private AlertDialog activeImageDialog;
    private AlertDialog activeVideoDialog;
    private AlertDialog activeStoryDialog;
    private android.os.Handler storyTimerHandler;
    private Runnable storyTimerRunnable;

    private final ActivityResultLauncher<CropImageContractOptions> imagePickerLauncher =
            registerForActivityResult(new CropImageContract(), (CropImageView.CropResult result) -> {
                if (result.isSuccessful()) {
                    Uri uri = result.getUriContent();
                    if (uri != null) {
                        savedPostImagePath = ImageUtils.saveImageToInternalStorage(this, uri);
                        if (savedPostImagePath != null) {
                            imgSelectedPostImage.setImageURI(uri);
                            layoutSelectedImage.setVisibility(View.VISIBLE);
                        } else {
                            Toasty.error(this, getString(R.string.user_page_image_load_error), Toasty.LENGTH_SHORT).show();
                        }
                    }
                }
            });

    private final ActivityResultLauncher<Intent> directGalleryLauncher =
            registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    Uri uri = result.getData().getData();
                    if (uri != null) {
                        CropImageOptions options = ImageUtils.getDefaultCropImageOptions();
                        options.activityTitle = getString(R.string.crop_image_title);
                        imagePickerLauncher.launch(new CropImageContractOptions(uri, options));
                    }
                }
            });

    /**
     * Point d'entrée de la page de profil détaillée style Facebook : couverture,
     * avatar, publications et stories de l'utilisateur.
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        //   androidx.activity.EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_user_page);

        td.teladoum.baobab.utils.WindowUtils.setupEdgeToEdge(this);

        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (controller != null) {
            controller.setAppearanceLightStatusBars(true);
            controller.setAppearanceLightNavigationBars(true);
        }

        Toolbar toolbar = findViewById(R.id.toolbarUser2Page);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        userRepository = new UserRepository(this);
        postRepository = new PostRepository(this);
        friendRepository = new FriendRepository(this);
        storyRepository = new StoryRepository(this);
        conversationRepository = new ConversationRepository(this);
        SessionManager sessionManager = new SessionManager(this);
        currentUserId = sessionManager.getUserId();

        targetUserId = getIntent().getIntExtra("user_id", -1);
        if (targetUserId == currentUserId && targetUserId != -1) {
            startActivity(new Intent(this, PersonnellePageActivity.class));
            finish();
            return;
        }

        String targetName = getIntent().getStringExtra("user_name");
        String targetImg = getIntent().getStringExtra("user_profile_image");

        if (targetUserId == -1) {
            String targetEmail = getIntent().getStringExtra("user_email");
            if (targetEmail != null && !targetEmail.isEmpty()) {
                User u = userRepository.getUserByEmail(targetEmail);
                if (u != null) targetUserId = u.getId();
            }
        }

        initViews();
        setupRecyclerView();

        profileViewModel = new androidx.lifecycle.ViewModelProvider(this).get(td.teladoum.baobab.viewmodels.ProfileViewModel.class);
        profileViewModel.getUserLiveData().observe(this, user -> {
            if (user != null) {
                loadUserInfo(user.getName(), user.getProfileImage());
            } else {
                loadUserInfo(targetName, targetImg);
            }
        });
        profileViewModel.getUserPostsLiveData().observe(this, posts -> {
            if (posts != null) {
                userPostsList.clear();
                userPostsList.addAll(posts);
                Collections.sort(userPostsList, (p1, p2) -> Boolean.compare(p2.isPinned(), p1.isPinned()));
                postAdapter.notifyDataSetChanged();
            }
        });

        if (targetUserId != -1) {
            profileViewModel.loadUserProfile(targetUserId, currentUserId);
        } else {
            loadUserInfo(targetName, targetImg);
            loadUserPosts();
        }

        userRepository.syncAllUsersFromCloud(() -> {
            if (profileViewModel != null && targetUserId != -1) {
                profileViewModel.loadUserProfile(targetUserId, currentUserId);
            } else {
                loadUserInfo(targetName, targetImg);
            }
        });

        btnPublishPost.setOnClickListener(v -> publishPostOnProfile());
        ibAttachImage.setOnClickListener(v -> launchImageCropper());
        btnRemoveSelectedImage.setOnClickListener(v -> {
            savedPostImagePath = null;
            layoutSelectedImage.setVisibility(View.GONE);
        });

        imgProfileUserAvatar.setOnClickListener(v -> {
            List<UserStoryGroup> groups = storyRepository.getGroupedRecentStories(currentUserId);
            UserStoryGroup targetGroup = null;
            for (UserStoryGroup g : groups) {
                if (g.getUserId() == targetUserId) {
                    targetGroup = g;
                    break;
                }
            }
            if (targetGroup != null && !targetGroup.getStories().isEmpty()) {
                showStoryGroupViewerDialog(targetGroup);
            } else {
                User user = userRepository.getUserById(targetUserId);
                String imgPath = user != null ? user.getProfileImage() : targetImg;
                if (imgPath != null && !imgPath.isEmpty()) {
                    showImagePreviewDialog(imgPath);
                }
            }
        });

        tvProfileUserName.setOnClickListener(v -> openUser2Activity());
        if (tvUserPagePhoto != null) {
            tvUserPagePhoto.setOnClickListener(v -> showUserPhotosDialog());
        }
        TextView tabReelsUser = findViewById(R.id.tabReelsUser);
        if (tabReelsUser != null) {
            tabReelsUser.setOnClickListener(v -> showUserVideosDialog());
        }
    }

    /**
     * Initialise et lie les vues graphiques de la page de profil
     * (couverture, avatar, bio, statistiques, zone de publication).
     */
    private void initViews() {
        imgUser2Cover = findViewById(R.id.imgUser2Cover);
        imgProfileUserAvatar = findViewById(R.id.imgProfileUserAvatar);
        viewStoryRing = findViewById(R.id.viewStoryRing);
        tvUser2LastSeen = findViewById(R.id.tvUser2LastSeen);
        tvProfileUserName = findViewById(R.id.tvProfileUserName);
        tvUser2Badge = findViewById(R.id.tvUser2Badge);
        tvUser2Bio = findViewById(R.id.tvUser2Bio);
        tvUser2StatsSummary = findViewById(R.id.tvUser2StatsSummary);
        cardQuickInfo = findViewById(R.id.cardQuickInfo);
        tvUser2Location = findViewById(R.id.tvUser2Location);
        tvUser2Profession = findViewById(R.id.tvUser2Profession);
        tvUser2Dob = findViewById(R.id.tvUser2Dob);
        tvUser2Phone = findViewById(R.id.tvUser2Phone);
        btnUser2AddFriend = findViewById(R.id.btnUser2AddFriend);
        btnUser2Message = findViewById(R.id.btnUser2Message);

        etPostContent = findViewById(R.id.etPostContent);
        layoutSelectedImage = findViewById(R.id.layoutSelectedImage);
        imgSelectedPostImage = findViewById(R.id.imgSelectedPostImage);
        btnRemoveSelectedImage = findViewById(R.id.btnRemoveSelectedImage);
        ibAttachImage = findViewById(R.id.ibAttachImage);
        btnPublishPost = findViewById(R.id.btnPublishPost);
        rvUserPosts = findViewById(R.id.rvUserPosts);
        tvUserPagePhoto = findViewById(R.id.user_page_photo);
    }

    /**
     * Configure le RecyclerView pour afficher les publications de l'utilisateur.
     */
    private void setupRecyclerView() {
        rvUserPosts.setLayoutManager(new LinearLayoutManager(this));
        rvUserPosts.setHasFixedSize(true);
        postAdapter = new PostAdapter(userPostsList, currentUserId, new PostAdapter.OnPostClickListener() {
            @Override
            public void onLikeClick(Post post) {
                postRepository.toggleLikePost(post.getId(), currentUserId);
                loadUserPosts();
            }

            @Override
            public void onReactionClick(Post post, String reactionType) {
                postRepository.setPostReaction(post.getId(), currentUserId, reactionType);
                loadUserPosts();
            }

            @Override
            public void onCommentClick(Post post) {
                Intent intent = new Intent(UserPageActivity.this, CommenterActivity.class);
                intent.putExtra("post_id", post.getId());
                startActivity(intent);
            }

            @Override
            public void onShareClick(Post post) {
                postRepository.recordPostShare(post.getId(), currentUserId);
                Intent shareIntent = new Intent(Intent.ACTION_SEND);
                shareIntent.setType("text/plain");
                shareIntent.putExtra(Intent.EXTRA_TEXT, getString(R.string.user_page_share_post_format, post.getAuthorName(), post.getContent() != null ? post.getContent() : ""));
                startActivity(Intent.createChooser(shareIntent, "Partager via"));
                loadUserPosts();
            }

            @Override
            public void onReportClick(Post post) {
                final EditText etReason = new EditText(UserPageActivity.this);
                etReason.setHint("Raison du signalement (ex: contenu inadapté)");
                new AlertDialog.Builder(UserPageActivity.this)
                        .setTitle(getString(R.string.dialog_title_report_publication_moderators))
                        .setMessage(getString(R.string.dialog_msg_report_publication_moderators))
                        .setView(etReason)
                        .setPositiveButton("Signaler", (dialog, which) -> {
                            String reason = etReason.getText().toString().trim();
                            boolean reported = postRepository.reportPost(post.getId(), currentUserId, reason);
                            if (reported) {
                                Toasty.success(UserPageActivity.this, "Publication signalée aux modérateurs", Toasty.LENGTH_SHORT).show();
                            } else {
                                Toasty.error(UserPageActivity.this, "Erreur lors du signalement", Toasty.LENGTH_SHORT).show();
                            }
                        })
                        .setNegativeButton("Annuler", null)
                        .show();
            }

            @Override
            public void onEditClick(Post post) {
            }

            @Override
            public void onDeleteClick(Post post) {
                if (post.getUserId() == currentUserId || targetUserId == currentUserId) {
                    postRepository.deletePost(post.getId(), currentUserId);
                    loadUserPosts();
                }
            }

            @Override
            public void onImageClick(String imagePath) {
                showImagePreviewDialog(imagePath);
            }

            @Override
            public void onImageClick(Post post) {
                showImagePreviewDialog(post);
            }

            @Override
            public void onVideoClick(String videoPath) {
                showVideoPlayerDialog(videoPath);
            }
        });
        rvUserPosts.setAdapter(postAdapter);
    }

    /**
     * Charge les informations et l'état de la relation avec l'utilisateur cible.
     */
    private void loadUserInfo(String fallbackName, String fallbackImg) {
        User user = userRepository.getUserById(targetUserId);
        String name = (user != null && user.getName() != null && !user.getName().trim().isEmpty()) ? user.getName() : fallbackName;
        String imgPath = (user != null && user.getProfileImage() != null && !user.getProfileImage().trim().isEmpty()) ? user.getProfileImage() : fallbackImg;
        String coverPath = (user != null && user.getCoverImage() != null && !user.getCoverImage().trim().isEmpty()) ? user.getCoverImage() : null;

        tvProfileUserName.setText(name != null && !name.trim().isEmpty() ? name : "Utilisateur");
        if (imgPath != null && !imgPath.trim().isEmpty()) {
            ImageUtils.loadProfileImage(this, imgPath, imgProfileUserAvatar);
        } else {
            imgProfileUserAvatar.setImageResource(R.drawable.ic_profile);
        }

        if (imgUser2Cover != null) {
            if (coverPath != null && !coverPath.trim().isEmpty()) {
                ImageUtils.loadStoryImage(this, coverPath, imgUser2Cover);
            } else {
                imgUser2Cover.setImageResource(R.drawable.ic_profile);
            }
            imgUser2Cover.setOnClickListener(v -> {
                User u = userRepository.getUserById(targetUserId);
                String cover = (u != null && u.getCoverImage() != null && !u.getCoverImage().trim().isEmpty()) ? u.getCoverImage() : null;
                if (cover != null && !cover.trim().isEmpty()) {
                    showImagePreviewDialog(cover);
                }
            });
        }

        if (imgProfileUserAvatar != null) {
            imgProfileUserAvatar.setOnClickListener(v -> {
                User u = userRepository.getUserById(targetUserId);
                String img = (u != null && u.getProfileImage() != null && !u.getProfileImage().trim().isEmpty()) ? u.getProfileImage() : fallbackImg;
                if (img != null && !img.trim().isEmpty()) {
                    showImagePreviewDialog(img);
                }
            });
        }

        // Verified badge
        if (tvUser2Badge != null) {
            tvUser2Badge.setVisibility(user != null && user.isVerified() ? View.VISIBLE : View.GONE);
        }

        // Bio
        if (tvUser2Bio != null) {
            String bio = user != null && user.getBio() != null && !user.getBio().trim().isEmpty() ? user.getBio() : "Membre de BaobabTD";
            tvUser2Bio.setText(bio);
        }

        // Stats (Friends & Posts)
        int friendsCount = friendRepository != null ? friendRepository.getFriendsList(targetUserId, null).size() : 0;
        int postsCount = userPostsList.size();
        if (tvUser2StatsSummary != null) {
            tvUser2StatsSummary.setText(getString(R.string.user_stats_summary_format, friendsCount, postsCount));
        }

        // Last seen / Active status (e.g. "4 heures" or online)
        if (tvUser2LastSeen != null) {
            if (user != null) {
                if (user.isOnline()) {
                    tvUser2LastSeen.setText(R.string.status_online);
                } else {
                    tvUser2LastSeen.setText(formatLastSeenTime(user.getLastSeen()));
                }
            } else {
                tvUser2LastSeen.setText(R.string.offline);
            }
        }

        // Story ring
        if (viewStoryRing != null) {
            List<Story> stories = storyRepository.getRecentStories();
            boolean hasStory = false;
            for (Story s : stories) {
                if (s.getUserId() == targetUserId && storyRepository.canViewStory(currentUserId, targetUserId, s)) {
                    hasStory = true;
                    break;
                }
            }
            viewStoryRing.setVisibility(hasStory ? View.VISIBLE : View.GONE);
        }

        // Quick info / En un coup d'œil with Privacy checks
        boolean isPrivate = user != null && user.isPrivateProfile();
        if (cardQuickInfo != null) {
            cardQuickInfo.setVisibility(isPrivate ? View.GONE : View.VISIBLE);
        }

        if (user != null) {
            if (tvUser2Location != null) {
                if (user.isHideLocation() || isPrivate) {
                    tvUser2Location.setVisibility(View.GONE);
                } else {
                    tvUser2Location.setVisibility(View.VISIBLE);
                    String loc = user.getDisplayLocation(currentUserId);
                    tvUser2Location.setText(getString(R.string.lives_in_format, (loc != null && !loc.isEmpty() ? loc : "Non renseigné")));
                }
            }

            if (tvUser2Profession != null) {
                if (user.getProfession() == null || user.getProfession().trim().isEmpty() || isPrivate) {
                    tvUser2Profession.setVisibility(View.GONE);
                } else {
                    tvUser2Profession.setVisibility(View.VISIBLE);
                    tvUser2Profession.setText(getString(R.string.profession_format, user.getProfession()));
                }
            }

            if (tvUser2Dob != null) {
                if (user.isHideDob() || isPrivate || user.getDob() == null || user.getDob().trim().isEmpty()) {
                    tvUser2Dob.setVisibility(View.GONE);
                } else {
                    tvUser2Dob.setVisibility(View.VISIBLE);
                    tvUser2Dob.setText(getString(R.string.born_date_format, user.getDob()));
                }
            }

            if (tvUser2Phone != null) {
                if (user.isHideEmail() || isPrivate || user.getPhone() == null || user.getPhone().trim().isEmpty()) {
                    tvUser2Phone.setVisibility(View.GONE);
                } else {
                    tvUser2Phone.setVisibility(View.VISIBLE);
                    tvUser2Phone.setText(getString(R.string.phone_format, user.getPhone()));
                }
            }
        }

        setupActionButtons(name, imgPath);
    }

    private String formatLastSeenTime(String lastSeenStr) {
        if (lastSeenStr == null || lastSeenStr.trim().isEmpty()) {
            return getString(R.string.status_offline);
        }
        try {
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault());
            Date date = sdf.parse(lastSeenStr);
            if (date == null) return getString(R.string.status_offline);
            long diff = System.currentTimeMillis() - date.getTime();
            long hours = diff / (3600 * 1000L);
            if (hours < 1) {
                long minutes = diff / (60 * 1000L);
                return "Il y a " + Math.max(1, minutes) + " min";
            } else if (hours < 24) {
                return "Il y a " + hours + " heure" + (hours > 1 ? "s" : "");
            } else {
                long days = hours / 24;
                return "Il y a " + days + " jour" + (days > 1 ? "s" : "");
            }
        } catch (Exception e) {
            return getString(R.string.status_offline);
        }
    }

    /**
     * Configure les boutons d'action (Ajouter un ami, Envoyer un message) sur la page de profil.
     */
    private void setupActionButtons(String name, String img) {
        if (targetUserId == currentUserId || targetUserId == -1) {
            if (btnUser2AddFriend != null) btnUser2AddFriend.setVisibility(View.GONE);
            if (btnUser2Message != null) btnUser2Message.setVisibility(View.GONE);
            return;
        }

        if (btnUser2AddFriend != null) {
            btnUser2AddFriend.setVisibility(View.VISIBLE);
            FriendRepository.FriendRequestItem incomingReq = friendRepository.getIncomingRequestFromUser(currentUserId, targetUserId);
            boolean isFriendsList = friendRepository.getFriendsList(currentUserId, null)
                    .stream().anyMatch(usr -> usr != null && usr.getId() == targetUserId);

            if (isFriendsList) {
                btnUser2AddFriend.setText(R.string.friends_check);
                btnUser2AddFriend.setEnabled(false);
            } else if (incomingReq != null) {
                btnUser2AddFriend.setText(R.string.accept);
                btnUser2AddFriend.setEnabled(true);
                btnUser2AddFriend.setOnClickListener(v -> {
                    friendRepository.acceptFriendRequest(incomingReq.requestId, incomingReq.senderId, incomingReq.receiverId);
                    Toasty.success(this, getString(R.string.toast_request_accepted), Toast.LENGTH_SHORT).show();
                    loadUserInfo(name, img);
                });
            } else {
                btnUser2AddFriend.setText(R.string.add_user);
                btnUser2AddFriend.setEnabled(true);
                btnUser2AddFriend.setOnClickListener(v -> {
                    boolean sent = friendRepository.sendFriendRequest(currentUserId, targetUserId);
                    if (sent) {
                        Toasty.success(this, getString(R.string.toast_invitation_sent), Toast.LENGTH_SHORT).show();
                        btnUser2AddFriend.setText(R.string.invitation_sent);
                        btnUser2AddFriend.setEnabled(false);
                    }
                });
            }
        }

        if (btnUser2Message != null) {
            btnUser2Message.setVisibility(View.VISIBLE);
            btnUser2Message.setOnClickListener(v -> {
                int conversationId = conversationRepository.createConversationIfNotExists(currentUserId, targetUserId);
                Intent intent = new Intent(UserPageActivity.this, ChatActivity.class);
                intent.putExtra("conversation_id", conversationId);
                intent.putExtra("receiver_id", targetUserId);
                intent.putExtra("receiver_name", name);
                intent.putExtra("receiver_profile_image", img);
                startActivity(intent);
            });
        }
    }

    private void openUser2Activity() {
        User user = userRepository.getUserById(targetUserId);
        String name = user != null ? user.getName() : getIntent().getStringExtra("user_name");
        String img = user != null ? user.getProfileImage() : getIntent().getStringExtra("user_profile_image");

        Intent intent = new Intent(UserPageActivity.this, UserProfileActivity.class);
        intent.putExtra("user_id", targetUserId);
        intent.putExtra("user_name", name);
        intent.putExtra("user_profile_image", img);
        startActivity(intent);
    }

    /**
     * Charge les publications publiées par l'utilisateur cible via le ViewModel.
     */
    private void loadUserPosts() {
        if (targetUserId != -1) {
            if (profileViewModel != null) {
                profileViewModel.loadUserProfile(targetUserId, currentUserId);
            } else {
                List<Post> posts = postRepository.getPostsByUserId(targetUserId, currentUserId);
                Collections.sort(posts, (p1, p2) -> Boolean.compare(p2.isPinned(), p1.isPinned()));
                userPostsList.clear();
                userPostsList.addAll(posts);
                postAdapter.notifyDataSetChanged();

                User user = userRepository.getUserById(targetUserId);
                loadUserInfo(user != null ? user.getName() : null, user != null ? user.getProfileImage() : null);
            }
        }
    }

    private void launchImageCropper() {
        Intent intent = new Intent(Intent.ACTION_PICK);
        intent.setDataAndType(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/*");
        directGalleryLauncher.launch(intent);
    }

    /**
     * Permet de publier un nouveau message sur le mur de l'utilisateur cible.
     */
    private void publishPostOnProfile() {
        String content = etPostContent.getText().toString().trim();
        if (content.isEmpty() && savedPostImagePath == null) {
            Toasty.warning(this, getString(R.string.toast_enter_text_or_photo), Toasty.LENGTH_SHORT).show();
            return;
        }

        boolean success = postRepository.createPost(currentUserId, content, savedPostImagePath, null, false, targetUserId);
        if (success) {
            etPostContent.setText("");
            savedPostImagePath = null;
            layoutSelectedImage.setVisibility(View.GONE);
            Toasty.success(this, getString(R.string.toast_publication_success), Toast.LENGTH_SHORT).show();
            loadUserPosts();
        } else {
            Toasty.error(this, "Erreur lors de la publication", Toast.LENGTH_SHORT).show();
        }
    }

    private void showStoryGroupViewerDialog(UserStoryGroup group) {
        final List<Story> stories = group.getStories();
        if (stories == null || stories.isEmpty()) return;
        final int[] currentStoryIndex = {0};
        final int[] storyProgress = {0};

        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_story_viewer, null);
        ImageView imgStoryViewerPhoto = dialogView.findViewById(R.id.imgStoryViewerPhoto);
        ImageView imgStoryViewerAvatar = dialogView.findViewById(R.id.imgStoryViewerAvatar);
        TextView tvAuthorName = dialogView.findViewById(R.id.tvStoryViewerAuthorName);
        TextView tvStoryTime = dialogView.findViewById(R.id.tvStoryViewerTime);
        TextView tvStoryViewsCount = dialogView.findViewById(R.id.tvStoryViewsCount);
        TextView tvCaption = dialogView.findViewById(R.id.tvStoryViewerCaption);
        android.widget.ProgressBar progressStoryTimer = dialogView.findViewById(R.id.progressStoryTimer);
        ImageButton ibClose = dialogView.findViewById(R.id.ibCloseStoryViewer);

        activeStoryDialog = new AlertDialog.Builder(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
                .setView(dialogView)
                .create();

        final boolean[] isStoryPaused = {false};
        if (imgStoryViewerPhoto != null) {
            imgStoryViewerPhoto.setOnTouchListener((v, event) -> {
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        isStoryPaused[0] = true;
                        return true;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        isStoryPaused[0] = false;
                        v.performClick();
                        return true;
                }
                return false;
            });
        }

        storyTimerHandler = new android.os.Handler(android.os.Looper.getMainLooper());
        storyTimerRunnable = new Runnable() {
            @Override
            public void run() {
                if (isStoryPaused[0]) {
                    if (storyTimerHandler != null) storyTimerHandler.postDelayed(this, 100);
                    return;
                }
                storyProgress[0] += 2;
                if (progressStoryTimer != null) {
                    progressStoryTimer.setProgress(storyProgress[0]);
                }
                if (storyProgress[0] >= 100) {
                    if (currentStoryIndex[0] + 1 < stories.size()) {
                        currentStoryIndex[0]++;
                        storyProgress[0] = 0;
                        renderCurrentStory(stories.get(currentStoryIndex[0]), tvAuthorName, tvStoryTime, tvStoryViewsCount, tvCaption, imgStoryViewerPhoto, imgStoryViewerAvatar);
                        if (storyTimerHandler != null) storyTimerHandler.postDelayed(this, 100);
                    } else {
                        DialogUtils.safeDismiss(activeStoryDialog);
                    }
                } else {
                    if (storyTimerHandler != null) storyTimerHandler.postDelayed(this, 100);
                }
            }
        };

        renderCurrentStory(stories.get(0), tvAuthorName, tvStoryTime, tvStoryViewsCount, tvCaption, imgStoryViewerPhoto, imgStoryViewerAvatar);
        storyTimerHandler.postDelayed(storyTimerRunnable, 100);

        activeStoryDialog.setOnDismissListener(d -> {
            if (storyTimerHandler != null && storyTimerRunnable != null) {
                storyTimerHandler.removeCallbacks(storyTimerRunnable);
            }
            activeStoryDialog = null;
        });

        if (ibClose != null) {
            ibClose.bringToFront();
            ibClose.setOnClickListener(v -> DialogUtils.safeDismiss(activeStoryDialog));
        }

        activeStoryDialog.show();
    }

    private void renderCurrentStory(Story story, TextView tvName, TextView tvTime, TextView tvViews, TextView tvCap, ImageView imgPhoto, ImageView imgAvatar) {
        if (story == null) return;
        if (tvName != null) tvName.setText(story.getUserName() != null ? story.getUserName() : "Utilisateur");
        if (tvTime != null) tvTime.setText(td.teladoum.baobab.utils.TimeUtils.getRemainingTimeText(this, story.getCreatedAt()));
        if (tvCap != null) {
            if (story.getCaption() != null && !story.getCaption().trim().isEmpty()) {
                tvCap.setVisibility(View.VISIBLE);
                tvCap.setText(story.getCaption());
            } else {
                tvCap.setVisibility(View.GONE);
            }
        }
        if (imgPhoto != null && story.getImagePath() != null) {
            ImageUtils.loadStoryImage(this, story.getImagePath(), imgPhoto);
        }
        if (imgAvatar != null && story.getUserAvatar() != null) {
            ImageUtils.loadProfileImage(this, story.getUserAvatar(), imgAvatar);
        }
        storyRepository.recordStoryView(story.getId(), currentUserId);
        if (tvViews != null) {
            tvViews.setText("👁 " + storyRepository.getStoryViewsCount(story.getId()));
        }
    }

    private void showImagePreviewDialog(String imagePath) {
        if (imagePath == null || imagePath.trim().isEmpty()) return;

        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_image_preview, null);
        ImageView imgEnlarged = dialogView.findViewById(R.id.imgEnlarged);
        ImageButton ibClose = dialogView.findViewById(R.id.ibClosePreview);

        ImageUtils.loadFullImage(this, imagePath, imgEnlarged);
        if (imgEnlarged != null) {
            ImageUtils.enablePinchToZoom(imgEnlarged);
            imgEnlarged.setOnLongClickListener(v -> {
                showImageOptionsDialog(imagePath);
                return true;
            });
        }

        activeImageDialog = new AlertDialog.Builder(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
                .setView(dialogView)
                .create();

        if (ibClose != null) {
            ibClose.bringToFront();
            ibClose.setOnClickListener(v -> DialogUtils.safeDismiss(activeImageDialog));
        }

        activeImageDialog.setOnDismissListener(d -> activeImageDialog = null);
        activeImageDialog.show();
    }

    private void showImagePreviewDialog(Post post) {
        if (post == null) return;
        List<String> imageList = post.getImageList();
        if (imageList.isEmpty() && post.getImagePath() != null && !post.getImagePath().trim().isEmpty() && !post.getImagePath().equalsIgnoreCase("null")) {
            imageList.add(post.getImagePath().trim());
        }
        if (imageList.isEmpty()) return;

        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_image_preview, null);
        androidx.viewpager2.widget.ViewPager2 viewPagerPreview = dialogView.findViewById(R.id.viewPagerPreview);
        ImageView imgEnlarged = dialogView.findViewById(R.id.imgEnlarged);
        TextView tvPageIndicator = dialogView.findViewById(R.id.tvPageIndicator);
        ImageButton ibClose = dialogView.findViewById(R.id.ibClosePreview);
        ImageButton ibDownload = dialogView.findViewById(R.id.ibDownloadPreview);

        View layoutPreviewBottom = dialogView.findViewById(R.id.layoutPreviewBottom);
        TextView tvPreviewAuthorName = dialogView.findViewById(R.id.tvPreviewAuthorName);
        TextView tvPreviewStats = dialogView.findViewById(R.id.tvPreviewStats);
        TextView tvPreviewReaction = dialogView.findViewById(R.id.tvPreviewReaction);

        if (ibDownload != null) {
            ibDownload.bringToFront();
            ibDownload.setOnClickListener(v -> {
                if (imageList.size() > 1 && viewPagerPreview != null) {
                    int currentItem = viewPagerPreview.getCurrentItem();
                    if (currentItem < imageList.size()) {
                        ImageUtils.downloadImageToGallery(this, imageList.get(currentItem));
                    }
                } else if (!imageList.isEmpty()) {
                    ImageUtils.downloadImageToGallery(this, imageList.get(0));
                }
            });
        }

        if (imageList.size() > 1) {
            if (viewPagerPreview != null) viewPagerPreview.setVisibility(View.VISIBLE);
            if (imgEnlarged != null) imgEnlarged.setVisibility(View.GONE);

            td.teladoum.baobab.adapters.ImagePreviewPagerAdapter adapter = new td.teladoum.baobab.adapters.ImagePreviewPagerAdapter(this, imageList);
            adapter.setOnItemLongClickListener(imagePath -> {
                if (post != null && post.getUserId() == currentUserId) {
                    showAuthorPostImageOptionsDialog(imagePath, post);
                    return true;
                }
                return false;
            });
            if (viewPagerPreview != null) {
                viewPagerPreview.setAdapter(adapter);
            }
            if (tvPageIndicator != null) {
                tvPageIndicator.setVisibility(View.VISIBLE);
                tvPageIndicator.setText("1 / " + imageList.size());
                if (viewPagerPreview != null) {
                    viewPagerPreview.registerOnPageChangeCallback(new androidx.viewpager2.widget.ViewPager2.OnPageChangeCallback() {
                        @Override
                        public void onPageSelected(int position) {
                            super.onPageSelected(position);
                            tvPageIndicator.setText((position + 1) + " / " + imageList.size());
                        }
                    });
                }
            }
        } else {
            if (viewPagerPreview != null) viewPagerPreview.setVisibility(View.GONE);
            if (tvPageIndicator != null) tvPageIndicator.setVisibility(View.GONE);
            if (imgEnlarged != null) {
                imgEnlarged.setVisibility(View.VISIBLE);
                if (!imageList.isEmpty()) {
                    ImageUtils.loadFullImage(this, imageList.get(0), imgEnlarged);
                }
                ImageUtils.enablePinchToZoom(imgEnlarged);
                imgEnlarged.setOnLongClickListener(v -> {
                    if (post != null && post.getUserId() == currentUserId) {
                        showAuthorPostImageOptionsDialog(imageList.isEmpty() ? null : imageList.get(0), post);
                        return true;
                    }
                    return false;
                });
            }
        }

        if (layoutPreviewBottom != null) {
            layoutPreviewBottom.setVisibility(View.VISIBLE);

            if (tvPreviewAuthorName != null) {
                if (post.getAuthorName() != null && !post.getAuthorName().isEmpty()) {
                    tvPreviewAuthorName.setVisibility(View.VISIBLE);
                    tvPreviewAuthorName.setText(post.getAuthorName());
                } else {
                    tvPreviewAuthorName.setVisibility(View.GONE);
                }
            }

            if (tvPreviewStats != null) {
                String stats = "👍 " + post.getLikesCount() + "    💬 " + post.getCommentsCount() + "    ↪️ " + post.getSharesCount();
                tvPreviewStats.setText(stats);
            }

            if (tvPreviewReaction != null) {
                String reaction = post.getUserReactionType();
                String emoji = null;
                int tintColor = ContextCompat.getColor(this, R.color.text_color_bleu);

                if ("LOVE".equalsIgnoreCase(reaction)) {
                    emoji = "❤️";
                    tintColor = android.graphics.Color.RED;
                } else if ("HAHA".equalsIgnoreCase(reaction)) {
                    emoji = "😆";
                    tintColor = ContextCompat.getColor(this, R.color.color_orange_reaction);
                } else if ("WOW".equalsIgnoreCase(reaction)) {
                    emoji = "😮";
                    tintColor = ContextCompat.getColor(this, R.color.text_color_bleu);
                } else if ("SAD".equalsIgnoreCase(reaction)) {
                    emoji = "😢";
                    tintColor = ContextCompat.getColor(this, R.color.color_purple_reaction);
                } else if ("ANGRY".equalsIgnoreCase(reaction)) {
                    emoji = "😡";
                    tintColor = android.graphics.Color.RED;
                } else if ("LIKE".equalsIgnoreCase(reaction) || post.isLikedByCurrentUser()) {
                    emoji = "👍";
                    tintColor = ContextCompat.getColor(this, R.color.text_color_bleu);
                }

                if (emoji != null) {
                    tvPreviewReaction.setVisibility(View.VISIBLE);
                    tvPreviewReaction.setText(emoji);
                    tvPreviewReaction.setBackgroundTintList(android.content.res.ColorStateList.valueOf(tintColor));
                } else {
                    tvPreviewReaction.setVisibility(View.GONE);
                }
            }
        }

        activeImageDialog = new AlertDialog.Builder(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
                .setView(dialogView)
                .create();

        if (ibClose != null) {
            ibClose.bringToFront();
            ibClose.setOnClickListener(v -> DialogUtils.safeDismiss(activeImageDialog));
        }

        activeImageDialog.setOnDismissListener(d -> activeImageDialog = null);
        activeImageDialog.show();
    }

    private void showAuthorPostImageOptionsDialog(String imagePath, Post post) {
        if (post == null || post.getUserId() != currentUserId) return;

        CharSequence[] options = new CharSequence[]{
                "Définir comme photo de profil",
                "Publier en story",
                "Supprimer"
        };

        new AlertDialog.Builder(this)
                .setTitle("Options de la photo")
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        if (imagePath != null && !imagePath.trim().isEmpty()) {
                            userRepository.updateUserProfileImage(currentUserId, imagePath);
                            new SessionManager(this).setProfileImage(imagePath);
                            Toasty.success(this, "Photo de profil mise à jour avec succès !", Toast.LENGTH_SHORT).show();
                        }
                    } else if (which == 1) {
                        if (imagePath != null && !imagePath.trim().isEmpty()) {
                            StoryRepository storyRepo = new StoryRepository(this);
                            boolean success = storyRepo.createStory(currentUserId, imagePath, "");
                            if (success) {
                                Toasty.success(this, "Photo publiée en story avec succès !", Toast.LENGTH_SHORT).show();
                            } else {
                                Toasty.error(this, "Erreur lors de la publication en story", Toast.LENGTH_SHORT).show();
                            }
                        }
                    } else if (which == 2) {
                        new AlertDialog.Builder(this)
                                .setTitle(getString(R.string.dialog_title_delete_photo))
                                .setMessage(getString(R.string.dialog_msg_delete_photo))
                                .setPositiveButton("Supprimer", (d, w) -> {
                                    postRepository.deletePost(post.getId(), currentUserId);
                                    Toasty.success(this, "Publication supprimée", Toast.LENGTH_SHORT).show();
                                    DialogUtils.safeDismiss(activeImageDialog);
                                    loadUserPosts();
                                })
                                .setNegativeButton("Annuler", null)
                                .show();
                    }
                })
                .show();
    }

    private void showVideoPlayerDialog(String videoPath) {
        if (videoPath == null || videoPath.trim().isEmpty()) return;

        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_video_player, null);
        android.widget.VideoView videoViewPlayer = dialogView.findViewById(R.id.videoViewPlayer);
        ImageButton ibClose = dialogView.findViewById(R.id.ibCloseVideoPlayer);

        android.widget.MediaController mediaController = new android.widget.MediaController(this);
        mediaController.setAnchorView(videoViewPlayer);
        videoViewPlayer.setMediaController(mediaController);
        videoViewPlayer.setVideoPath(videoPath);

        activeVideoDialog = new AlertDialog.Builder(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
                .setView(dialogView)
                .create();

        if (ibClose != null) {
            ibClose.bringToFront();
            ibClose.setOnClickListener(v -> {
                videoViewPlayer.stopPlayback();
                DialogUtils.safeDismiss(activeVideoDialog);
            });
        }

        activeVideoDialog.setOnDismissListener(d -> {
            videoViewPlayer.stopPlayback();
            activeVideoDialog = null;
        });

        activeVideoDialog.show();
        videoViewPlayer.start();
    }

    private void showUserPhotosDialog() {
        if (targetUserId == -1) return;
        User user = userRepository.getUserById(targetUserId);
        List<UserPhotosAdapter.PhotoItem> photoItems = new ArrayList<>();

        if (user != null) {
            if (user.getProfileImage() != null && !user.getProfileImage().trim().isEmpty()) {
                photoItems.add(new UserPhotosAdapter.PhotoItem(user.getProfileImage(), "Photo de profil"));
            }
            if (user.getCoverImage() != null && !user.getCoverImage().trim().isEmpty()) {
                photoItems.add(new UserPhotosAdapter.PhotoItem(user.getCoverImage(), "Photo de couverture"));
            }
        }

        for (Post post : userPostsList) {
            if (post.getImagePath() != null && !post.getImagePath().trim().isEmpty()) {
                photoItems.add(new UserPhotosAdapter.PhotoItem(post.getImagePath(), "Publication (" + post.getCreatedAt() + ")"));
            }
        }

        if (photoItems.isEmpty()) {
            Toasty.info(this, getString(R.string.user_page_no_photos), Toasty.LENGTH_SHORT).show();
            return;
        }

        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_user_photos, null);
        RecyclerView rvUserPhotos = dialogView.findViewById(R.id.rvUserPhotos);
        ImageButton ibCloseUserPhotos = dialogView.findViewById(R.id.ibCloseUserPhotos);

        rvUserPhotos.setLayoutManager(new androidx.recyclerview.widget.GridLayoutManager(this, 3));
        UserPhotosAdapter adapter = new UserPhotosAdapter(photoItems, item -> showImagePreviewDialog(item.getImagePath()));
        rvUserPhotos.setAdapter(adapter);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .create();

        ibCloseUserPhotos.setOnClickListener(v -> DialogUtils.safeDismiss(dialog));
        dialog.show();
    }

    private void showUserVideosDialog() {
        List<UserVideosAdapter.VideoItem> videoItems = new ArrayList<>();

        for (Post post : userPostsList) {
            if (post.getVideoPath() != null && !post.getVideoPath().trim().isEmpty()) {
                videoItems.add(new UserVideosAdapter.VideoItem(post.getVideoPath(), "Publication (" + (post.getCreatedAt() != null ? post.getCreatedAt() : "") + ")"));
            }
        }

        if (videoItems.isEmpty()) {
            Toasty.info(this, "Aucune vidéo disponible", Toast.LENGTH_SHORT).show();
            return;
        }

        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_user_photos, null);
        RecyclerView rvUserPhotos = dialogView.findViewById(R.id.rvUserPhotos);
        ImageButton ibCloseUserPhotos = dialogView.findViewById(R.id.ibCloseUserPhotos);

        rvUserPhotos.setLayoutManager(new androidx.recyclerview.widget.GridLayoutManager(this, 3));
        UserVideosAdapter adapter = new UserVideosAdapter(videoItems, item -> showVideoPlayerDialog(item.getVideoPath()));
        rvUserPhotos.setAdapter(adapter);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .create();

        ibCloseUserPhotos.setOnClickListener(v -> DialogUtils.safeDismiss(dialog));
        dialog.show();
    }

    private void showImageOptionsDialog(String imagePath) {
        CharSequence[] options = new CharSequence[]{"Définir comme photo de profil", "Publier en story"};

        new AlertDialog.Builder(this)
                .setTitle("Options de la photo")
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        if (imagePath != null && !imagePath.trim().isEmpty()) {
                            userRepository.updateUserProfileImage(currentUserId, imagePath);
                            new SessionManager(this).setProfileImage(imagePath);
                            Toasty.success(this, "Photo de profil mise à jour avec succès !", Toast.LENGTH_SHORT).show();
                        }
                    } else if (which == 1) {
                        if (imagePath != null && !imagePath.trim().isEmpty()) {
                            StoryRepository storyRepo = new StoryRepository(this);
                            boolean success = storyRepo.createStory(currentUserId, imagePath, "");
                            if (success) {
                                Toasty.success(this, "Photo publiée en story avec succès !", Toast.LENGTH_SHORT).show();
                            } else {
                                Toasty.error(this, "Erreur lors de la publication en story", Toast.LENGTH_SHORT).show();
                            }
                        }
                    }
                })
                .show();
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }
}
