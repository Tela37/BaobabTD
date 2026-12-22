package td.teladoum.baobab.activities;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.ActionBarDrawerToggle;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SearchView;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.ContextCompat;
import androidx.core.view.GravityCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.core.widget.NestedScrollView;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.bumptech.glide.Glide;
import com.canhub.cropper.CropImageContract;
import com.canhub.cropper.CropImageContractOptions;
import com.canhub.cropper.CropImageOptions;
import com.canhub.cropper.CropImageView;
import com.google.android.material.navigation.NavigationView;

import java.util.ArrayList;
import java.util.List;

import es.dmoral.toasty.Toasty;
import td.teladoum.baobab.R;
import td.teladoum.baobab.adapters.PostAdapter;
import td.teladoum.baobab.adapters.StoryAdapter;
import td.teladoum.baobab.firebase.FirebaseHelper;
import td.teladoum.baobab.helpers.AdMobManager;
import td.teladoum.baobab.helpers.DialogUtils;
import td.teladoum.baobab.models.ConversationItem;
import td.teladoum.baobab.models.Message;
import td.teladoum.baobab.models.Post;
import td.teladoum.baobab.models.Story;
import td.teladoum.baobab.models.User;
import td.teladoum.baobab.models.UserStoryGroup;
import td.teladoum.baobab.utils.WindowUtils;
import td.teladoum.baobab.notifications.NotificationHelper;
import td.teladoum.baobab.repositories.ConversationRepository;
import td.teladoum.baobab.repositories.FriendRepository;
import td.teladoum.baobab.repositories.MessageRepository;
import td.teladoum.baobab.repositories.NotificationRepository;
import td.teladoum.baobab.repositories.PostRepository;
import td.teladoum.baobab.repositories.StoryRepository;
import td.teladoum.baobab.repositories.UserRepository;
import td.teladoum.baobab.ui.learning.LibraryActivity;
import td.teladoum.baobab.utils.ImageUtils;
import td.teladoum.baobab.utils.SessionManager;
import td.teladoum.baobab.utils.TimeUtils;

public class AcceuilActivity extends AppCompatActivity {

    private ImageView imgUserAvatar, imgPostPreview, imgVideoPreviewThumbnail;
    private ProgressBar progressPost;
    private EditText etPostContent;
    private CheckBox cbIsSensitive;
    private ImageButton ibAttachPostImage, ibAttachPostVideo, ibRemoveVideoPreview;
    private View layoutVideoPreview;
    private Button btnPublishPost;
    private RecyclerView rvPosts, rvStories;
    private SwipeRefreshLayout swipeRefreshLayout;

    private DrawerLayout drawerLayout;
    private NavigationView navigationView;
    private ActionBarDrawerToggle drawerToggle;

    private PostRepository postRepository;
    private long backPressedTime = 0;
    private com.google.firebase.database.DatabaseReference versionRef;
    private com.google.firebase.database.ValueEventListener versionListener;
    private com.google.firebase.database.DatabaseReference announcementRef;
    private com.google.firebase.database.ValueEventListener announcementListener;
    private UserRepository userRepository;
    private StoryRepository storyRepository;
    private NotificationRepository notificationRepository;
    private ConversationRepository conversationRepository;
    private SessionManager sessionManager;
    private TextView tvNotificationBadge;
    private TextView tvMessageBadge;

    private AlertDialog activeStoryDialog;
    private AlertDialog activeVideoDialog;
    private AlertDialog activeImageDialog;
    private Handler storyTimerHandler;
    private Runnable storyTimerRunnable;

    private td.teladoum.baobab.viewmodels.AcceuilViewModel acceuilViewModel;
    private PostAdapter postAdapter;
    private StoryAdapter storyAdapter;
    private final List<Post> postList = new ArrayList<>();
    private final List<Post> fullPostList = new ArrayList<>();
    private final List<UserStoryGroup> friendStoryGroupList = new ArrayList<>();
    private UserStoryGroup currentUserStoryGroup = null;
    private final List<Uri> selectedPostImageUris = new ArrayList<>();

    private Uri selectedPostImageUri, selectedPostVideoUri;
    private String savedPostImagePath, savedPostVideoPath;

