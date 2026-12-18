package td.teladoum.baobab.activities;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.ContextCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import es.dmoral.toasty.Toasty;
import td.teladoum.baobab.R;
import td.teladoum.baobab.models.User;
import td.teladoum.baobab.repositories.ConversationRepository;
import td.teladoum.baobab.repositories.FriendRepository;
import td.teladoum.baobab.repositories.UserRepository;
import td.teladoum.baobab.utils.ImageUtils;
import td.teladoum.baobab.utils.SessionManager;

/**
 * Activité d'affichage détaillé du profil utilisateur (User2Activity).
 * Affiche l'ensemble des informations de profil (bio, coordonnées, adresse, statut)
 * et permet les interactions : Ajout d'ami, Démarrer un chat, Bloquer/Débloquer.
 */
public class UserProfileActivity extends AppCompatActivity {

    private Toolbar toolbarProfileUser2;
    private ImageView imgProfileAvatarUser2;
    private TextView tvProfileUser2Name, statusProfileUser2, tvProfileUser2Dob, genreProfileUser2,
            professionProfileUser2, matrimonialProfileUser2, tvProfileUser2Email, phoneProfileUser2,
            tvProfileUser2Neighborhood, tvProfileUser2City, tvProfileUser2Country;
    private Button btnUser2AddFriend, btnUser2Chat, btnUser2Block;

    private UserRepository userRepository;
    private FriendRepository friendRepository;
    private ConversationRepository conversationRepository;
    private SessionManager sessionManager;

    private int targetUserId = -1;
    private int currentUserId = -1;
    private String targetUserName = "";
    private String targetUserProfileImage = "";

    /**
     * Point d'entrée de l'activité du profil utilisateur : récupération de l'ID cible
     * et initialisation de l'interface.
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        //   androidx.activity.EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_user_profil);

        td.teladoum.baobab.utils.WindowUtils.setupEdgeToEdge(this);

        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (controller != null) {
            controller.setAppearanceLightStatusBars(true);
            controller.setAppearanceLightNavigationBars(true);
        }

        userRepository = new UserRepository(this);
        friendRepository = new FriendRepository(this);
        conversationRepository = new ConversationRepository(this);
        sessionManager = new SessionManager(this);
        currentUserId = sessionManager.getUserId();

        targetUserId = getIntent().getIntExtra("user_id", -1);
        targetUserName = getIntent().getStringExtra("user_name");
        targetUserProfileImage = getIntent().getStringExtra("user_profile_image");

        initViews();
        setupToolbar();

        loadUserData();
        if (conversationRepository != null && currentUserId > 0) {
            conversationRepository.syncConversationsFromCloud(currentUserId, this::loadUserData);
        }

        User u = userRepository.getUserById(targetUserId);
        String targetEmail = u != null ? u.getEmail() : null;
        userRepository.fetchAndSyncUserFromFirestore(
                targetEmail,
                null,
                this::loadUserData,
                null
        );
    }

    /**
     * Initialise et lie les vues graphiques de l'activité de profil
     * (avatar, informations personnelles, boutons d'action).
     */
    private void initViews() {
        toolbarProfileUser2 = findViewById(R.id.toolbarProfileUser2);
        imgProfileAvatarUser2 = findViewById(R.id.imgProfileAvatarUser2);
        tvProfileUser2Name = findViewById(R.id.tvProfileUser2Name);
        statusProfileUser2 = findViewById(R.id.statusProfileUser2);
        tvProfileUser2Dob = findViewById(R.id.tvProfileUser2Dob);
        genreProfileUser2 = findViewById(R.id.genreProfileUser2);
        professionProfileUser2 = findViewById(R.id.professionProfileUser2);
        matrimonialProfileUser2 = findViewById(R.id.matrimonialProfileUser2);
        tvProfileUser2Email = findViewById(R.id.tvProfileUser2Email);
        phoneProfileUser2 = findViewById(R.id.phoneProfileUser2);
        tvProfileUser2Neighborhood = findViewById(R.id.tvProfileUser2Neighborhood);
        tvProfileUser2City = findViewById(R.id.tvProfileUser2City);
        tvProfileUser2Country = findViewById(R.id.tvProfileUser2Country);

        btnUser2AddFriend = findViewById(R.id.btnUser2AddFriend);
        btnUser2Chat = findViewById(R.id.btnUser2Chat);
        btnUser2Block = findViewById(R.id.btnUser2Block);
    }

    /**
     * Configure la barre d'outils (Toolbar) avec le titre et le bouton de retour.
     */
    private void setupToolbar() {
        if (toolbarProfileUser2 != null) {
            setSupportActionBar(toolbarProfileUser2);
            if (getSupportActionBar() != null) {
                getSupportActionBar().setDisplayHomeAsUpEnabled(true);
                getSupportActionBar().setTitle(R.string.title_user_profile);
            }
            toolbarProfileUser2.setNavigationOnClickListener(v -> finish());
        }
    }

