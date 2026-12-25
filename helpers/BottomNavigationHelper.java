package td.teladoum.baobab.helpers;

import android.app.Activity;
import android.content.Intent;
import android.view.View;
import android.widget.ImageView;

import androidx.core.content.ContextCompat;

import td.teladoum.baobab.R;
import td.teladoum.baobab.activities.AcceuilActivity;
import td.teladoum.baobab.activities.AmiActivity;
import td.teladoum.baobab.activities.InstitutionsActivity;
import td.teladoum.baobab.activities.MarketplaceActivity;
import td.teladoum.baobab.activities.PersonnelProfilActivity;
import td.teladoum.baobab.repositories.UserRepository;
import td.teladoum.baobab.ui.learning.LibraryActivity;
import td.teladoum.baobab.utils.ImageUtils;
import td.teladoum.baobab.utils.SessionManager;

/**
 * Assistant de gestion centralisée pour la barre de navigation inférieure (Bottom Navigation Bar).
 */
public class BottomNavigationHelper {

    public static final String TAB_HOME = "HOME";
    public static final String TAB_REELS = "REELS";
    public static final String TAB_LIBRARY = "LIBRARY";
    public static final String TAB_FRIENDS = "FRIENDS";
    public static final String TAB_MARKETPLACE = "MARKETPLACE";
    public static final String TAB_INSTITUTIONS = "INSTITUTIONS";
    public static final String TAB_NOTIFICATIONS = TAB_INSTITUTIONS;
    public static final String TAB_PROFILE = "PROFILE";

