package td.teladoum.baobab.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import td.teladoum.baobab.R;
import td.teladoum.baobab.helpers.DialogUtils;
import td.teladoum.baobab.models.User;
import td.teladoum.baobab.repositories.FriendRepository;
import td.teladoum.baobab.repositories.PostRepository;
import td.teladoum.baobab.repositories.UserRepository;
import td.teladoum.baobab.utils.ImageUtils;
import td.teladoum.baobab.utils.SessionManager;

/**
 * Activité d'affichage du profil de l'utilisateur connecté.
 * Présente la photo de profil, les informations personnelles et permet d'accéder à la modification du profil.
 */
public class PersonnelProfilActivity extends AppCompatActivity {

    private ImageView imgProfileAvatar;
    private TextView tvProfileLastName, tvProfileEmail, tvProfileDob;
    private TextView genreProfilAct, professionProfileAct, statusProfileAct, matrimonialProfilAct;
    private TextView telephoneProfileAct, tvProfileNeighborhood, tvProfileCity, tvProfileCountry;
    private Button btnOpenProfileUpdate, publicationBtnProfilAct, amiBtnProfilAct, blocageBtnProfil, btnSavedPosts;

    private td.teladoum.baobab.viewmodels.ProfileViewModel profileViewModel;
    private UserRepository userRepository;
    private SessionManager sessionManager;
    private int currentUserId;