    /**
     * Charge les informations détaillées du profil cible depuis la base de données.
     */
    private void loadUserData() {
        User user = userRepository.getUserById(targetUserId);

        String name = user != null && user.getName() != null ? user.getName() : targetUserName;
        boolean isVerified = user != null && user.isVerified();
        String img = user != null && user.getProfileImage() != null ? user.getProfileImage() : targetUserProfileImage;

        String rawName = name != null && !name.trim().isEmpty() ? name : "Utilisateur";
        if (tvProfileUser2Name != null) tvProfileUser2Name.setText(ImageUtils.formatNameWithVerifiedBadge(this, rawName, isVerified));
        if (imgProfileAvatarUser2 != null) {
            ImageUtils.loadProfileImage(this, img, imgProfileAvatarUser2);
            imgProfileAvatarUser2.setOnClickListener(v -> {
                User u = userRepository.getUserById(targetUserId);
                String profileImg = u != null && u.getProfileImage() != null ? u.getProfileImage() : targetUserProfileImage;
                if (profileImg != null && !profileImg.trim().isEmpty()) {
                    showImagePreviewDialog(profileImg);
                }
            });
        }

        boolean isSelf = (targetUserId == currentUserId || targetUserId == -1);

        if (user == null) {
            if (tvProfileUser2Email != null) tvProfileUser2Email.setText(R.string.not_available);
            if (tvProfileUser2Dob != null) tvProfileUser2Dob.setText(R.string.not_available);
            if (genreProfileUser2 != null) genreProfileUser2.setText(R.string.not_available);
            if (professionProfileUser2 != null) professionProfileUser2.setText(R.string.not_available);
            if (matrimonialProfileUser2 != null) matrimonialProfileUser2.setText(R.string.not_available);
            if (phoneProfileUser2 != null) phoneProfileUser2.setText(R.string.not_available);
            if (tvProfileUser2Neighborhood != null) tvProfileUser2Neighborhood.setText(R.string.not_available);
            if (tvProfileUser2City != null) tvProfileUser2City.setText(R.string.not_available);
            if (tvProfileUser2Country != null) tvProfileUser2Country.setText(R.string.not_available);
        } else {
            if (statusProfileUser2 != null) statusProfileUser2.setText(R.string.baobab_member);

            // DOB
            if (tvProfileUser2Dob != null) {
                if ((user.isHideDob() || user.isPrivateProfile()) && !isSelf) {
                    tvProfileUser2Dob.setText(R.string.masked_stars);
                } else {
                    tvProfileUser2Dob.setText(user.getDob() != null && !user.getDob().isEmpty() ? user.getDob() : "Non renseignée");
                }
            }

            // Gender / Sexe
            if (genreProfileUser2 != null) {
                genreProfileUser2.setText(user.getGender() != null && !user.getGender().isEmpty() ? user.getGender() : "Non renseigné");
            }

            // Profession
            if (professionProfileUser2 != null) {
                professionProfileUser2.setText(user.getProfession() != null && !user.getProfession().isEmpty() ? user.getProfession() : "Non renseignée");
            }

            // Relationship Status / Situation amoureuse
            if (matrimonialProfileUser2 != null) {
                matrimonialProfileUser2.setText(user.getRelationshipStatus() != null && !user.getRelationshipStatus().isEmpty() ? user.getRelationshipStatus() : "Non renseignée");
            }

            // Email
            if (tvProfileUser2Email != null) {
                if ((user.isHideEmail() || user.isPrivateProfile()) && !isSelf) {
                    tvProfileUser2Email.setText(R.string.masked_stars);
                } else {
                    tvProfileUser2Email.setText(user.getEmail() != null ? user.getEmail() : "Non renseigné");
                }
            }

            // Phone
            if (phoneProfileUser2 != null) {
                if (user.isPrivateProfile() && !isSelf) {
                    phoneProfileUser2.setText(R.string.masked_stars);
                } else {
                    phoneProfileUser2.setText(user.getPhone() != null && !user.getPhone().isEmpty() ? user.getPhone() : "Non renseigné");
                }
            }

            // Location
            if ((user.isHideLocation() || user.isPrivateProfile()) && !isSelf) {
                if (tvProfileUser2Neighborhood != null) tvProfileUser2Neighborhood.setText(R.string.masked_stars);
                if (tvProfileUser2City != null) tvProfileUser2City.setText(R.string.masked_stars);
                if (tvProfileUser2Country != null) tvProfileUser2Country.setText(R.string.masked_stars);
            } else {
                if (tvProfileUser2Neighborhood != null)
                    tvProfileUser2Neighborhood.setText(user.getNeighborhood() != null && !user.getNeighborhood().isEmpty() ? user.getNeighborhood() : "Non renseigné");
                if (tvProfileUser2City != null)
                    tvProfileUser2City.setText(user.getCity() != null && !user.getCity().isEmpty() ? user.getCity() : "Non renseignée");
                if (tvProfileUser2Country != null)
                    tvProfileUser2Country.setText(user.getCountry() != null && !user.getCountry().isEmpty() ? user.getCountry() : "Non renseigné");
            }
        }

        setupActionButtons(name, img);
    }