    private final ActivityResultLauncher<String> postVideoPickerLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    selectedPostVideoUri = uri;
                    if (layoutVideoPreview != null) {
                        layoutVideoPreview.setVisibility(View.VISIBLE);
                        if (imgVideoPreviewThumbnail != null) {
                            ImageUtils.loadVideoThumbnail(this, uri.toString(), imgVideoPreviewThumbnail);
                        }
                    }
                }
            });

    private Uri postCameraImageUri;
    private final ActivityResultLauncher<Uri> postCameraCaptureLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), result -> {
                if (result && postCameraImageUri != null) {
                    selectedPostImageUri = postCameraImageUri;
                    selectedPostImageUris.clear();
                    imgPostPreview.setImageURI(selectedPostImageUri);
                    imgPostPreview.setVisibility(View.VISIBLE);
                    if (cbIsSensitive != null) cbIsSensitive.setVisibility(View.VISIBLE);
                    Toasty.success(this, getString(R.string.toast_photo_captured), Toast.LENGTH_SHORT).show();
                }
            });

    private final ActivityResultLauncher<Intent> postVideoCaptureLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    Uri videoUri = result.getData().getData();
                    if (videoUri != null) {
                        selectedPostVideoUri = videoUri;
                        if (layoutVideoPreview != null) {
                            layoutVideoPreview.setVisibility(View.VISIBLE);
                            if (imgVideoPreviewThumbnail != null) {
                                ImageUtils.loadVideoThumbnail(this, videoUri.toString(), imgVideoPreviewThumbnail);
                            }
                        }
                        Toasty.success(this, getString(R.string.toast_video_recorded), Toast.LENGTH_SHORT).show();
                    }
                }
            });

    private void launchCameraForPost() {
        try {
            java.io.File photoFile = new java.io.File(getCacheDir(), "post_cam_" + System.currentTimeMillis() + ".jpg");
            postCameraImageUri = androidx.core.content.FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", photoFile);
            postCameraCaptureLauncher.launch(postCameraImageUri);
        } catch (Exception e) {
            Toasty.error(this, getString(R.string.toast_camera_start_error), Toast.LENGTH_SHORT).show();
        }
    }

    private void launchVideoRecordingForPost() {
        try {
            Intent intent = new Intent(android.provider.MediaStore.ACTION_VIDEO_CAPTURE);
            postVideoCaptureLauncher.launch(intent);
        } catch (Exception e) {
            Toasty.error(this, getString(R.string.toast_video_record_error), Toast.LENGTH_SHORT).show();
        }
    }

    private final ActivityResultLauncher<CropImageContractOptions> postImagePickerLauncher =
            registerForActivityResult(new CropImageContract(), (CropImageView.CropResult result) -> {
                if (result.isSuccessful()) {
                    Uri uri = result.getUriContent();
                    if (uri != null) {
                        selectedPostImageUri = uri;
                        imgPostPreview.setImageURI(uri);
                        imgPostPreview.setVisibility(View.VISIBLE);
                        if (cbIsSensitive != null) {
                            cbIsSensitive.setVisibility(View.VISIBLE);
                        }
                    }
                } else if (result.getError() != null) {
                    Toasty.error(this, getString(R.string.acceuil_crop_error_format, result.getError().getMessage()), Toasty.LENGTH_SHORT).show();
                }
            });

    private final ActivityResultLauncher<Intent> multiplePostImagePickerLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    Intent data = result.getData();
                    List<Uri> uris = new ArrayList<>();
                    if (data.getClipData() != null) {
                        int count = data.getClipData().getItemCount();
                        for (int i = 0; i < count; i++) {
                            uris.add(data.getClipData().getItemAt(i).getUri());
                        }
                    } else if (data.getData() != null) {
                        uris.add(data.getData());
                    }

                    if (!uris.isEmpty()) {
                        selectedPostImageUris.clear();
                        selectedPostImageUris.addAll(uris);
                        selectedPostImageUri = uris.get(0);
                        imgPostPreview.setImageURI(selectedPostImageUri);
                        imgPostPreview.setVisibility(View.VISIBLE);
                        if (cbIsSensitive != null) {
                            cbIsSensitive.setVisibility(View.VISIBLE);
                        }
                        Toasty.info(this, getString(R.string.acceuil_photos_selected_format, uris.size()), Toasty.LENGTH_SHORT).show();
                    }
                }
            });

    private final ActivityResultLauncher<CropImageContractOptions> storyImagePickerLauncher =
            registerForActivityResult(new CropImageContract(), (CropImageView.CropResult result) -> {
                if (result.isSuccessful()) {
                    Uri uri = result.getUriContent();
                    if (uri != null) {
                        showPublishStoryDialog(uri);
                    }
                }
            });

    private final ActivityResultLauncher<Intent> directGalleryLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    Uri uri = result.getData().getData();
                    if (uri != null) {
                        CropImageOptions options = ImageUtils.getDefaultCropImageOptions();
                        options.activityTitle = getString(R.string.crop_activity_title);
                        postImagePickerLauncher.launch(new CropImageContractOptions(uri, options));
                    }
                }
            });

    private final ActivityResultLauncher<Intent> directStoryGalleryLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    Uri uri = result.getData().getData();
                    if (uri != null) {
                        CropImageOptions options = ImageUtils.getDefaultCropImageOptions();
                        options.activityTitle = getString(R.string.crop_activity_title);
                        storyImagePickerLauncher.launch(new CropImageContractOptions(uri, options));
                    }
                }
            });

    private void launchPostImageCropper() {
        Intent intent = new Intent(Intent.ACTION_PICK);
        intent.setDataAndType(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/*");
        intent.putExtra(android.provider.DocumentsContract.EXTRA_INITIAL_URI, android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        directGalleryLauncher.launch(intent);
    }

    private void launchStoryCropper() {
        Intent intent = new Intent(Intent.ACTION_PICK);
        intent.setDataAndType(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/*");
        intent.putExtra(android.provider.DocumentsContract.EXTRA_INITIAL_URI, android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        directStoryGalleryLauncher.launch(intent);
    }

    /**
     * Point d'entrée principal de l'activité (Accueil) : vérification de session,
     * initialisation des vues, du ViewModel, chargement des flux et gestion du retour (Back).
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        //   androidx.activity.EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        WindowUtils.setupEdgeToEdge(this);
        setContentView(R.layout.activity_acceuil);

        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(),
                getWindow().getDecorView());
        if (controller != null) {
            // true = icônes sombres (pour fond clair), false = icônes blanches (pour fond sombre)
            controller.setAppearanceLightStatusBars(true);
            controller.setAppearanceLightNavigationBars(true);
        }

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);

        View bottomNav = findViewById(R.id.layoutBottomNavContainer);
        if (bottomNav != null) {
            androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(bottomNav, (v, insets) -> {
                androidx.core.graphics.Insets navBarInsets = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.navigationBars());
                v.setPadding(v.getPaddingLeft(), v.getPaddingTop(), v.getPaddingRight(), navBarInsets.bottom);
                return insets;
            });
        }

        sessionManager = new SessionManager(this);

        if (!sessionManager.isLoggedIn()) {
            startActivity(new Intent(AcceuilActivity.this, LoginActivity.class));
            finish();
            return;
        }

        userRepository = new UserRepository(this);
        postRepository = new PostRepository(this);
        storyRepository = new StoryRepository(this);
        notificationRepository = new NotificationRepository(this);
        conversationRepository = new ConversationRepository(this);

        if (!sessionManager.isProfileCreated()) {
            User localUser = userRepository.getUserById(sessionManager.getUserId());
            if (localUser == null && sessionManager.getEmail() != null && !sessionManager.getEmail().isEmpty()) {
                localUser = userRepository.getUserByEmail(sessionManager.getEmail());
            }

            if (localUser != null && localUser.getName() != null && !localUser.getName().trim().isEmpty() && !localUser.getName().trim().equals("Utilisateur")) {
                sessionManager.setProfileCreated(true);
            } else {
                userRepository.syncAllUsersFromCloud(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    User cloudUser = userRepository.getUserById(sessionManager.getUserId());
                    if (cloudUser == null && sessionManager.getEmail() != null && !sessionManager.getEmail().isEmpty()) {
                        cloudUser = userRepository.getUserByEmail(sessionManager.getEmail());
                    }

                    if (cloudUser != null && cloudUser.getName() != null && !cloudUser.getName().trim().isEmpty() && !cloudUser.getName().trim().equals("Utilisateur")) {
                        sessionManager.setProfileCreated(true);
                    } else {
                        com.google.firebase.auth.FirebaseUser fbUser = com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser();
                        String uid = fbUser != null ? fbUser.getUid() : null;
                        String email = fbUser != null ? fbUser.getEmail() : sessionManager.getEmail();

                        if (uid != null) {
                            com.google.firebase.firestore.FirebaseFirestore.getInstance()
                                    .collection("users")
                                    .document(uid)
                                    .get()
                                    .addOnCompleteListener(task -> {
                                        if (isFinishing() || isDestroyed()) return;
                                        if (task.isSuccessful() && task.getResult() != null && task.getResult().exists()) {
                                            sessionManager.setProfileCreated(true);
                                        } else {
                                            redirectToCreateProfile(email);
                                        }
                                    });
                        } else {
                            redirectToCreateProfile(email);
                        }
                    }
                });
                return;
            }
        }

        td.teladoum.baobab.helpers.PresenceManager.init(getApplication());
        td.teladoum.baobab.helpers.PresenceManager.updatePresence(this, true);

        td.teladoum.baobab.helpers.AnalyticsHelper.logScreenView(this, "AcceuilActivity");
        if (sessionManager != null) {
            td.teladoum.baobab.helpers.AnalyticsHelper.setCrashlyticsUserContext(sessionManager.getUserId(), sessionManager.getEmail());
        }

        postRepository = new PostRepository(this);
        storyRepository = new StoryRepository(this);
        notificationRepository = new NotificationRepository(this);
        conversationRepository = new ConversationRepository(this);

        initViews();
        setupNavigationDrawer(toolbar);
        checkPermissions();

        setupRecyclerView();
        setupStoriesRecyclerView();

        acceuilViewModel = new androidx.lifecycle.ViewModelProvider(this).get(td.teladoum.baobab.viewmodels.AcceuilViewModel.class);
        setupViewModelObservers();

        // 1. Chargement et écoute en temps réel des posts depuis Firebase Cloud
        PostRepository.loadAllPostsFromCloud(this, this::loadPosts);

        // 2. Affichage instantané du cache local (< 100ms) et chargement ordonné (Users -> Friends -> Close Friends -> Stories)
        loadPosts();
        userRepository.syncAllUsersFromCloud(() -> {
            FriendRepository.syncFriendDataFromCloud(() -> {
                FriendRepository friendRepo = new FriendRepository(this);
                friendRepo.syncCloseFriendsFromCloud(() -> {
                    if (storyRepository != null) {
                        storyRepository.loadStoriesFromCloud(this::loadStories);
                    }
                });
            });
        });

        // 2. Synchronisation cloud asynchrone en arrière-plan
        PostRepository.syncPendingPosts(this);
        MessageRepository.syncPendingMessages(this);
        if (sessionManager != null) {
            acceuilViewModel.loadFeed(sessionManager.getUserId());
        }
        checkEmailVerification();

        loadCurrentUserAvatar();

        imgUserAvatar.setOnClickListener(v -> {
            User currentUser = userRepository.getUserById(sessionManager.getUserId());
            if (currentUser != null && currentUser.getProfileImage() != null && !currentUser.getProfileImage().isEmpty()) {
                showImagePreviewDialog(currentUser.getProfileImage());
            }
        });

        ibAttachPostImage.setOnClickListener(v -> showPostMediaSelectionOptions());
        btnPublishPost.setOnClickListener(v -> publishPost());

        loadPosts();
        userRepository.syncAllUsersFromCloud(() -> {
            loadPosts();
        });
        listenToAnnouncementState();

        // Chargement de la bannière et préchargement de l'interstitiel AdMob
        android.widget.FrameLayout adBannerContainer = findViewById(R.id.adBannerContainer);
        AdMobManager.loadBannerAd(this, adBannerContainer);
        AdMobManager.preloadInterstitialAd(this);

        // Interception du bouton "Retour" (Back) pour appliquer le comportement "à la Facebook"
        getOnBackPressedDispatcher().addCallback(this, new androidx.activity.OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                // 1. Si le menu latéral (Drawer) est ouvert, on le ferme d'abord
                if (drawerLayout != null && drawerLayout.isDrawerOpen(GravityCompat.START)) {
                    drawerLayout.closeDrawer(GravityCompat.START);
                }
                // 2. Si une boîte de dialogue de story est affichée, on la ferme
                else if (activeStoryDialog != null && activeStoryDialog.isShowing()) {
                    DialogUtils.safeDismiss(activeStoryDialog);
                }
                // 3. Si un lecteur vidéo est ouvert en plein écran, on le ferme
                else if (activeVideoDialog != null && activeVideoDialog.isShowing()) {
                    DialogUtils.safeDismiss(activeVideoDialog);
                }
                // 4. Si un aperçu d'image est ouvert, on le ferme
                else if (activeImageDialog != null && activeImageDialog.isShowing()) {
                    DialogUtils.safeDismiss(activeImageDialog);
                }
                else {
                    if (backPressedTime + 2000 > System.currentTimeMillis()) {
                        moveTaskToBack(true);
                    } else {
                        Toasty.info(AcceuilActivity.this, getString(R.string.acceuil_press_again_to_exit), Toast.LENGTH_SHORT).show();
                    }
                    backPressedTime = System.currentTimeMillis();
                }
            }
        });
    }

    /**
     * Observe les flux de données (ViewModel) pour mettre à jour en temps réel
     * les publications, les stories, les badges de notification et les annonces système.
     */
    private void setupViewModelObservers() {
        if (acceuilViewModel == null) return;

        acceuilViewModel.getPostsLiveData().observe(this, newPosts -> {
            if (newPosts == null) return;
            fullPostList.clear();
            fullPostList.addAll(newPosts);
            postList.clear();
            postList.addAll(newPosts);
            if (postAdapter != null) {
                postAdapter.updatePosts(postList);
            }
        });

        acceuilViewModel.getStoriesLiveData().observe(this, newFriendGroups -> {
            if (newFriendGroups == null) return;
            friendStoryGroupList.clear();
            friendStoryGroupList.addAll(newFriendGroups);
            if (storyAdapter != null) {
                User currentUser = userRepository.getUserById(sessionManager.getUserId());
                String currentAvatar = (currentUser != null && currentUser.getProfileImage() != null) ? currentUser.getProfileImage() : sessionManager.getProfileImage();
                storyAdapter.updateData(friendStoryGroupList, currentUserStoryGroup, currentAvatar);
            }
        });

        acceuilViewModel.getCurrentUserStoryGroupLiveData().observe(this, ownGroup -> {
            currentUserStoryGroup = ownGroup;
            if (storyAdapter != null) {
                User currentUser = userRepository.getUserById(sessionManager.getUserId());
                String currentAvatar = (currentUser != null && currentUser.getProfileImage() != null) ? currentUser.getProfileImage() : sessionManager.getProfileImage();
                storyAdapter.updateData(friendStoryGroupList, currentUserStoryGroup, currentAvatar);
            }
        });

        acceuilViewModel.getUnreadNotificationsCountLiveData().observe(this, unreadNotifs -> {
            if (tvNotificationBadge != null && unreadNotifs != null) {
                if (unreadNotifs > 0) {
                    tvNotificationBadge.setVisibility(View.VISIBLE);
                    tvNotificationBadge.setText(unreadNotifs > 9 ? "9+" : String.valueOf(unreadNotifs));
                } else {
                    tvNotificationBadge.setVisibility(View.GONE);
                }
            }
        });

        acceuilViewModel.getSystemAnnouncementLiveData().observe(this, text -> {
            TextView tvAppAnnouncement = findViewById(R.id.tvAppAnnouncement);
            if (tvAppAnnouncement != null) {
                if (text != null && !text.isEmpty()) {
                    tvAppAnnouncement.setText("📢 " + text);
                    tvAppAnnouncement.setVisibility(View.VISIBLE);
                } else {
                    tvAppAnnouncement.setVisibility(View.GONE);
                }
            }
        });

        acceuilViewModel.getPostPublishLoadingLiveData().observe(this, isLoading -> {
            if (progressPost != null) {
                progressPost.setVisibility(isLoading ? View.VISIBLE : View.GONE);
            }
            if (btnPublishPost != null) {
                btnPublishPost.setVisibility(isLoading ? View.GONE : View.VISIBLE);
            }
        });

        acceuilViewModel.getPostPublishResultLiveData().observe(this, result -> {
            if (result == null) return;
            if (progressPost != null) progressPost.setVisibility(View.GONE);
            if (btnPublishPost != null) btnPublishPost.setVisibility(View.VISIBLE);

            if (result.success) {
                if (result.isOffline) {
                    Toasty.warning(this, "Mode Hors-Ligne : Publication enregistrée localement ! Elle sera envoyée au Cloud dès le retour du réseau.", Toasty.LENGTH_LONG).show();
                } else {
                    Toasty.success(this, "Publication partagée !", Toasty.LENGTH_SHORT).show();
                }
                etPostContent.setText("");
                selectedPostImageUri = null;
                selectedPostImageUris.clear();
                selectedPostVideoUri = null;
                savedPostImagePath = null;
                savedPostVideoPath = null;
                imgPostPreview.setVisibility(View.GONE);
                if (cbIsSensitive != null) {
                    cbIsSensitive.setVisibility(View.GONE);
                    cbIsSensitive.setChecked(false);
                }
                if (layoutVideoPreview != null) layoutVideoPreview.setVisibility(View.GONE);
            } else {
                Toasty.error(this, getString(R.string.acceuil_publish_error), Toasty.LENGTH_SHORT).show();
            }
        });
    }

    /**
     * Initialise et lie les vues graphiques de l'interface (champs de texte, boutons, listes, etc.)
     * et configure leurs écouteurs d'événements.
     */
    private void initViews() {
        imgUserAvatar = findViewById(R.id.imgUserAvatar);
        imgPostPreview = findViewById(R.id.imgPostPreview);
        cbIsSensitive = findViewById(R.id.cbIsSensitive);
        etPostContent = findViewById(R.id.etPostContent);
        ibAttachPostImage = findViewById(R.id.ibAttachPostImage);
        ibAttachPostVideo = findViewById(R.id.ibAttachPostVideo);
        layoutVideoPreview = findViewById(R.id.layoutVideoPreview);
        imgVideoPreviewThumbnail = findViewById(R.id.imgVideoPreviewThumbnail);
        ibRemoveVideoPreview = findViewById(R.id.ibRemoveVideoPreview);
        btnPublishPost = findViewById(R.id.btnPublishPost);
        progressPost = findViewById(R.id.progressPost);
        rvPosts = findViewById(R.id.rvPosts);
        rvStories = findViewById(R.id.rvStories);
        swipeRefreshLayout = findViewById(R.id.swipeRefreshLayout);

        if (ibAttachPostVideo != null) {
            ibAttachPostVideo.setOnClickListener(v -> postVideoPickerLauncher.launch("video/*"));
        }
        if (ibRemoveVideoPreview != null) {
            ibRemoveVideoPreview.setOnClickListener(v -> {
                selectedPostVideoUri = null;
                savedPostVideoPath = null;
                if (layoutVideoPreview != null) layoutVideoPreview.setVisibility(View.GONE);
            });
        }

        if (swipeRefreshLayout != null) {
            swipeRefreshLayout.setOnRefreshListener(() -> {
                userRepository.syncAllUsersFromCloud(() -> {
                    FriendRepository.syncFriendDataFromCloud(() -> {
                        FriendRepository friendRepo = new FriendRepository(AcceuilActivity.this);
                        friendRepo.syncCloseFriendsFromCloud(() -> {
                            PostRepository.loadAllPostsFromCloud(AcceuilActivity.this, () -> {
                                loadPosts();
                                loadStories();
                                loadCurrentUserAvatar();
                                swipeRefreshLayout.setRefreshing(false);
                            });
                        });
                    });
                });
            });
        }

        drawerLayout = findViewById(R.id.drawerLayout);
        navigationView = findViewById(R.id.navigationView);
    }

    /**
     * Configure le RecyclerView et l'adaptateur pour l'affichage horizontal
     * des stories des utilisateurs (création de story et visionneuse).
     */
    private void setupStoriesRecyclerView() {
        if (rvStories == null) return;

        User currentUser = userRepository.getUserById(sessionManager.getUserId());
        String currentAvatar = (currentUser != null && currentUser.getProfileImage() != null) ? currentUser.getProfileImage() : sessionManager.getProfileImage();

        storyAdapter = new StoryAdapter(
                friendStoryGroupList,
                currentUserStoryGroup,
                currentAvatar,
                storyRepository,
                sessionManager.getUserId(),
                () -> launchStoryCropper(),
                this::showStoryGroupViewerDialog
        );

        rvStories.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
        rvStories.setHasFixedSize(true);
        rvStories.setAdapter(storyAdapter);
    }

    private void loadStories() {
        if (storyRepository == null) return;

        int currentUserId = sessionManager.getUserId();
        List<UserStoryGroup> allGroups = storyRepository.getGroupedRecentStories(currentUserId);
        friendStoryGroupList.clear();
        currentUserStoryGroup = null;

        for (UserStoryGroup group : allGroups) {
            if (group.getUserId() == currentUserId) {
                currentUserStoryGroup = group;
            } else {
                friendStoryGroupList.add(group);
            }
        }

        User currentUser = userRepository.getUserById(currentUserId);
        String currentAvatar = (currentUser != null && currentUser.getProfileImage() != null) ? currentUser.getProfileImage() : sessionManager.getProfileImage();

        if (storyAdapter == null) {
            setupStoriesRecyclerView();
        } else {
            storyAdapter.updateData(friendStoryGroupList, currentUserStoryGroup, currentAvatar);
        }
    }

    private void showPublishStoryDialog(Uri imageUri) {
        String base64Image = ImageUtils.uriToBase64(this, imageUri);
        String savedPath = base64Image != null && !base64Image.trim().isEmpty() ? base64Image : ImageUtils.saveImageToInternalStorage(this, imageUri);
        if (savedPath == null) {
            Toasty.warning(this, getString(R.string.acceuil_story_prep_error), Toasty.LENGTH_SHORT).show();
            return;
        }

        android.app.Dialog storyDialog = new android.app.Dialog(this, android.R.style.Theme_Material_NoActionBar_Fullscreen);
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_story_publish, null);
        storyDialog.setContentView(dialogView);

        ImageButton btnClose = dialogView.findViewById(R.id.btnCloseStoryPublish);
        TextView tvMusicBanner = dialogView.findViewById(R.id.tvStoryMusicBanner);
        ImageView imgPreview = dialogView.findViewById(R.id.imgStoryPreview);
        EditText etCaption = dialogView.findViewById(R.id.etStoryCaption);
        Button btnPrivacy = dialogView.findViewById(R.id.btnStoryPrivacy);
        com.google.android.material.button.MaterialButton btnShare = dialogView.findViewById(R.id.btnPublishStory);

        Object loadSource = imageUri;
        if (savedPath != null && savedPath.startsWith("/")) {
            loadSource = new java.io.File(savedPath);
        } else if (base64Image != null && !base64Image.isEmpty()) {
            loadSource = savedPath;
        }

        if (imgPreview != null) {
            Glide.with(this)
                    .load(loadSource)
                    .placeholder(R.drawable.ic_launcher_background)
                    .error(R.drawable.ic_launcher_background)
                    .centerCrop()
                    .into(imgPreview);
        }

        if (btnClose != null) {
            btnClose.setOnClickListener(v -> storyDialog.dismiss());
        }

        if (tvMusicBanner != null) {
            tvMusicBanner.setText(getString(R.string.music_banner_default));
            tvMusicBanner.setOnClickListener(v -> {
                String[] musicOptions = {"🎵 Baobab Afrobeat Vibes", "🎵 Acoustic Sunset", "🎵 Electronic Energy", "🎵 Chill Lofi Beat", "🎵 Joyful Party"};
                new AlertDialog.Builder(this)
                        .setTitle(R.string.story_add_music)
                        .setItems(musicOptions, (dialog, which) -> {
                            tvMusicBanner.setText("🎵 " + musicOptions[which]);
                        })
                        .show();
            });
        }

        int[] emojiIds = {R.id.emoji1, R.id.emoji2, R.id.emoji3, R.id.emoji4, R.id.emoji5, R.id.emoji6, R.id.emoji7, R.id.emoji8, R.id.emoji9, R.id.emoji10};
        String[] emojis = {"🔥", "❤️", "✨", "😍", "🚀", "👏", "💯", "🎉", "🌟", "😎"};
        for (int i = 0; i < emojiIds.length; i++) {
            TextView tvEmoji = dialogView.findViewById(emojiIds[i]);
            if (tvEmoji != null) {
                final String emoji = emojis[i];
                tvEmoji.setOnClickListener(v -> {
                    if (etCaption != null) etCaption.append(emoji);
                });
            }
        }

        final String[] selectedPrivacy = {"FRIENDS"};
        if (btnPrivacy != null) {
            btnPrivacy.setText("👥 Amis");
            btnPrivacy.setOnClickListener(v -> {
                String[] privacyOptions = {"👥 Amis", "🌍 Public", "🔒 Uniquement moi"};
                String[] privacyValues = {"FRIENDS", "PUBLIC", "ONLY_ME"};
                new AlertDialog.Builder(this)
                        .setTitle(getString(R.string.dialog_title_story_privacy))
                        .setItems(privacyOptions, (dialog, which) -> {
                            selectedPrivacy[0] = privacyValues[which];
                            btnPrivacy.setText(privacyOptions[which]);
                        })
                        .show();
            });
        }

        if (btnShare != null) {
            btnShare.setOnClickListener(v -> {
                String caption = etCaption != null ? etCaption.getText().toString().trim() : "";
                boolean created = storyRepository.createStory(sessionManager.getUserId(), savedPath, caption, null, null, selectedPrivacy[0]);
                if (created) {
                    Toasty.success(this, getString(R.string.acceuil_story_published), Toast.LENGTH_SHORT).show();
                    storyDialog.dismiss();
                    loadStories();

                    new Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
                        List<UserStoryGroup> groups = storyRepository.getGroupedRecentStories();
                        for (UserStoryGroup group : groups) {
                            if (group.getUserId() == sessionManager.getUserId()) {
                                showStoryGroupViewerDialog(group);
                                break;
                            }
                        }
                    }, 350);
                } else {
                    Toasty.error(this, getString(R.string.acceuil_publish_error), Toast.LENGTH_SHORT).show();
                }
            });
        }

        storyDialog.show();
    }

    /**
     * Visualiseur de stories regroupées par utilisateur avec défilement automatique,
     * minuteur visuel, navigation tactile (clic) et réactions émojis.
     */
    private void showStoryGroupViewerDialog(UserStoryGroup group) {
        if (group == null || group.getStories().isEmpty()) return;

        dismissActiveDialogs();

        final List<Story> stories = group.getStories();
        final int[] currentStoryIndex = {0};
        final int[] storyProgress = {0};

        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_story_viewer, null);
        ImageView imgStoryViewerPhoto = dialogView.findViewById(R.id.imgStoryViewerPhoto);
        ImageView imgStoryViewerAvatar = dialogView.findViewById(R.id.imgStoryViewerAvatar);
        TextView tvAuthorName = dialogView.findViewById(R.id.tvStoryViewerAuthorName);
        TextView tvStoryTime = dialogView.findViewById(R.id.tvStoryViewerTime);
        TextView tvStoryViewsCount = dialogView.findViewById(R.id.tvStoryViewsCount);
        TextView tvCaption = dialogView.findViewById(R.id.tvStoryViewerCaption);
        TextView tvCurrentReaction = dialogView.findViewById(R.id.tvCurrentReaction);
        EditText etStoryComment = dialogView.findViewById(R.id.etStoryComment);
        Button btnSendStoryComment = dialogView.findViewById(R.id.btnSendStoryComment);
        ProgressBar progressStoryTimer = dialogView.findViewById(R.id.progressStoryTimer);
        ImageButton ibClose = dialogView.findViewById(R.id.ibCloseStoryViewer);

        activeStoryDialog = new AlertDialog.Builder(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
                .setView(dialogView)
                .create();

        final boolean[] isStoryPaused = {false};

        if (etStoryComment != null) {
            etStoryComment.setOnFocusChangeListener((v, hasFocus) -> {
                isStoryPaused[0] = hasFocus;
            });
            etStoryComment.addTextChangedListener(new android.text.TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                    isStoryPaused[0] = true;
                }
                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    isStoryPaused[0] = true;
                }
                @Override
                public void afterTextChanged(android.text.Editable s) {}
            });
        }

        storyTimerHandler = new Handler(android.os.Looper.getMainLooper());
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
                    // Story terminée -> passer à la suivante
                    if (currentStoryIndex[0] + 1 < stories.size()) {
                        currentStoryIndex[0]++;
                        storyProgress[0] = 0;
                        renderCurrentStory(stories.get(currentStoryIndex[0]), tvAuthorName, tvStoryTime, tvStoryViewsCount, imgStoryViewerAvatar, imgStoryViewerPhoto, tvCaption, tvCurrentReaction);
                        if (storyTimerHandler != null) storyTimerHandler.postDelayed(this, 100);
                    } else {
                        // Toutes les stories de cet utilisateur sont finies -> fermer le visualiseur
                        DialogUtils.safeDismiss(activeStoryDialog);
                    }
                } else {
                    if (storyTimerHandler != null) storyTimerHandler.postDelayed(this, 100);
                }
            }
        };

        // Afficher la première story
        renderCurrentStory(stories.get(0), tvAuthorName, tvStoryTime, tvStoryViewsCount, imgStoryViewerAvatar, imgStoryViewerPhoto, tvCaption, tvCurrentReaction);
        storyTimerHandler.postDelayed(storyTimerRunnable, 100);

        activeStoryDialog.setOnDismissListener(d -> {
            if (storyTimerHandler != null && storyTimerRunnable != null) {
                storyTimerHandler.removeCallbacks(storyTimerRunnable);
            }
            activeStoryDialog = null;
        });

        if (ibClose != null) {
            ibClose.setOnClickListener(v -> DialogUtils.safeDismiss(activeStoryDialog));
        }

        // Navigation tactile & appui sans relâcher pour mettre la story en pause
        if (imgStoryViewerPhoto != null) {
            imgStoryViewerPhoto.setOnTouchListener((v, event) -> {
                int action = event.getAction();
                if (action == android.view.MotionEvent.ACTION_DOWN) {
                    isStoryPaused[0] = true; // Pause sur appui maintenu
                    return true;
                } else if (action == android.view.MotionEvent.ACTION_UP || action == android.view.MotionEvent.ACTION_CANCEL) {
                    long duration = event.getEventTime() - event.getDownTime();
                    isStoryPaused[0] = false; // Reprise au relâchement

                    if (duration < 250) { // Si c'est un tap court, passer à la story suivante
                        if (currentStoryIndex[0] + 1 < stories.size()) {
                            currentStoryIndex[0]++;
                            storyProgress[0] = 0;
                            if (progressStoryTimer != null) progressStoryTimer.setProgress(0);
                            renderCurrentStory(stories.get(currentStoryIndex[0]), tvAuthorName, tvStoryTime, tvStoryViewsCount, imgStoryViewerAvatar, imgStoryViewerPhoto, tvCaption, tvCurrentReaction);
                        } else {
                            DialogUtils.safeDismiss(activeStoryDialog);
                        }
                    }
                    return true;
                }
                return false;
            });
        }

        // Configuration des boutons de réaction émojis
        View.OnClickListener reactionListener = v -> {
            TextView btnEmoji = (TextView) v;
            String emoji = btnEmoji.getText().toString();
            Story currentStory = stories.get(currentStoryIndex[0]);
            boolean success = storyRepository.setStoryReaction(currentStory.getId(), sessionManager.getUserId(), emoji);
            if (success) {
                if (tvCurrentReaction != null) {
                    tvCurrentReaction.setVisibility(View.VISIBLE);
                    tvCurrentReaction.setText(getString(R.string.user_reacted_format, emoji));
                }
                Toasty.success(this, getString(R.string.acceuil_reaction_sent_format, emoji), Toasty.LENGTH_SHORT).show();
            }
        };

        TextView btnHeart = dialogView.findViewById(R.id.btnEmojiHeart);
        TextView btnLaugh = dialogView.findViewById(R.id.btnEmojiLaugh);
        TextView btnLike = dialogView.findViewById(R.id.btnEmojiLike);
        TextView btnWow = dialogView.findViewById(R.id.btnEmojiWow);
        TextView btnSad = dialogView.findViewById(R.id.btnEmojiSad);
        TextView btnAngry = dialogView.findViewById(R.id.btnEmojiAngry);

        if (btnHeart != null) btnHeart.setOnClickListener(reactionListener);
        if (btnLaugh != null) btnLaugh.setOnClickListener(reactionListener);
        if (btnLike != null) btnLike.setOnClickListener(reactionListener);
        if (btnWow != null) btnWow.setOnClickListener(reactionListener);
        if (btnSad != null) btnSad.setOnClickListener(reactionListener);
        if (btnAngry != null) btnAngry.setOnClickListener(reactionListener);

        if (btnSendStoryComment != null && etStoryComment != null) {
            btnSendStoryComment.setOnClickListener(v -> {
                String comment = etStoryComment.getText().toString().trim();
                if (!comment.isEmpty()) {
                    Story currentStory = stories.get(currentStoryIndex[0]);
                    boolean sent = storyRepository.addStoryComment(currentStory.getId(), sessionManager.getUserId(), comment);
                    if (sent) {
                        etStoryComment.setText("");
                        Toasty.success(this, getString(R.string.acceuil_reply_sent), Toasty.LENGTH_SHORT).show();
                    } else {
                        Toasty.error(this, getString(R.string.acceuil_send_error), Toasty.LENGTH_SHORT).show();
                    }
                }
            });
        }

        activeStoryDialog.show();
    }

    private void renderCurrentStory(
            Story story,
            TextView tvAuthorName,
            TextView tvStoryTime,
            TextView tvStoryViewsCount,
            ImageView imgStoryViewerAvatar,
            ImageView imgStoryViewerPhoto,
            TextView tvCaption,
            TextView tvCurrentReaction) {

        if (story == null) return;

        storyRepository.recordStoryView(story.getId(), sessionManager.getUserId());
        int viewsCount = storyRepository.getStoryViewsCount(story.getId());
        if (tvStoryViewsCount != null) {
            tvStoryViewsCount.setText("👁️ " + viewsCount + " vue" + (viewsCount > 1 ? "s" : ""));
            if (story.getUserId() == sessionManager.getUserId()) {
                tvStoryViewsCount.setOnClickListener(v -> showStoryInsightsDialog(story));
            } else {
                tvStoryViewsCount.setOnClickListener(null);
            }
        }

        if (tvAuthorName != null) tvAuthorName.setText(story.getUserName());
        if (tvStoryTime != null) tvStoryTime.setText(formatStoryExpiration(story.getCreatedAt()));
        ImageUtils.loadProfileImage(this, story.getUserAvatar(), imgStoryViewerAvatar);
        ImageUtils.loadFullImage(this, story.getImagePath(), imgStoryViewerPhoto);

        if (story.getCaption() != null && !story.getCaption().trim().isEmpty() && tvCaption != null) {
            tvCaption.setVisibility(View.VISIBLE);
            tvCaption.setText(story.getCaption());
        } else if (tvCaption != null) {
            tvCaption.setVisibility(View.GONE);
        }

        String currentReaction = storyRepository.getStoryReaction(story.getId(), sessionManager.getUserId());
        if (currentReaction != null && tvCurrentReaction != null) {
            tvCurrentReaction.setVisibility(View.VISIBLE);
            tvCurrentReaction.setText(getString(R.string.user_reacted_format, currentReaction));
        } else if (tvCurrentReaction != null) {
            tvCurrentReaction.setVisibility(View.GONE);
        }
    }

    private String formatStoryExpiration(String createdAt) {
        if (createdAt == null || createdAt.trim().isEmpty()) return getString(R.string.story_expires_soon);

        try {
            java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault());
            java.util.Date date = sdf.parse(createdAt);
            if (date == null) return getString(R.string.story_expires_soon);

            long createdMillis = date.getTime();
            long now = System.currentTimeMillis();
            long elapsedMillis = now - createdMillis;
            long totalMillis24h = 24 * 60 * 60 * 1000L;
            long remainingMillis = totalMillis24h - elapsedMillis;

            if (remainingMillis <= 0) {
                return getString(R.string.story_expired);
            }

            long remainingHours = remainingMillis / (60 * 60 * 1000L);
            long remainingMinutes = (remainingMillis % (60 * 60 * 1000L)) / (60 * 1000L);

            if (remainingHours > 0) {
                return getString(R.string.story_expires_hours_mins, remainingHours, remainingMinutes);
            } else {
                return getString(R.string.story_expires_mins, remainingMinutes);
            }
        } catch (Exception e) {
            return getString(R.string.story_expires_soon);
        }
    }

    /**
     * Configure le menu latéral de navigation (DrawerLayout) et gère
     * la sélection des différents éléments du menu.
     */
    private void setupNavigationDrawer(Toolbar toolbar) {
        if (drawerLayout == null || navigationView == null) return;

        drawerToggle = new ActionBarDrawerToggle(
                this, drawerLayout, toolbar, R.string.navigation_drawer_open, R.string.navigation_drawer_close);
        drawerLayout.addDrawerListener(drawerToggle);
        drawerToggle.syncState();
        if (drawerToggle.getDrawerArrowDrawable() != null) {
            drawerToggle.getDrawerArrowDrawable().setColor(Color.WHITE);
        }

        updateNavHeaderData();
        updateDrawerBadges();

        navigationView.setCheckedItem(R.id.nav_home);

        navigationView.setNavigationItemSelectedListener(item -> {
            int id = item.getItemId();
            drawerLayout.closeDrawer(GravityCompat.START);

            if (id == R.id.nav_home) {
                return true;
            } else if (id == R.id.nav_messages) {
                startActivity(new Intent(AcceuilActivity.this, MessageActivity.class));
                return true;
            } else if (id == R.id.nav_calls) {
                startActivity(new Intent(AcceuilActivity.this, CallHistoryActivity.class));
                return true;
            } else if (id == R.id.nav_friends) {
                startActivity(new Intent(AcceuilActivity.this, AmiActivity.class));
                return true;
            } else if (id == R.id.nav_friend_requests) {
                Intent intent = new Intent(AcceuilActivity.this, AmiActivity.class);
                intent.putExtra("open_requests", true);
                startActivity(intent);
                return true;
            } else if (id == R.id.nav_institutions) {
                startActivity(new Intent(AcceuilActivity.this, InstitutionsActivity.class));
                return true;
            } else if (id == R.id.nav_groups) {
                startActivity(new Intent(AcceuilActivity.this, GroupListActivity.class));
                return true;
            } else if (id == R.id.nav_profile) {
                startActivity(new Intent(AcceuilActivity.this, PersonnelProfilActivity.class));
                return true;
            } else if (id == R.id.nav_personal_page) {
                startActivity(new Intent(AcceuilActivity.this, PersonnellePageActivity.class));
                return true;
            } else if (id == R.id.nav_marketplace) {
                startActivity(new Intent(AcceuilActivity.this, MarketplaceActivity.class));
                return true;
            } else if (id == R.id.nav_library) {
                startActivity(new Intent(AcceuilActivity.this, LibraryActivity.class));
                return true;
            } else if (id == R.id.nav_gemini_assistant) {
                startActivity(new Intent(AcceuilActivity.this, GeminiAssistantActivity.class));
                return true;

            } else if (id == R.id.nav_settings) {
                startActivity(new Intent(AcceuilActivity.this, ParametreActivity.class));
                return true;
            } else if (id == R.id.nav_ads) {
                startActivity(new Intent(AcceuilActivity.this, PubliciteActivity.class));
                return true;
            } else if (id == R.id.nav_logout) {
                new AlertDialog.Builder(this)
                        .setTitle(R.string.menu_logout)
                        .setMessage(getString(R.string.dialog_msg_logout_confirm))
                        .setPositiveButton("Oui", (dialog, which) -> performLogout())
                        .setNegativeButton(R.string.cancel, null)
                        .show();
                return true;
            }
            return false;
        });
    }

    private void updateNavHeaderData() {
        if (navigationView == null) return;

        if (navigationView.getHeaderCount() == 0) {
            try {
                navigationView.inflateHeaderView(R.layout.nav_header);
            } catch (Exception ignored) {}
        }

        View headerView = navigationView.getHeaderCount() > 0 ? navigationView.getHeaderView(0) : null;
        if (headerView != null) {
            ImageView navHeaderAvatar = headerView.findViewById(R.id.navHeaderAvatar);
            TextView navHeaderName = headerView.findViewById(R.id.navHeaderName);

            int userId = sessionManager.getUserId();
            User currentUser = userId > 0 ? userRepository.getUserById(userId) : null;
            if (currentUser == null && sessionManager.getEmail() != null) {
                currentUser = userRepository.getUserByIdentifier(sessionManager.getEmail());
            }

            String name = currentUser != null && currentUser.getName() != null && !currentUser.getName().isEmpty() ? currentUser.getName() : sessionManager.getName();
            String profileImage = currentUser != null && currentUser.getProfileImage() != null && !currentUser.getProfileImage().isEmpty() ? currentUser.getProfileImage() : sessionManager.getProfileImage();

            if (navHeaderName != null) {
                navHeaderName.setText(name != null && !name.isEmpty() ? name : getString(R.string.default_user));
            }
            if (navHeaderAvatar != null) {
                if (profileImage != null && !profileImage.trim().isEmpty()) {
                    ImageUtils.loadProfileImage(this, profileImage, navHeaderAvatar);
                } else {
                    navHeaderAvatar.setImageResource(R.drawable.ic_profile);
                }
                navHeaderAvatar.setOnClickListener(v -> {
                    String imgToPreview = profileImage;
                    if (imgToPreview != null && !imgToPreview.trim().isEmpty()) {
                        showImagePreviewDialog(imgToPreview);
                    }
                });
            }
        }
    }

    private void updateDrawerBadges() {
        if (navigationView == null) return;
        new Thread(() -> {
            int totalUnreadMessages = 0;
            int pendingRequests = 0;

            try {
                ConversationRepository convRepo = new ConversationRepository(this);
                List<ConversationItem> convs = convRepo.getConversations(sessionManager.getUserId());
                for (ConversationItem item : convs) {
                    totalUnreadMessages += item.getUnreadCount();
                }
            } catch (Exception ignored) {
            }

            try {
                FriendRepository friendRepo = new FriendRepository(this);
                pendingRequests = friendRepo.getPendingRequests(sessionManager.getUserId()).size();
            } catch (Exception ignored) {
            }

            final int finalTotalUnreadMessages = totalUnreadMessages;
            final int finalPendingRequests = pendingRequests;

            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || navigationView == null) return;
                Menu menu = navigationView.getMenu();

                MenuItem itemMessages = menu.findItem(R.id.nav_messages);
                if (itemMessages != null) {
                    String title = getString(R.string.menu_messages);
                    if (finalTotalUnreadMessages > 0) {
                        title += " (" + finalTotalUnreadMessages + ")";
                    }
                    itemMessages.setTitle(title);
                }

                MenuItem itemFriends = menu.findItem(R.id.nav_friends);
                if (itemFriends != null) {
                    itemFriends.setTitle(getString(R.string.menu_my_friends));
                }

                MenuItem itemFriendRequests = menu.findItem(R.id.nav_friend_requests);
                if (itemFriendRequests != null) {
                    String title = getString(R.string.menu_friend_requests);
                    if (finalPendingRequests > 0) {
                        title += " (" + finalPendingRequests + ")";
                    }
                    itemFriendRequests.setTitle(title);
                }
            });
        }).start();
    }

    private void performLogout() {
        int currentUserId = sessionManager.getUserId();
        td.teladoum.baobab.repositories.AuthRepository.performLogoutCleanup(this, currentUserId);
        sessionManager.logout();

        Intent intent = new Intent(AcceuilActivity.this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void checkPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 101);
            }
        }
    }

    private boolean isLoadingMorePosts = false;

    /**
     * Configure le RecyclerView principal pour l'affichage des publications (posts)
     * du fil d'actualité ainsi que le comportement de la barre de navigation au défilement.
     */
    private void setupRecyclerView() {
        LinearLayoutManager layoutManager = new LinearLayoutManager(this);
        rvPosts.setLayoutManager(layoutManager);
        rvPosts.setHasFixedSize(true);
        rvPosts.setNestedScrollingEnabled(false);

        View bottomNav = findViewById(R.id.layoutBottomNavContainer);
        NestedScrollView nestedScrollView = findViewById(R.id.nestedScrollView);
        if (nestedScrollView != null) {
            nestedScrollView.setOnScrollChangeListener((NestedScrollView v, int scrollX, int scrollY, int oldScrollX, int oldScrollY) -> {
                if (bottomNav != null) {
                    int dy = scrollY - oldScrollY;
                    if (dy > 12 && bottomNav.getTranslationY() == 0) {
                        bottomNav.animate().translationY(bottomNav.getHeight() + 50).setDuration(200).start();
                    } else if (dy < -12 && bottomNav.getTranslationY() != 0) {
                        bottomNav.animate().translationY(0).setDuration(200).start();
                    }
                }

                if (v.getChildAt(0) != null) {
                    if (scrollY >= (v.getChildAt(0).getMeasuredHeight() - v.getMeasuredHeight() - 500)) {
                        if (!isLoadingMorePosts && PostRepository.hasMorePosts()) {
                            isLoadingMorePosts = true;
                            PostRepository.loadNextPage(AcceuilActivity.this, 20, () -> {
                                loadPosts();
                                rvPosts.postDelayed(() -> isLoadingMorePosts = false, 500);
                            });
                        }
                    }
                }
            });
        }

        postAdapter = new PostAdapter(new ArrayList<>(postList), sessionManager.getUserId(),
                new PostAdapter.OnPostClickListener() {
                    @Override
                    public void onLikeClick(Post post) {
                        if (post == null) return;
                        long postId = post.getId();
                        int userId = sessionManager.getUserId();
                        boolean nowLiked = postRepository.toggleLikePost((int) postId, userId);
                        loadPosts();
                        if (postAdapter != null) {
                            postAdapter.refreshPostReactions(postId);
                        }
                        android.util.Log.d(
                                "BAOBAB_LIKE",
                                "Post : " + postId
                                        + " | J'aime actuel : " + nowLiked
                        );
                    }

                    @Override
                    public void onReactionClick(Post post, String reactionType) {
                        if (post == null) return;
                        postRepository.setPostReaction(post.getId(), sessionManager.getUserId(), reactionType);
                        loadPosts();
                        if (postAdapter != null) {
                            postAdapter.refreshPostReactions(post.getId());
                        }
                    }

                    @Override
                    public void onCommentClick(Post post) {
                        Intent intent = new Intent(AcceuilActivity.this, CommenterActivity.class);
                        intent.putExtra("post_id", post.getId());
                        startActivity(intent);
                    }

                    @Override
                    public void onShareClick(Post post) {
                        postRepository.recordPostShare(post.getId(), sessionManager.getUserId());
                        td.teladoum.baobab.helpers.PostShareHelper.share(AcceuilActivity.this, post);
                        loadPosts();
                    }

                    @Override
                    public void onReportClick(Post post) {
                        final EditText etReason = new EditText(AcceuilActivity.this);
                        etReason.setHint(getString(R.string.hint_report_reason));
                        new AlertDialog.Builder(AcceuilActivity.this)
                                .setTitle(getString(R.string.dialog_title_report_publication))
                                .setMessage(getString(R.string.dialog_msg_report_publication))
                                .setView(etReason)
                                .setPositiveButton(getString(R.string.comment_action_report), (dialog, which) -> {
                                    String reason = etReason.getText().toString().trim();
                                    boolean reported = postRepository.reportPost(post.getId(), sessionManager.getUserId(), reason);
                                    if (reported) {
                                        Toasty.success(AcceuilActivity.this, getString(R.string.acceuil_post_reported), Toasty.LENGTH_SHORT).show();
                                    } else {
                                        Toasty.error(AcceuilActivity.this, getString(R.string.acceuil_report_error), Toasty.LENGTH_SHORT).show();
                                    }
                                })
                                .setNegativeButton(getString(R.string.cancel), null)
                                .show();
                    }

                    @Override
                    public void onEditClick(Post post) {
                        showEditPostDialog(post);
                    }

                    @Override
                    public void onDeleteClick(Post post) {
                        showDeletePostDialog(post);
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

        rvPosts.setAdapter(postAdapter);
    }

    private void openGooglePlayStore() {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + getPackageName()));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (Exception e) {
            try {
                Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=" + getPackageName()));
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(intent);
            } catch (Exception ignored) {
                Toasty.error(this, getString(R.string.acceuil_playstore_error), Toasty.LENGTH_SHORT).show();
            }
        }
    }

    private void listenToAnnouncementState() {
        TextView tvAppAnnouncement = findViewById(R.id.tvAppAnnouncement);
        if (tvAppAnnouncement == null) return;

        versionRef = com.google.firebase.database.FirebaseDatabase.getInstance().getReference("app_update_version");
        versionListener = new com.google.firebase.database.ValueEventListener() {
            @Override
            public void onDataChange(@NonNull com.google.firebase.database.DataSnapshot versionSnapshot) {
                Long requiredVersionObj = versionSnapshot.getValue(Long.class);
                int requiredVersion = requiredVersionObj != null ? requiredVersionObj.intValue() : 0;
                int installedVersion = 1;
                try {
                    installedVersion = getPackageManager().getPackageInfo(getPackageName(), 0).versionCode;
                } catch (Exception ignored) {}

                final boolean isUpToDate = installedVersion >= requiredVersion && requiredVersion > 0;

                announcementRef = com.google.firebase.database.FirebaseDatabase.getInstance().getReference("app_announcement");
                announcementListener = new com.google.firebase.database.ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull com.google.firebase.database.DataSnapshot snapshot) {
                        String announcement = null;
                        long timestamp = 0;
                        if (snapshot.hasChild("text")) {
                            announcement = snapshot.child("text").getValue(String.class);
                            Long ts = snapshot.child("timestamp").getValue(Long.class);
                            if (ts != null) timestamp = ts;
                        } else {
                            announcement = snapshot.getValue(String.class);
                        }

                        long THREE_DAYS_MS = 3 * 24 * 60 * 60 * 1000L;
                        if (timestamp > 0 && (System.currentTimeMillis() - timestamp) > THREE_DAYS_MS) {
                            snapshot.getRef().removeValue();
                            announcement = null;
                        }

                        if (announcement != null && !announcement.trim().isEmpty()) {
                            String todayDate = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(new java.util.Date());
                            int annHash = announcement.hashCode();

                            android.content.SharedPreferences prefs = getSharedPreferences("AnnouncementPrefs", MODE_PRIVATE);
                            String savedDate = prefs.getString("seen_date", "");
                            int savedHash = prefs.getInt("seen_hash", 0);
                            boolean dismissedToday = prefs.getBoolean("dismissed_today", false);

                            if (todayDate.equals(savedDate) && savedHash == annHash && dismissedToday) {
                                tvAppAnnouncement.setVisibility(View.GONE);
                                return;
                            }

                            String fullText = announcement + "\n👉 Cliquez ici pour mettre à jour sur Google Play";
                            tvAppAnnouncement.setText(fullText);
                            tvAppAnnouncement.setVisibility(View.VISIBLE);
                            tvAppAnnouncement.setOnClickListener(v -> openGooglePlayStore());

                            new Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
                                if (tvAppAnnouncement != null) {
                                    tvAppAnnouncement.setVisibility(View.GONE);
                                    prefs.edit()
                                            .putString("seen_date", todayDate)
                                            .putInt("seen_hash", annHash)
                                            .putBoolean("dismissed_today", true)
                                            .apply();
                                }
                            }, 30000);
                        } else if (!isUpToDate && requiredVersion > 0) {
                            String fullText = "Une nouvelle version de BaobabTD est disponible !\n👉 Cliquez ici pour mettre à jour sur Google Play";
                            tvAppAnnouncement.setText(fullText);
                            tvAppAnnouncement.setVisibility(View.VISIBLE);
                            tvAppAnnouncement.setOnClickListener(v -> openGooglePlayStore());
                        } else {
                            tvAppAnnouncement.setVisibility(View.GONE);
                        }
                    }

                    @Override
                    public void onCancelled(@NonNull com.google.firebase.database.DatabaseError error) {
                        if (tvAppAnnouncement != null) {
                            tvAppAnnouncement.setVisibility(View.GONE);
                        }
                    }
                };
                announcementRef.addValueEventListener(announcementListener);
            }

            @Override
            public void onCancelled(@NonNull com.google.firebase.database.DatabaseError error) {
            }
        };
        versionRef.addValueEventListener(versionListener);
    }

    private void loadCurrentUserAvatar() {
        int userId = sessionManager.getUserId();
        User user = userId > 0 ? userRepository.getUserById(userId) : null;
        if (user == null && sessionManager.getEmail() != null) {
            user = userRepository.getUserByIdentifier(sessionManager.getEmail());
        }
        String profileImage = user != null ? user.getProfileImage() : null;
        if (profileImage == null || profileImage.trim().isEmpty()) {
            profileImage = sessionManager.getProfileImage();
        }

        if (profileImage != null && !profileImage.trim().isEmpty() && imgUserAvatar != null) {
            ImageUtils.loadProfileImage(this, profileImage, imgUserAvatar);
        } else if (imgUserAvatar != null) {
            imgUserAvatar.setImageResource(R.drawable.ic_profile);
        }

        if (storyAdapter != null) {
            storyAdapter.setCurrentUserAvatar(profileImage);
            storyAdapter.notifyDataSetChanged();
        }

        updateNavHeaderData();

        if (userId > 0 || (sessionManager.getEmail() != null && !sessionManager.getEmail().isEmpty())) {
            FirebaseHelper.getInstance().getRealtimeDb().getReference("users")
                    .addListenerForSingleValueEvent(new com.google.firebase.database.ValueEventListener() {
                        @Override
                        public void onDataChange(com.google.firebase.database.DataSnapshot snapshot) {
                            for (com.google.firebase.database.DataSnapshot snap : snapshot.getChildren()) {
                                User cloudUser = snap.getValue(User.class);
                                if (cloudUser != null) {
                                    if (cloudUser.getId() == userId || (cloudUser.getEmail() != null && cloudUser.getEmail().equalsIgnoreCase(sessionManager.getEmail()))) {
                                        if (cloudUser.getProfileImage() != null && !cloudUser.getProfileImage().trim().isEmpty()) {
                                            String cloudImg = cloudUser.getProfileImage();
                                            sessionManager.setProfileImage(cloudImg);
                                            runOnUiThread(() -> {
                                                if (imgUserAvatar != null) {
                                                    ImageUtils.loadProfileImage(AcceuilActivity.this, cloudImg, imgUserAvatar);
                                                }
                                                updateNavHeaderData();
                                                if (storyAdapter != null) {
                                                    storyAdapter.setCurrentUserAvatar(cloudImg);
                                                    storyAdapter.notifyDataSetChanged();
                                                }
                                            });
                                        }
                                        break;
                                    }
                                }
                            }
                        }

                        @Override
                        public void onCancelled(com.google.firebase.database.DatabaseError error) {}
                    });
        }
    }

    /**
     * Affiche un sélecteur d'options pour joindre des photos (simple ou multiple)
     * ou des vidéos à une publication.
     */
    private void showPostMediaSelectionOptions() {
        String[] options = {
                getString(R.string.dialog_option_take_photo),
                getString(R.string.dialog_option_record_video),
                getString(R.string.dialog_option_choose_photo),
                getString(R.string.dialog_option_multiple_photos)
        };
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.dialog_title_attach_photo))
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        if (td.teladoum.baobab.utils.CameraHelper.checkAndRequestCameraPermission(this)) {
                            launchCameraForPost();
                        }
                    } else if (which == 1) {
                        if (td.teladoum.baobab.utils.CameraHelper.checkAndRequestCameraPermission(this)) {
                            launchVideoRecordingForPost();
                        }
                    } else if (which == 2) {
                        launchPostImageCropper();
                    } else if (which == 3) {
                        Intent intent = new Intent(Intent.ACTION_PICK);
                        intent.setDataAndType(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/*");
                        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                        intent.putExtra(android.provider.DocumentsContract.EXTRA_INITIAL_URI, android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
                        multiplePostImagePickerLauncher.launch(intent);
                    }
                })
                .show();
    }

    /**
     * Valide et publie une nouvelle publication (texte, photos ou vidéo)
     * sur le fil d'actualité via le ViewModel.
     */
    private void publishPost() {
        String content = etPostContent.getText().toString().trim();

        if (content.isEmpty() && selectedPostImageUris.isEmpty() && selectedPostImageUri == null && selectedPostVideoUri == null) {
            Toasty.warning(this, getString(R.string.acceuil_empty_post_warning), Toasty.LENGTH_SHORT).show();
            return;
        }

        td.teladoum.baobab.helpers.AnalyticsHelper.logPostCreated(this, selectedPostImageUri != null || !selectedPostImageUris.isEmpty(), selectedPostVideoUri != null);

        boolean isSensitive = cbIsSensitive != null && cbIsSensitive.isChecked();

        acceuilViewModel.publishNewPost(
                sessionManager.getUserId(),
                content,
                selectedPostImageUris,
                selectedPostImageUri,
                selectedPostVideoUri,
                isSensitive
        );
    }

    private void showVideoPlayerDialog(String videoPath) {
        if (videoPath == null || videoPath.trim().isEmpty()) return;
        Intent intent = new Intent(this, VideoPlayerActivity.class);
        intent.putExtra("video_url", videoPath);
        intent.putExtra("video_title", "Vidéo de la publication");
        startActivity(intent);
    }

    private void loadPosts() {
        if (postRepository == null) {
            postRepository = new PostRepository(this);
        }
        if (sessionManager == null) {
            sessionManager = new SessionManager(this);
        }
        List<Post> newPosts = postRepository.getAllPosts(sessionManager.getUserId());
        fullPostList.clear();
        fullPostList.addAll(newPosts);

        postList.clear();
        postList.addAll(newPosts);
        postAdapter.updatePosts(postList);
    }

    /**
     * Filtre le fil d'actualités par hashtag (#) ou mot-clé.
     * @param tag Le hashtag ou mot-clé sélectionné.
     */
    public void filterPostsByTag(String tag) {
        filterPosts(tag);
    }

    private void filterPosts(String query) {
        if (query == null || query.trim().isEmpty()) {
            postList.clear();
            postList.addAll(fullPostList);
            postAdapter.updatePosts(postList);
            return;
        }

        String lower = query.toLowerCase().trim();
        List<Post> filtered = new ArrayList<>();
        for (Post p : fullPostList) {
            if ((p.getContent() != null && p.getContent().toLowerCase().contains(lower)) ||
                    (p.getAuthorName() != null && p.getAuthorName().toLowerCase().contains(lower))) {
                filtered.add(p);
            }
        }

        postList.clear();
        postList.addAll(filtered);
        postAdapter.updatePosts(postList);
    }

    private void showEditPostDialog(Post post) {
        if (!TimeUtils.isWithinHours(post.getCreatedAt(), 10)) {
            Toasty.warning(this, getString(R.string.acceuil_edit_time_limit), Toasty.LENGTH_SHORT).show();
            return;
        }

        android.widget.LinearLayout container = new android.widget.LinearLayout(this);
        container.setOrientation(android.widget.LinearLayout.VERTICAL);
        container.setPadding(32, 16, 32, 16);

        EditText etEditContent = new EditText(this);
        etEditContent.setHint("Modifier le texte...");
        etEditContent.setText(post.getContent());
        container.addView(etEditContent);

        final String[] updatedImagePath = new String[]{post.getImagePath()};

        if (post.getImagePath() != null && !post.getImagePath().isEmpty()) {
            ImageView imgPreview = new ImageView(this);
            android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams(
                    android.widget.LinearLayout.LayoutParams.MATCH_PARENT, 300);
            lp.topMargin = 16;
            imgPreview.setLayoutParams(lp);
            ImageUtils.loadFullImage(this, post.getImagePath(), imgPreview);
            container.addView(imgPreview);

            Button btnRemoveImg = new Button(this);
            btnRemoveImg.setText(R.string.remove_photo);
            btnRemoveImg.setOnClickListener(v -> {
                updatedImagePath[0] = null;
                imgPreview.setVisibility(View.GONE);
                btnRemoveImg.setVisibility(View.GONE);
            });
            container.addView(btnRemoveImg);
        }

        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.dialog_title_edit_publication))
                .setView(container)
                .setPositiveButton("Enregistrer", (dialog, which) -> {
                    String newText = etEditContent.getText().toString().trim();
                    boolean updated = postRepository.updatePost(post.getId(), sessionManager.getUserId(), newText, updatedImagePath[0]);
                    if (updated) {
                        Toasty.success(AcceuilActivity.this, getString(R.string.acceuil_post_modified), Toasty.LENGTH_SHORT).show();
                        loadPosts();
                    } else {
                        Toasty.error(AcceuilActivity.this, getString(R.string.acceuil_edit_error), Toasty.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Annuler", null)
                .show();
    }

    private void showDeletePostDialog(Post post) {
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.dialog_title_delete_publication))
                .setMessage(getString(R.string.dialog_msg_delete_publication))
                .setPositiveButton("Supprimer", (dialog, which) -> {
                    boolean deleted = postRepository.deletePost(post.getId(), sessionManager.getUserId());
                    if (deleted) {
                        Toasty.success(AcceuilActivity.this, getString(R.string.acceuil_post_deleted), Toasty.LENGTH_SHORT).show();
                        loadPosts();
                    } else {
                        Toasty.warning(AcceuilActivity.this, getString(R.string.acceuil_delete_error), Toasty.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Annuler", null)
                .show();
    }

    private void showImagePreviewDialog(String imagePath) {
        if (imagePath == null || imagePath.trim().isEmpty()) return;
        List<String> list = new ArrayList<>();
        list.add(imagePath);
        showImagePreviewDialogHelper(list, null, imagePath);
    }

    private void showImagePreviewDialog(Post post) {
        if (post == null) return;
        List<String> imageList = post.getImageList();
        if (imageList.isEmpty() && post.getImagePath() != null && !post.getImagePath().trim().isEmpty() && !post.getImagePath().equalsIgnoreCase("null")) {
            imageList.add(post.getImagePath().trim());
        }
        if (imageList.isEmpty()) {
            if (post.getVideoPath() != null && !post.getVideoPath().trim().isEmpty()) {
                showVideoPlayerDialog(post.getVideoPath());
            }
            return;
        }
        showImagePreviewDialogHelper(imageList, post, null);
    }

    private void showImagePreviewDialogHelper(List<String> imageList, Post post, String singleImagePath) {
        dismissActiveDialogs();

        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_image_preview, null);
        androidx.viewpager2.widget.ViewPager2 viewPagerPreview = dialogView.findViewById(R.id.viewPagerPreview);
        ImageView imgEnlarged = dialogView.findViewById(R.id.imgEnlarged);
        TextView tvPageIndicator = dialogView.findViewById(R.id.tvPageIndicator);
        ImageButton ibClose = dialogView.findViewById(R.id.ibClosePreview);
        ImageButton ibShare = dialogView.findViewById(R.id.ibSharePreview);
        ImageButton ibDownload = dialogView.findViewById(R.id.ibDownloadPreview);

        if (ibClose != null) ibClose.bringToFront();
        if (ibShare != null) {
            ibShare.bringToFront();
            ibShare.setOnClickListener(v -> {
                String targetPath = null;
                if (imageList.size() > 1 && viewPagerPreview != null) {
                    int currentItem = viewPagerPreview.getCurrentItem();
                    if (currentItem < imageList.size()) targetPath = imageList.get(currentItem);
                } else if (!imageList.isEmpty()) {
                    targetPath = imageList.get(0);
                } else if (singleImagePath != null) {
                    targetPath = singleImagePath;
                }
                Intent shareIntent = new Intent(Intent.ACTION_SEND);
                shareIntent.setType("text/plain");
                shareIntent.putExtra(Intent.EXTRA_TEXT, "Regarde cette image sur BaobabTD : " + (targetPath != null ? targetPath : ""));
                startActivity(Intent.createChooser(shareIntent, getString(R.string.share_via)));
            });
        }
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
                if (post != null && post.getUserId() == sessionManager.getUserId()) {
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
                    if (post != null && post.getUserId() == sessionManager.getUserId()) {
                        showAuthorPostImageOptionsDialog(imageList.isEmpty() ? null : imageList.get(0), post);
                        return true;
                    }
                    return false;
                });
            }
        }

        View layoutPreviewBottom = dialogView.findViewById(R.id.layoutPreviewBottom);
        TextView tvPreviewAuthorName = dialogView.findViewById(R.id.tvPreviewAuthorName);
        TextView tvPreviewStats = dialogView.findViewById(R.id.tvPreviewStats);
        TextView tvPreviewReaction = dialogView.findViewById(R.id.tvPreviewReaction);

        View layoutPreviewPostActions = dialogView.findViewById(R.id.layoutPreviewPostActions);

        if (post != null) {
            if (layoutPreviewPostActions != null) layoutPreviewPostActions.setVisibility(View.VISIBLE);

            Button btnLikePreview = dialogView.findViewById(R.id.btnLikePreview);
            Button btnCommentPreview = dialogView.findViewById(R.id.btnCommentPreview);
            Button btnSharePreviewAction = dialogView.findViewById(R.id.btnSharePreviewAction);

            if (btnLikePreview != null) {
                btnLikePreview.setText(post.isLikedByCurrentUser() ? getString(R.string.btn_liked) : getString(R.string.btn_like_action));
                btnLikePreview.setOnClickListener(v -> {
                    boolean nowLiked = postRepository.toggleLikePost(post.getId(), sessionManager.getUserId());
                    btnLikePreview.setText(nowLiked ? getString(R.string.btn_liked) : getString(R.string.btn_like_action));
                    Toasty.success(this, getString(R.string.toast_reaction_updated), Toast.LENGTH_SHORT).show();

                    loadPosts();
                    if (postAdapter != null) {
                        postAdapter.refreshPostReactions(post.getId());
                    }

                    if (tvPreviewStats != null) {
                        int newLikesCount = PostRepository.getLikesCountForPost(post.getId());
                        String stats = "👍 " + newLikesCount + "    💬 " + post.getCommentsCount() + "    ↪️ " + post.getSharesCount();
                        tvPreviewStats.setText(stats);
                    }

                    if (tvPreviewReaction != null) {
                        if (nowLiked) {
                            tvPreviewReaction.setVisibility(View.VISIBLE);
                            tvPreviewReaction.setText("👍");
                            tvPreviewReaction.setBackgroundTintList(android.content.res.ColorStateList.valueOf(ContextCompat.getColor(this, R.color.text_color_bleu)));
                        } else {
                            tvPreviewReaction.setVisibility(View.GONE);
                        }
                    }
                });
            }

            if (btnSharePreviewAction != null) {
                btnSharePreviewAction.setOnClickListener(v -> {
                    postRepository.recordPostShare(post.getId(), sessionManager.getUserId());
                    Intent shareIntent = new Intent(Intent.ACTION_SEND);
                    shareIntent.setType("text/plain");
                    shareIntent.putExtra(Intent.EXTRA_TEXT,
                            td.teladoum.baobab.helpers.PostShareHelper.getPostUrl(post.getId()));
                    startActivity(Intent.createChooser(shareIntent, getString(R.string.share_via)));
                });
            }

            if (btnCommentPreview != null) {
                btnCommentPreview.setText(getString(R.string.btn_comment_count, post.getCommentsCount()));
                btnCommentPreview.setOnClickListener(v -> {
                    DialogUtils.safeDismiss(activeImageDialog);
                    Intent intent = new Intent(this, CommenterActivity.class);
                    intent.putExtra("post_id", post.getId());
                    startActivity(intent);
                });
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
                        tintColor = Color.RED;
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
                        tintColor = Color.RED;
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
        } else {
            if (layoutPreviewPostActions != null) layoutPreviewPostActions.setVisibility(View.GONE);

            if (layoutPreviewBottom != null) {
                layoutPreviewBottom.setVisibility(View.VISIBLE);
                if (tvPreviewAuthorName != null) tvPreviewAuthorName.setVisibility(View.GONE);
                if (tvPreviewStats != null) tvPreviewStats.setVisibility(View.GONE);
                if (tvPreviewReaction != null) tvPreviewReaction.setVisibility(View.GONE);
            }

            if (imgEnlarged != null) {
                ImageUtils.enablePinchToZoom(imgEnlarged);
                imgEnlarged.setOnLongClickListener(v -> {
                    showImageOptionsDialog(singleImagePath, () -> {
                        Toasty.success(this, "Photo supprimée", Toast.LENGTH_SHORT).show();
                        DialogUtils.safeDismiss(activeImageDialog);
                    });
                    return true;
                });
            }
        }

        activeImageDialog = new AlertDialog.Builder(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
                .setView(dialogView)
                .create();

        if (ibClose != null) {
            ibClose.bringToFront();
            ibClose.setOnClickListener(v -> DialogUtils.safeDismiss(activeImageDialog));
        }
        activeImageDialog.setOnDismissListener(d -> {
            activeImageDialog = null;
            loadPosts();
        });
        activeImageDialog.show();
    }

    private void showAuthorPostImageOptionsDialog(String imagePath, Post post) {
        if (post == null || post.getUserId() != sessionManager.getUserId()) return;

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
                            userRepository.updateUserProfileImage(sessionManager.getUserId(), imagePath);
                            sessionManager.setProfileImage(imagePath);
                            Toasty.success(this, "Photo de profil mise à jour avec succès !", Toast.LENGTH_SHORT).show();
                        }
                    } else if (which == 1) {
                        if (imagePath != null && !imagePath.trim().isEmpty()) {
                            StoryRepository storyRepo = new StoryRepository(this);
                            boolean success = storyRepo.createStory(sessionManager.getUserId(), imagePath, "");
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
                                    postRepository.deletePost(post.getId(), sessionManager.getUserId());
                                    Toasty.success(this, "Publication supprimée", Toast.LENGTH_SHORT).show();
                                    DialogUtils.safeDismiss(activeImageDialog);
                                    loadPosts();
                                })
                                .setNegativeButton("Annuler", null)
                                .show();
                    }
                })
                .show();
    }

    private void showImageOptionsDialog(String imagePath, Runnable onDelete) {
        CharSequence[] options = onDelete != null ?
                new CharSequence[]{"Définir comme photo de profil", "Publier en story", "Supprimer"} :
                new CharSequence[]{"Définir comme photo de profil", "Publier en story"};

        new AlertDialog.Builder(this)
                .setTitle("Options de la photo")
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        if (imagePath != null && !imagePath.trim().isEmpty()) {
                            userRepository.updateUserProfileImage(sessionManager.getUserId(), imagePath);
                            sessionManager.setProfileImage(imagePath);
                            Toasty.success(this, "Photo de profil mise à jour avec succès !", Toast.LENGTH_SHORT).show();
                        }
                    } else if (which == 1) {
                        if (imagePath != null && !imagePath.trim().isEmpty()) {
                            StoryRepository storyRepo = new StoryRepository(this);
                            boolean success = storyRepo.createStory(sessionManager.getUserId(), imagePath, "");
                            if (success) {
                                Toasty.success(this, "Photo publiée en story avec succès !", Toast.LENGTH_SHORT).show();
                            } else {
                                Toasty.error(this, "Erreur lors de la publication en story", Toast.LENGTH_SHORT).show();
                            }
                        }
                    } else if (which == 2 && onDelete != null) {
                        new AlertDialog.Builder(this)
                                .setTitle(getString(R.string.dialog_title_delete_photo))
                                .setMessage(getString(R.string.dialog_msg_delete_photo))
                                .setPositiveButton("Supprimer", (d, w) -> {
                                    onDelete.run();
                                })
                                .setNegativeButton("Annuler", null)
                                .show();
                    }
                })
                .show();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.main_menu, menu);

        MenuItem searchItem = menu.findItem(R.id.action_search);
        if (searchItem != null) {
            SearchView searchView = (SearchView) searchItem.getActionView();
            if (searchView != null) {
                searchView.setQueryHint(getString(R.string.hint_search_post));
                searchView.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
                    @Override
                    public boolean onQueryTextSubmit(String query) {
                        filterPosts(query);
                        return true;
                    }

                    @Override
                    public boolean onQueryTextChange(String newText) {
                        filterPosts(newText);
                        return true;
                    }
                });
            }
        }

        MenuItem messageItem = menu.findItem(R.id.action_messages);
        if (messageItem != null) {
            View actionView = messageItem.getActionView();
            if (actionView != null) {
                tvMessageBadge = actionView.findViewById(R.id.tvMessageBadge);
                actionView.setOnClickListener(v -> {
                    startActivity(new Intent(AcceuilActivity.this, MessageActivity.class));
                });
            }
        }

        MenuItem notificationItem = menu.findItem(R.id.action_notifications);
        if (notificationItem != null) {
            View actionView = notificationItem.getActionView();
            if (actionView != null) {
                tvNotificationBadge = actionView.findViewById(R.id.tvNotificationBadge);
                actionView.setOnClickListener(v -> {
                    // Ne pas marquer les notifications comme lues avant leur consultation.
                    startActivity(new Intent(AcceuilActivity.this, NotificationActivity.class));
                });
            }
        }
        updateNotificationBadge();

        return true;
    }

    private void updateNotificationBadge() {
        if (sessionManager == null) return;
        int currentUserId = sessionManager.getUserId();
        if (currentUserId <= 0) return;

        if (notificationRepository != null) {
            notificationRepository.loadNotificationsFromCloud(currentUserId, () -> {
                runOnUiThread(() -> {
                    int unreadNotifs = notificationRepository.getUnreadNotificationCount(currentUserId);
                    int unreadMessages = conversationRepository != null ? conversationRepository.getTotalUnreadCount(currentUserId) : 0;
                    updateBadgeViews(unreadNotifs, unreadMessages);
                });
            });
        }
        if (conversationRepository != null) {
            conversationRepository.syncConversationsFromCloud(currentUserId, () -> {
                runOnUiThread(() -> {
                    int unreadNotifs = notificationRepository != null ? notificationRepository.getUnreadNotificationCount(currentUserId) : 0;
                    int unreadMessages = conversationRepository.getTotalUnreadCount(currentUserId);
                    updateBadgeViews(unreadNotifs, unreadMessages);
                });
            });
        }

        int unreadNotifs = notificationRepository != null ? notificationRepository.getUnreadNotificationCount(currentUserId) : 0;
        int unreadMessages = conversationRepository != null ? conversationRepository.getTotalUnreadCount(currentUserId) : 0;
        updateBadgeViews(unreadNotifs, unreadMessages);
    }

    private void updateBadgeViews(int unreadNotifs, int unreadMessages) {
        if (tvNotificationBadge != null) {
            if (unreadNotifs > 0) {
                tvNotificationBadge.setVisibility(View.VISIBLE);
                tvNotificationBadge.setText(unreadNotifs > 9 ? "9+" : String.valueOf(unreadNotifs));
            } else {
                tvNotificationBadge.setVisibility(View.GONE);
            }
        }

        if (tvMessageBadge != null) {
            if (unreadMessages > 0) {
                tvMessageBadge.setVisibility(View.VISIBLE);
                tvMessageBadge.setText(unreadMessages > 9 ? "9+" : String.valueOf(unreadMessages));
            } else {
                tvMessageBadge.setVisibility(View.GONE);
            }
        }

        int totalUnread = unreadNotifs + unreadMessages;
        NotificationHelper.updateAppBadge(this, totalUnread);
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (drawerToggle != null && drawerToggle.onOptionsItemSelected(item)) {
            return true;
        }

        int id = item.getItemId();
        if (id == R.id.action_notifications) {
            // L'ouverture de l'ecran ne change pas l'etat de lecture.
            startActivity(new Intent(AcceuilActivity.this, NotificationActivity.class));
            return true;
        } else if (id == R.id.action_messages) {
            startActivity(new Intent(AcceuilActivity.this, MessageActivity.class));
            return true;
        } else if (id == R.id.action_friends) {
            startActivity(new Intent(AcceuilActivity.this, AmiActivity.class));
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private static boolean isEmailCheckPrompted = false;

    /**
     * Vérifie si l'adresse e-mail de l'utilisateur actuel est vérifiée
     * et affiche une alerte si nécessaire.
     */
    private void checkEmailVerification() {
        com.google.firebase.auth.FirebaseUser fbUser = FirebaseHelper.getInstance().getAuth().getCurrentUser();
        if (fbUser == null || fbUser.getEmail() == null) return;

        String email = fbUser.getEmail();
        if (email.startsWith("phone_") || email.startsWith("fb_")) return;

        if (fbUser.isEmailVerified()) return;

        fbUser.reload().addOnCompleteListener(task -> {
            if (isFinishing() || isDestroyed()) return;

            if (fbUser.isEmailVerified()) {
                return;
            }

            if (isEmailCheckPrompted) return;

            isEmailCheckPrompted = true;
            new AlertDialog.Builder(this)
                    .setTitle(getString(R.string.dialog_title_email_verification_required))
                    .setMessage(getString(R.string.dialog_msg_email_verification_required, email))
                    .setPositiveButton("Renvoyer l'e-mail", (dialog, which) -> {
                        fbUser.sendEmailVerification();
                        Toasty.success(this, getString(R.string.acceuil_email_verification_resent), Toasty.LENGTH_SHORT).show();
                    })
                    .setNeutralButton("J'ai vérifié", (dialog, which) -> {
                        fbUser.reload().addOnCompleteListener(reloadTask -> {
                            if (fbUser.isEmailVerified()) {
                                Toasty.success(this, getString(R.string.acceuil_email_verified), Toasty.LENGTH_SHORT).show();
                            } else {
                                Toasty.warning(this, getString(R.string.acceuil_email_not_verified), Toasty.LENGTH_SHORT).show();
                            }
                        });
                    })
                    .setNegativeButton("Plus tard", null)
                    .show();
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        td.teladoum.baobab.helpers.BottomNavigationHelper.setupBottomNavigation(this, td.teladoum.baobab.helpers.BottomNavigationHelper.TAB_HOME);
        checkEmailVerification();
        checkAndSyncOfflineData();
        loadPosts();
        new FriendRepository(this).syncCloseFriendsFromCloud(this::loadStories);
        updateNotificationBadge();
        loadCurrentUserAvatar();
        android.widget.FrameLayout adBannerContainer = findViewById(R.id.adBannerContainer);
        AdMobManager.resumeBannerAd(adBannerContainer);
        if (adBannerContainer != null && adBannerContainer.getChildCount() == 0) {
            AdMobManager.loadBannerAd(this, adBannerContainer);
        }
        updateNavHeaderData();
        updateDrawerBadges();
        if (navigationView != null) {
            navigationView.setCheckedItem(R.id.nav_home);
        }
    }

    private void checkAndSyncOfflineData() {
        if (PostRepository.isNetworkAvailable(this)) {
            int postsSynced = PostRepository.syncPendingPosts(this);
            int messagesSynced = MessageRepository.syncPendingMessages(this);
            if (postsSynced > 0 || messagesSynced > 0) {
                Toasty.success(this, getString(R.string.acceuil_connection_restored_format, postsSynced + messagesSynced), Toasty.LENGTH_LONG).show();
                loadPosts();
            }
        } else {
            List<Post> pendingPosts = PostRepository.getOfflinePendingPosts(this);
            List<Message> pendingMessages = MessageRepository.getOfflinePendingMessages(this);
            int pendingCount = pendingPosts.size() + pendingMessages.size();
            if (pendingCount > 0) {
                Toasty.warning(this, getString(R.string.acceuil_offline_pending_format, pendingCount), Toast.LENGTH_SHORT).show();
            }
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        android.widget.FrameLayout adBannerContainer = findViewById(R.id.adBannerContainer);
        AdMobManager.pauseBannerAd(adBannerContainer);
    }

    private void showStoryInsightsDialog(Story story) {
        if (story == null) return;
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_story_insights, null);
        TextView btnTabViews = dialogView.findViewById(R.id.btnTabViews);
        TextView btnTabComments = dialogView.findViewById(R.id.btnTabComments);
        RecyclerView rvStoryInsights = dialogView.findViewById(R.id.rvStoryInsights);

        rvStoryInsights.setLayoutManager(new LinearLayoutManager(this));

        AlertDialog insightsDialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .create();

        List<User> viewers = storyRepository.getStoryViewers(story.getId(), userRepository);
        StoryInsightsAdapter viewersAdapter = new StoryInsightsAdapter(viewers, null);

        btnTabViews.setOnClickListener(v -> rvStoryInsights.setAdapter(viewersAdapter));
        btnTabComments.setOnClickListener(v -> {
            storyRepository.getStoryCommentsFromCloud(story.getId(), comments -> {
                rvStoryInsights.setAdapter(new StoryInsightsAdapter(null, comments));
            });
        });

        rvStoryInsights.setAdapter(viewersAdapter);
        insightsDialog.show();
    }

    private static class StoryInsightsAdapter extends RecyclerView.Adapter<StoryInsightsAdapter.ViewHolder> {
        private final List<User> viewers;
        private final List<td.teladoum.baobab.models.StoryCommentItem> comments;

        public StoryInsightsAdapter(List<User> viewers, List<td.teladoum.baobab.models.StoryCommentItem> comments) {
            this.viewers = viewers;
            this.comments = comments;
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_story_insight, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            if (viewers != null) {
                User u = viewers.get(position);
                holder.tvName.setText(u.getName() != null ? u.getName() : "Utilisateur");
                if (holder.tvComment != null) holder.tvComment.setVisibility(View.GONE);
                ImageUtils.loadProfileImage(holder.itemView.getContext(), u.getProfileImage(), holder.imgAvatar);
            } else if (comments != null) {
                td.teladoum.baobab.models.StoryCommentItem c = comments.get(position);
                holder.tvName.setText(c.userName != null ? c.userName : "Utilisateur");
                if (holder.tvComment != null) {
                    holder.tvComment.setVisibility(View.VISIBLE);
                    holder.tvComment.setText(c.comment);
                }
                ImageUtils.loadProfileImage(holder.itemView.getContext(), c.userAvatar, holder.imgAvatar);
            }
        }

        @Override
        public int getItemCount() {
            if (viewers != null) return viewers.size();
            if (comments != null) return comments.size();
            return 0;
        }

        static class ViewHolder extends RecyclerView.ViewHolder {
            ImageView imgAvatar;
            TextView tvName, tvComment;

            public ViewHolder(@NonNull View itemView) {
                super(itemView);
                imgAvatar = itemView.findViewById(R.id.imgInsightAvatar);
                tvName = itemView.findViewById(R.id.tvInsightName);
                tvComment = itemView.findViewById(R.id.tvInsightComment);
            }
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        dismissActiveDialogs();
    }

    private void cleanupFirebaseListeners() {
        if (versionRef != null && versionListener != null) {
            versionRef.removeEventListener(versionListener);
        }
        if (announcementRef != null && announcementListener != null) {
            announcementRef.removeEventListener(announcementListener);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        cleanupFirebaseListeners();
        dismissActiveDialogs();
        android.widget.FrameLayout adBannerContainer = findViewById(R.id.adBannerContainer);
        AdMobManager.destroyBannerAd(adBannerContainer);
    }

    private void dismissActiveDialogs() {
        if (storyTimerHandler != null && storyTimerRunnable != null) {
            storyTimerHandler.removeCallbacks(storyTimerRunnable);
        }
        if (activeStoryDialog != null) {
            DialogUtils.safeDismiss(activeStoryDialog);
            activeStoryDialog = null;
        }
        if (activeVideoDialog != null) {
            DialogUtils.safeDismiss(activeVideoDialog);
            activeVideoDialog = null;
        }
        if (activeImageDialog != null) {
            DialogUtils.safeDismiss(activeImageDialog);
            activeImageDialog = null;
        }
    }

    private void redirectToCreateProfile(String email) {
        if (isFinishing() || isDestroyed()) return;
        Intent setupIntent = new Intent(AcceuilActivity.this, CreateProfileActivity.class);
        setupIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        if (email != null && !email.isEmpty()) {
            setupIntent.putExtra("email", email);
        }
        startActivity(setupIntent);
        finish();
    }

}