    public static void setupBottomNavigation(Activity activity, String activeTab) {
        if (activity == null) return;

        View btnHome = activity.findViewById(R.id.btnNavHome);
        View btnReels = activity.findViewById(R.id.btnNavReels);
        View btnLibrary = activity.findViewById(R.id.btnNavLibrary);
        View btnFriends = activity.findViewById(R.id.btnNavFriends);
        View btnMarketplace = activity.findViewById(R.id.btnNavMarketplace);
        View btnInstitutions = activity.findViewById(R.id.btnNavInstitutions);
        View btnProfile = activity.findViewById(R.id.btnNavProfile);

        ImageView imgHome = activity.findViewById(R.id.imgNavHome);
        ImageView imgReels = activity.findViewById(R.id.imgNavReels);
        ImageView imgLibrary = activity.findViewById(R.id.imgNavLibrary);
        ImageView imgFriends = activity.findViewById(R.id.imgNavFriends);
        ImageView imgMarketplace = activity.findViewById(R.id.imgNavMarketplace);
        ImageView imgInstitutions = activity.findViewById(R.id.imgNavInstitutions);
        ImageView imgProfileAvatar = activity.findViewById(R.id.imgNavProfileAvatar);

        int activeColor = ContextCompat.getColor(activity, R.color.text_color_bleu);
        int inactiveColor = ContextCompat.getColor(activity, R.color.nav_icon_color);

        if (imgHome != null) imgHome.setColorFilter(TAB_HOME.equals(activeTab) ? activeColor : inactiveColor);
        if (imgReels != null) imgReels.setColorFilter(TAB_REELS.equals(activeTab) ? activeColor : inactiveColor);
        if (imgLibrary != null) imgLibrary.setColorFilter(TAB_LIBRARY.equals(activeTab) ? activeColor : inactiveColor);
        if (imgFriends != null) imgFriends.setColorFilter(TAB_FRIENDS.equals(activeTab) ? activeColor : inactiveColor);
        if (imgMarketplace != null) imgMarketplace.setColorFilter(TAB_MARKETPLACE.equals(activeTab) ? activeColor : inactiveColor);
        if (imgInstitutions != null) imgInstitutions.setColorFilter(TAB_INSTITUTIONS.equals(activeTab) ? activeColor : inactiveColor);

        // Chargement de la photo de profil et de l'indicateur vidéo story sur l'icône Profil
        SessionManager sessionManager = new SessionManager(activity);
        int userId = sessionManager.getUserId();

        if (imgProfileAvatar != null && userId > 0) {
            UserRepository userRepo = new UserRepository(activity);
            td.teladoum.baobab.models.User user = userRepo.getUserById(userId);
            String avatar = (user != null && user.getProfileImage() != null) ? user.getProfileImage() : sessionManager.getProfileImage();
            ImageUtils.loadProfileImage(activity, avatar, imgProfileAvatar);

            td.teladoum.baobab.repositories.StoryRepository storyRepo = new td.teladoum.baobab.repositories.StoryRepository(activity);
            storyRepo.loadStoriesFromCloud(() -> {
                if (activity.isFinishing() || activity.isDestroyed()) return;
                java.util.List<td.teladoum.baobab.models.Story> recentStories = storyRepo.getRecentStories();
                boolean hasActiveStory = false;
                boolean hasUnreadStory = false;
                for (td.teladoum.baobab.models.Story s : recentStories) {
                    if (s.getUserId() == userId) {
                        hasActiveStory = true;
                        boolean viewed = false;
                        if (s.getViews() != null) {
                            for (td.teladoum.baobab.models.StoryView sv : s.getViews().values()) {
                                if (sv.getUserId() == userId) {
                                    viewed = true;
                                    break;
                                }
                            }
                        }
                        if (!viewed) {
                            hasUnreadStory = true;
                        }
                    }
                }
                if (hasActiveStory) {
                    if (hasUnreadStory) {
                        imgProfileAvatar.setBackgroundResource(R.drawable.bg_story_ring_blue);
                    } else {
                        imgProfileAvatar.setBackgroundResource(R.drawable.bg_story_ring_gray);
                    }
                    imgProfileAvatar.setPadding(6, 6, 6, 6);
                } else {
                    imgProfileAvatar.setBackgroundResource(android.R.color.transparent);
                    imgProfileAvatar.setPadding(0, 0, 0, 0);
                }
            });
        }

        // Écouteurs de clics pour la navigation directe
        if (btnHome != null) {
            btnHome.setOnClickListener(v -> {
                if (!TAB_HOME.equals(activeTab)) {
                    Intent intent = new Intent(activity, AcceuilActivity.class);
                    intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                    activity.startActivity(intent);
                }
            });
        }

        if (btnReels != null) {
            btnReels.setOnClickListener(v -> {
                if (!TAB_REELS.equals(activeTab)) {
                    Intent intent = new Intent(activity, td.teladoum.baobab.activities.ReelsActivity.class);
                    activity.startActivity(intent);
                }
            });
        }

        if (btnLibrary != null) {
            btnLibrary.setOnClickListener(v -> {
                if (!TAB_LIBRARY.equals(activeTab)) {
                    Intent intent = new Intent(activity, LibraryActivity.class);
                    activity.startActivity(intent);
                }
            });
        }

        if (btnFriends != null) {
            btnFriends.setOnClickListener(v -> {
                if (!TAB_FRIENDS.equals(activeTab)) {
                    Intent intent = new Intent(activity, AmiActivity.class);
                    activity.startActivity(intent);
                }
            });
        }

        if (btnMarketplace != null) {
            btnMarketplace.setOnClickListener(v -> {
                if (!TAB_MARKETPLACE.equals(activeTab)) {
                    Intent intent = new Intent(activity, MarketplaceActivity.class);
                    activity.startActivity(intent);
                }
            });
        }

        if (btnInstitutions != null) {
            btnInstitutions.setOnClickListener(v -> {
                if (!TAB_INSTITUTIONS.equals(activeTab)) {
                    Intent intent = new Intent(activity, InstitutionsActivity.class);
                    activity.startActivity(intent);
                }
            });
        }

        if (btnProfile != null) {
            btnProfile.setOnClickListener(v -> {
                if (!TAB_PROFILE.equals(activeTab)) {
                    Intent intent = new Intent(activity, PersonnelProfilActivity.class);
                    activity.startActivity(intent);
                }
            });
        }
    }
}