    /**
     * Configure les boutons d'action (Ajouter un ami, Discuter, Bloquer)
     * selon l'état actuel de la relation entre les utilisateurs.
     */
    private void setupActionButtons(String name, String img) {
        if (targetUserId == currentUserId || targetUserId == -1) {
            if (btnUser2AddFriend != null) btnUser2AddFriend.setVisibility(View.GONE);
            if (btnUser2Chat != null) btnUser2Chat.setVisibility(View.GONE);
            if (btnUser2Block != null) btnUser2Block.setVisibility(View.GONE);
            return;
        }

        // Add Friend Button
        if (btnUser2AddFriend != null) {
            btnUser2AddFriend.setVisibility(View.VISIBLE);
            FriendRepository.FriendRequestItem incomingReq = friendRepository.getIncomingRequestFromUser(currentUserId, targetUserId);
            boolean isFriendsList = friendRepository.getFriendsList(currentUserId, null)
                    .stream().anyMatch(usr -> usr != null && usr.getId() == targetUserId);

            if (isFriendsList) {
                btnUser2AddFriend.setText(R.string.already_friends);
                btnUser2AddFriend.setEnabled(false);
            } else if (incomingReq != null) {
                btnUser2AddFriend.setText(R.string.accept);
                btnUser2AddFriend.setEnabled(true);
                btnUser2AddFriend.setOnClickListener(v -> {
                    friendRepository.acceptFriendRequest(incomingReq.requestId, incomingReq.senderId, incomingReq.receiverId);
                    Toasty.success(this, getString(R.string.toast_request_accepted), Toast.LENGTH_SHORT).show();
                    loadUserData();
                });
            } else {
                btnUser2AddFriend.setText(R.string.add);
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

        // Chat Button
        if (btnUser2Chat != null) {
            btnUser2Chat.setVisibility(View.VISIBLE);
            boolean hasConv = conversationRepository.hasConversation(currentUserId, targetUserId);
            if (hasConv) {
                btnUser2Chat.setText(R.string.write);
            } else {
                btnUser2Chat.setText(R.string.message);
            }

            btnUser2Chat.setOnClickListener(v -> {
                int conversationId = conversationRepository.createConversationIfNotExists(currentUserId, targetUserId);
                Intent intent = new Intent(UserProfileActivity.this, ChatActivity.class);
                intent.putExtra("conversation_id", conversationId);
                intent.putExtra("receiver_id", targetUserId);
                intent.putExtra("receiver_name", name);
                intent.putExtra("receiver_profile_image", img);
                startActivity(intent);
            });
        }

        // Block Button
        if (btnUser2Block != null) {
            btnUser2Block.setVisibility(View.VISIBLE);
            boolean isBlocked = userRepository.isUserBlocked(currentUserId, targetUserId);
            updateBlockButtonState(isBlocked);

            btnUser2Block.setOnClickListener(v -> {
                boolean blocked = userRepository.isUserBlocked(currentUserId, targetUserId);
                if (blocked) {
                    userRepository.unblockUser(currentUserId, targetUserId);
                    Toasty.success(this, "Utilisateur débloqué", Toast.LENGTH_SHORT).show();
                } else {
                    userRepository.blockUser(currentUserId, targetUserId);
                    Toasty.warning(this, "Utilisateur bloqué", Toast.LENGTH_SHORT).show();
                }
                boolean nowBlocked = userRepository.isUserBlocked(currentUserId, targetUserId);
                updateBlockButtonState(nowBlocked);
            });
        }
    }

    /**
     * Met à jour l'état visuel et le texte du bouton de blocage d'utilisateur.
     */
    private void updateBlockButtonState(boolean isBlocked) {
        if (btnUser2Block == null) return;
        if (isBlocked) {
            btnUser2Block.setText(R.string.unblock);
            btnUser2Block.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.color_green_block)));
        } else {
            btnUser2Block.setText(R.string.block);
            btnUser2Block.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.color_dark_red)));
        }
    }

    private void showImagePreviewDialog(String imagePath) {
        if (imagePath == null || imagePath.trim().isEmpty()) return;
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_image_preview, null);
        ImageView imgEnlarged = dialogView.findViewById(R.id.imgEnlarged);
        android.widget.ImageButton ibClose = dialogView.findViewById(R.id.ibClosePreview);
        android.widget.ImageButton ibShare = dialogView.findViewById(R.id.ibSharePreview);
        android.widget.ImageButton ibDownload = dialogView.findViewById(R.id.ibDownloadPreview);
        if (ibShare != null) ibShare.setVisibility(View.GONE);
        if (ibDownload != null) ibDownload.setVisibility(View.GONE);

        androidx.appcompat.app.AlertDialog dialog = new androidx.appcompat.app.AlertDialog.Builder(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
                .setView(dialogView)
                .create();

        if (ibClose != null) {
            ibClose.setOnClickListener(v -> dialog.dismiss());
        }
        if (imgEnlarged != null) {
            ImageUtils.loadFullImage(this, imagePath, imgEnlarged);
            ImageUtils.enablePinchToZoom(imgEnlarged);
        }
        dialog.show();
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }
}