    /**
     * Point d'entrée de l'activité du profil personnel : visualisation des informations du compte connecté.
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        //   androidx.activity.EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);

        td.teladoum.baobab.utils.WindowUtils.setupEdgeToEdge(this);

        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (controller != null) {
            // true = icônes sombres (pour fond clair), false = icônes blanches (pour fond sombre)
            controller.setAppearanceLightStatusBars(true);
            controller.setAppearanceLightNavigationBars(true);
        }

        Toolbar toolbar = findViewById(R.id.toolbarProfile);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        userRepository = new UserRepository(this);
        sessionManager = new SessionManager(this);
        currentUserId = sessionManager.getUserId();

        td.teladoum.baobab.helpers.BottomNavigationHelper.setupBottomNavigation(this, td.teladoum.baobab.helpers.BottomNavigationHelper.TAB_PROFILE);

        profileViewModel = new androidx.lifecycle.ViewModelProvider(this).get(td.teladoum.baobab.viewmodels.ProfileViewModel.class);
        profileViewModel.getUserLiveData().observe(this, user -> {
            if (user != null) {
                displayUserData(user);
            }
        });
        profileViewModel.getPostsCountLiveData().observe(this, postsCount -> {
            if (publicationBtnProfilAct != null && postsCount != null) {
                publicationBtnProfilAct.setText(getString(R.string.publications_count_format, postsCount));
            }
        });
        profileViewModel.getFriendsCountLiveData().observe(this, friendsCount -> {
            if (amiBtnProfilAct != null && friendsCount != null) {
                amiBtnProfilAct.setText(getString(R.string.friends_count_format, friendsCount));
            }
        });

        initViews();
        // Le chargement est centralise dans onResume(), egalement appele
        // au retour de Mise_a_jour_Activity.

        if (imgProfileAvatar != null) imgProfileAvatar.setOnClickListener(v -> {
            User user = userRepository.getUserById(currentUserId);
            if (user != null && user.getProfileImage() != null && !user.getProfileImage().isEmpty()) {
                showImagePreviewDialog(user.getProfileImage());
            }
        });
    }

    /**
     * Affiche un aperçu plein écran de la photo de profil.
     */
    private void showImagePreviewDialog(String imagePath) {
        if (imagePath == null || imagePath.trim().isEmpty()) return;

        android.view.View dialogView = android.view.LayoutInflater.from(this).inflate(R.layout.dialog_image_preview, null);
        ImageView imgEnlarged = dialogView.findViewById(R.id.imgEnlarged);
        android.widget.ImageButton ibClose = dialogView.findViewById(R.id.ibClosePreview);

        ImageUtils.loadFullImage(this, imagePath, imgEnlarged);
        if (imgEnlarged != null) {
            ImageUtils.enablePinchToZoom(imgEnlarged);
        }

        androidx.appcompat.app.AlertDialog dialog = new androidx.appcompat.app.AlertDialog.Builder(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
                .setView(dialogView)
                .create();

        if (ibClose != null) {
            ibClose.bringToFront();
            ibClose.setOnClickListener(v -> DialogUtils.safeDismiss(dialog));
        }

        dialog.show();
    }

    /**
     * Initialise et lie les vues graphiques du profil personnel et des boutons d'action.
     */
    private void initViews() {
        imgProfileAvatar = findViewById(R.id.imgProfileAvatar);
        tvProfileLastName = findViewById(R.id.tvProfileLastName);
        tvProfileEmail = findViewById(R.id.tvProfileEmail);
        tvProfileDob = findViewById(R.id.tvProfileDob);
        genreProfilAct = findViewById(R.id.genre_profil_act);
        professionProfileAct = findViewById(R.id.profession_profile_act);
        statusProfileAct = findViewById(R.id.status_profile_act);
        matrimonialProfilAct = findViewById(R.id.matrimonial_Profil_act);
        telephoneProfileAct = findViewById(R.id.telephone_profile_act);
        tvProfileNeighborhood = findViewById(R.id.tvProfileNeighborhood);
        tvProfileCity = findViewById(R.id.tvProfileCity);
        tvProfileCountry = findViewById(R.id.tvProfileCountry);
        btnOpenProfileUpdate = findViewById(R.id.btnOpenProfileUpdate);
        publicationBtnProfilAct = findViewById(R.id.publicationBtn_profil_act);
        amiBtnProfilAct = findViewById(R.id.amiBtn_profile_act);
        blocageBtnProfil = findViewById(R.id.blocageBtn_profil);
        btnSavedPosts = findViewById(R.id.btnSavedPosts);

        if (btnOpenProfileUpdate != null) {
            btnOpenProfileUpdate.setOnClickListener(v -> startActivity(new Intent(PersonnelProfilActivity.this, Mise_a_jour_Activity.class)));
        }
        if (publicationBtnProfilAct != null) {
            publicationBtnProfilAct.setOnClickListener(v -> startActivity(new Intent(PersonnelProfilActivity.this, PersonnellePageActivity.class)));
        }
        if (amiBtnProfilAct != null) {
            amiBtnProfilAct.setOnClickListener(v -> startActivity(new Intent(PersonnelProfilActivity.this, AmiActivity.class)));
        }
        if (blocageBtnProfil != null) {
            blocageBtnProfil.setOnClickListener(v -> es.dmoral.toasty.Toasty.info(PersonnelProfilActivity.this, getString(R.string.profil_block_management_settings), es.dmoral.toasty.Toasty.LENGTH_SHORT).show());
        }
        if (btnSavedPosts != null) {
            btnSavedPosts.setOnClickListener(v -> showSavedPostsDialog());
        }
    }

    /**
     * Charge les données de l'utilisateur connecté depuis le dépôt.
     */
    private void loadUserData() {
        if (currentUserId <= 0) return;
        PostRepository postRepository = new PostRepository(this);
        FriendRepository friendRepository = new FriendRepository(this);

        int postsCount = postRepository.getPostsByUserId(currentUserId, currentUserId).size();
        int friendsCount = friendRepository.getFriendsList(currentUserId, null).size();
        int blockedCount = userRepository.getBlockedCount(currentUserId);

        if (publicationBtnProfilAct != null) {
            publicationBtnProfilAct.setText(getString(R.string.publications_count_format, postsCount));
        }
        if (amiBtnProfilAct != null) {
            amiBtnProfilAct.setText(getString(R.string.friends_count_format, friendsCount));
        }
        if (blocageBtnProfil != null) {
            if (blockedCount > 0) {
                blocageBtnProfil.setVisibility(View.VISIBLE);
                blocageBtnProfil.setText(getString(R.string.blocked_count_format, blockedCount));
            } else {
                blocageBtnProfil.setVisibility(View.GONE);
            }
        }

        User user = userRepository.getUserById(currentUserId);
        if (user != null) {
            displayUserData(user);
        } else {
            if (tvProfileLastName != null) tvProfileLastName.setText(sessionManager.getName());
            if (tvProfileEmail != null) tvProfileEmail.setText(sessionManager.getEmail());
            if (imgProfileAvatar != null) imgProfileAvatar.setImageResource(R.drawable.ic_profile);
        }
    }

    /**
     * Affiche les informations de l'utilisateur dans les composants graphiques.
     */
    private void displayUserData(User user) {
        if (user == null) return;
        String lastName = user.getLastName() != null ? user.getLastName() : "";
        String firstName = user.getFirstName() != null ? user.getFirstName() : "";
        String fullName = (lastName + " " + firstName).trim();
        if (fullName.isEmpty()) {
            fullName = user.getName() != null ? user.getName() : getString(R.string.profile_default_user_name);
        }
        if (tvProfileLastName != null) tvProfileLastName.setText(fullName);

        String displayContact = user.getEmail();
        if (displayContact != null && displayContact.startsWith("phone_") && displayContact.endsWith("@baobabtd.app")) {
            String rawPhone = displayContact.substring(6, displayContact.indexOf("@"));
            displayContact = "+" + rawPhone;
        }
        if (user.getPhone() != null && !user.getPhone().trim().isEmpty()) {
            displayContact = user.getPhone();
        }
        if (tvProfileEmail != null) tvProfileEmail.setText(displayContact != null ? displayContact : getString(R.string.profile_not_specified));
        if (tvProfileDob != null) tvProfileDob.setText(user.getDob() != null && !user.getDob().isEmpty() ? user.getDob() : getString(R.string.profile_not_specified_feminine));
        if (genreProfilAct != null) genreProfilAct.setText(user.getGender() != null ? user.getGender() : "");
        if (professionProfileAct != null) professionProfileAct.setText(user.getProfession() != null && !user.getProfession().isEmpty() ? user.getProfession() : getString(R.string.profile_not_specified_feminine));
        if (statusProfileAct != null) {
            statusProfileAct.setText(user.getBio() != null && !user.getBio().isEmpty() ? user.getBio() : getString(R.string.profile_default_bio_member));
        }
        if (matrimonialProfilAct != null) matrimonialProfilAct.setText(user.getRelationshipStatus() != null && !user.getRelationshipStatus().isEmpty() ? user.getRelationshipStatus() : getString(R.string.profile_not_specified_feminine));
        if (telephoneProfileAct != null) telephoneProfileAct.setText(user.getPhone() != null && !user.getPhone().isEmpty() ? user.getPhone() : getString(R.string.profile_not_specified));
        if (tvProfileNeighborhood != null) tvProfileNeighborhood.setText(user.getNeighborhood() != null && !user.getNeighborhood().isEmpty() ? user.getNeighborhood() : getString(R.string.profile_not_specified));
        if (tvProfileCity != null) tvProfileCity.setText(user.getCity() != null && !user.getCity().isEmpty() ? user.getCity() : getString(R.string.profile_not_specified_feminine));
        if (tvProfileCountry != null) tvProfileCountry.setText(user.getCountry() != null && !user.getCountry().isEmpty() ? user.getCountry() : getString(R.string.profile_not_specified));

        ImageUtils.loadProfileImage(this, user.getProfileImage(), imgProfileAvatar);
    }

    private com.google.firebase.database.ValueEventListener userListener;
    private com.google.firebase.database.DatabaseReference userRef;

    @Override
    protected void onResume() {
        super.onResume();
        currentUserId = sessionManager.getUserId();
        if (!sessionManager.isLoggedIn() || currentUserId <= 0) {
            // Evite de reafficher les donnees d'un ancien compte.
            finish();
            return;
        }
        loadUserData();
        profileViewModel.loadUserProfile(currentUserId, currentUserId);
        startRealtimeUserListener();
        // Ne pas ajouter ici un second listener Firestore qui reconstruit
        // un User partiel et peut remplacer les champs RTDB non presents.
    }

    @Override
    protected void onPause() {
        super.onPause();
        stopRealtimeUserListener();
    }

    /**
     * Démarre l'écoute en temps réel des modifications utilisateur dans Realtime Database.
     */
    private void startRealtimeUserListener() {
        if (currentUserId <= 0) return;
        stopRealtimeUserListener();
        userRef = com.google.firebase.database.FirebaseDatabase.getInstance().getReference("users").child(String.valueOf(currentUserId));
        userListener = new com.google.firebase.database.ValueEventListener() {
            @Override
            public void onDataChange(@androidx.annotation.NonNull com.google.firebase.database.DataSnapshot snapshot) {
                try {
                    User user = snapshot.getValue(User.class);
                    if (user != null && user.getId() == currentUserId
                            && !isFinishing() && !isDestroyed()) {
                        UserRepository.cacheUser(user);
                        displayUserData(user);
                    }
                } catch (com.google.firebase.database.DatabaseException exception) {
                    android.util.Log.w("PersonnelProfilActivity", "Profil RTDB invalide", exception);
                }
            }

            @Override
            public void onCancelled(@androidx.annotation.NonNull com.google.firebase.database.DatabaseError error) {}
        };
        userRef.addValueEventListener(userListener);
    }

    /**
     * Arrête l'écoute en temps réel des modifications utilisateur dans Realtime Database.
     */
    private void stopRealtimeUserListener() {
        if (userRef != null && userListener != null) {
            userRef.removeEventListener(userListener);
        }
        userListener = null;
        userRef = null;
    }

    /**
     * Affiche la liste des publications enregistrées par l'utilisateur.
     */
    private void showSavedPostsDialog() {
        PostRepository postRepo = new PostRepository(this);
        java.util.List<td.teladoum.baobab.models.Post> savedPosts = postRepo.getSavedPosts(currentUserId);
        if (savedPosts.isEmpty()) {
            es.dmoral.toasty.Toasty.info(this, getString(R.string.profil_no_saved_posts), es.dmoral.toasty.Toasty.LENGTH_SHORT).show();
            return;
        }

        String[] titles = new String[savedPosts.size()];
        for (int i = 0; i < savedPosts.size(); i++) {
            td.teladoum.baobab.models.Post p = savedPosts.get(i);
            String snippet = p.getContent() != null ? p.getContent() : getString(R.string.profil_media_post);
            if (snippet.length() > 50) snippet = snippet.substring(0, 47) + "...";
            titles[i] = "🔖 " + (p.getAuthorName() != null ? p.getAuthorName() : getString(R.string.profil_author_default)) + " : " + snippet;
        }

        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle(getString(R.string.profil_saved_posts_title_format, savedPosts.size()))
                .setItems(titles, (dialog, which) -> {
                    td.teladoum.baobab.models.Post selected = savedPosts.get(which);
                    Intent intent = new Intent(this, CommenterActivity.class);
                    intent.putExtra("post_id", selected.getId());
                    startActivity(intent);
                })
                .setNegativeButton(getString(R.string.btn_close), null)
                .show();
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }
}

