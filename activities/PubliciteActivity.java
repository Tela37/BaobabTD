package td.teladoum.baobab.activities;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.google.android.gms.ads.nativead.MediaView;
import com.google.android.gms.ads.nativead.NativeAd;
import com.google.android.gms.ads.nativead.NativeAdView;

import es.dmoral.toasty.Toasty;
import td.teladoum.baobab.R;
import td.teladoum.baobab.firebase.FirebaseHelper;
import td.teladoum.baobab.helpers.AdMobManager;
import td.teladoum.baobab.repositories.UserRepository;
import td.teladoum.baobab.utils.SessionManager;

/**
 * Activité d'affichage des publicités et partenaires.
 * Gère le gain de badges de soutien via vidéos récompensées avec persistance 30 jours (SQLite, SharedPreferences, Firebase).
 */
public class PubliciteActivity extends AppCompatActivity {

    private Toolbar toolbar;
    private FrameLayout adBannerContainer;
    private FrameLayout adNativeContainer;
    private Button btnShowInterstitial;
    private Button btnShowRewarded;
    private Button btnShowRewardedInterstitial;
    private Button btnSuivrePub;
    private Button btnShowNativeAd;
    private android.widget.LinearLayout llInterstitiel;
    private android.widget.LinearLayout llNativeAdvanced;
    private TextView tvRewardStatus;
    private TextView tvRewardedInterstitialStatus;

    private UserRepository userRepository;
    private SessionManager sessionManager;
    private int currentUserId;

    /**
     * Point d'entrée de l'activité publicitaire : initialisation des bannières,
     * des interstitiels, des récompenses et des annonces natives AdMob.
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        //   androidx.activity.EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_publicite);

        td.teladoum.baobab.utils.WindowUtils.setupEdgeToEdge(this);

        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (controller != null) {
            // true = icônes sombres (pour fond clair), false = icônes blanches (pour fond sombre)
            controller.setAppearanceLightStatusBars(true);
            controller.setAppearanceLightNavigationBars(true);
        }

        userRepository = new UserRepository(this);
        sessionManager = new SessionManager(this);
        currentUserId = sessionManager.getUserId();

        initViews();
        setupToolbar();

        // Charger la bannière publicitaire
        AdMobManager.loadBannerAd(this, adBannerContainer);

        // Charger l'annonce native
        loadNativeAd();

        // Précharger l'annonce interstitielle et l'annonce récompensée
        AdMobManager.preloadInterstitialAd(this);
        AdMobManager.preloadRewardedAd(this);

        refreshRewardStatusUI();

        TextView espaceSponsore = findViewById(R.id.espaceSponsore);
        if (espaceSponsore != null) {
            String userName = sessionManager.getName();
            if (userName == null || userName.trim().isEmpty()) {
                userName = getString(R.string.default_cher_utilisateur);
            }
            espaceSponsore.setText(getString(R.string.welcome_ecosystem_sponsor, userName));
        }

        btnShowInterstitial.setOnClickListener(v -> {
            Toasty.info(this, getString(R.string.toast_loading_ad), Toast.LENGTH_SHORT).show();
            AdMobManager.showInterstitialAd(this, () -> {
                Toasty.success(this, getString(R.string.toast_ad_support_thanks), Toast.LENGTH_SHORT).show();
            });
        });

        btnShowRewarded.setOnClickListener(v -> {
            Toasty.info(this, getString(R.string.toast_loading_rewarded_video), Toast.LENGTH_SHORT).show();
            AdMobManager.showRewardedAd(this, rewardItem -> {
                long now = System.currentTimeMillis();
                
                // 1. Enregistrement SQLite
                userRepository.addRewardBadge(currentUserId, "BADGE");
                
                // 2. Calcul des badges valides (< 30 jours)
                int activeBadges = userRepository.getActiveRewardBadgesCount(currentUserId);
                
                // 3. Cache SharedPreferences
                sessionManager.saveActiveBadges(currentUserId, activeBadges);
                
                // 4. Synchronisation Firebase Cloud
                FirebaseHelper.getInstance().saveRewardBadgeToFirestore(currentUserId, activeBadges, now);

                refreshRewardStatusUI();

                Toasty.success(
                        this,
                        getString(R.string.reward_badge_success_format, activeBadges),
                        Toast.LENGTH_LONG
                ).show();
            }, null);
        });

        if (btnSuivrePub != null) {
            btnSuivrePub.setOnClickListener(v -> btnShowRewarded.performClick());
        }

        btnShowRewardedInterstitial.setOnClickListener(v -> {
            Toasty.info(this, getString(R.string.toast_loading_rewarded_interstitial), Toast.LENGTH_SHORT).show();
            AdMobManager.showRewardedAd(this, rewardItem -> {
                long now = System.currentTimeMillis();
                userRepository.addRewardBadge(currentUserId, "REWARDED_INTERSTITIAL");
                int activeBadges = userRepository.getActiveRewardedInterstitialBadgesCount(currentUserId);
                sessionManager.saveActiveBadges(currentUserId, activeBadges);
                FirebaseHelper.getInstance().saveRewardBadgeToFirestore(currentUserId, activeBadges, now);

                refreshRewardStatusUI();

                Toasty.success(
                        this,
                        getString(R.string.rewarded_interstitial_badge_success_format, activeBadges),
                        Toast.LENGTH_LONG
                ).show();
            }, null);
        });

        if (llInterstitiel != null) {
            llInterstitiel.setOnClickListener(v -> btnShowRewardedInterstitial.performClick());
        }

        if (btnShowNativeAd != null) {
            btnShowNativeAd.setOnClickListener(v -> {
                Toasty.info(this, getString(R.string.toast_native_ad_loading), Toast.LENGTH_SHORT).show();
                loadNativeAd();
            });
        }
        if (llNativeAdvanced != null) {
            llNativeAdvanced.setOnClickListener(v -> {
                if (btnShowNativeAd != null) btnShowNativeAd.performClick();
            });
        }
    }

    /**
     * Met à jour l'interface utilisateur en fonction du statut des récompenses publicitaires de l'utilisateur.
     */
    private void refreshRewardStatusUI() {
        int activeBadges = userRepository.getActiveRewardBadgesCount(currentUserId);
        sessionManager.saveActiveBadges(currentUserId, activeBadges);

        if (tvRewardStatus != null) {
            tvRewardStatus.setText(getString(R.string.active_badges_format, activeBadges));
        }

        int activeInterstitialBadges = userRepository.getActiveRewardedInterstitialBadgesCount(currentUserId);
        if (tvRewardedInterstitialStatus != null) {
            tvRewardedInterstitialStatus.setText(getString(R.string.rewarded_interstitials_format, activeInterstitialBadges));
        }
    }

    /**
     * Initialise et lie les vues graphiques de l'activité publicitaire.
     */
    private void initViews() {
        toolbar = findViewById(R.id.toolbar);
        adBannerContainer = findViewById(R.id.adBannerContainer);
        adNativeContainer = findViewById(R.id.adNativeContainer);
        btnShowInterstitial = findViewById(R.id.btnShowInterstitial);
        btnShowRewarded = findViewById(R.id.btnShowRewarded);
        btnShowRewardedInterstitial = findViewById(R.id.btnShowRewardedInterstitial);
        btnSuivrePub = findViewById(R.id.btnSuivrePub);
        btnShowNativeAd = findViewById(R.id.btnShowNativeAd);
        llInterstitiel = findViewById(R.id.ll_interstitiel);
        llNativeAdvanced = findViewById(R.id.ll_native_advanced);
        tvRewardStatus = findViewById(R.id.tvRewardStatus);
        tvRewardedInterstitialStatus = findViewById(R.id.tvRewardedInterstitialStatus);
    }

    /**
     * Configure la barre d'outils (Toolbar) avec le titre et le bouton de retour.
     */
    private void setupToolbar() {
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setDisplayShowTitleEnabled(true);
        }
    }

    /**
     * Charge et affiche une annonce native avancée AdMob.
     */
    private void loadNativeAd() {
        AdMobManager.loadNativeAd(this, nativeAd -> {
            if (isFinishing() || isDestroyed() || adNativeContainer == null) return;

            View adView = LayoutInflater.from(this).inflate(R.layout.item_post_ad, adNativeContainer, false);
            populateNativeAdView(nativeAd, (NativeAdView) adView.findViewById(R.id.nativeAdView));
            adNativeContainer.removeAllViews();
            adNativeContainer.addView(adView);
        });
    }

    /**
     * Remplit la vue publicitaire native avec les éléments de l'annonce AdMob (titre, image, CTA).
     */
    private void populateNativeAdView(NativeAd nativeAd, NativeAdView adView) {
        if (adView == null) return;

        TextView headlineView = adView.findViewById(R.id.adHeadline);
        TextView bodyView = adView.findViewById(R.id.adBody);
        Button callToActionView = adView.findViewById(R.id.adCallToAction);
        ImageView iconView = adView.findViewById(R.id.adIcon);
        MediaView mediaView = adView.findViewById(R.id.adMedia);

        adView.setHeadlineView(headlineView);
        adView.setBodyView(bodyView);
        adView.setCallToActionView(callToActionView);
        adView.setIconView(iconView);
        adView.setMediaView(mediaView);

        if (headlineView != null) headlineView.setText(nativeAd.getHeadline());

        if (bodyView != null) {
            if (nativeAd.getBody() == null) {
                bodyView.setVisibility(View.GONE);
            } else {
                bodyView.setVisibility(View.VISIBLE);
                bodyView.setText(nativeAd.getBody());
            }
        }

        if (callToActionView != null) {
            if (nativeAd.getCallToAction() == null) {
                callToActionView.setVisibility(View.INVISIBLE);
            } else {
                callToActionView.setVisibility(View.VISIBLE);
                callToActionView.setText(nativeAd.getCallToAction());
            }
        }

        if (iconView != null) {
            if (nativeAd.getIcon() == null) {
                iconView.setVisibility(View.GONE);
            } else {
                iconView.setImageDrawable(nativeAd.getIcon().getDrawable());
                iconView.setVisibility(View.VISIBLE);
            }
        }

        adView.setNativeAd(nativeAd);
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    protected void onPause() {
        super.onPause();
        AdMobManager.pauseBannerAd(adBannerContainer);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshRewardStatusUI();

        TextView espaceSponsore = findViewById(R.id.espaceSponsore);
        if (espaceSponsore != null) {
            String userName = sessionManager.getName();
            if (userName == null || userName.trim().isEmpty()) {
                userName = getString(R.string.default_cher_utilisateur);
            }
            espaceSponsore.setText(getString(R.string.welcome_ecosystem_sponsor, userName));
        }
        AdMobManager.resumeBannerAd(adBannerContainer);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        AdMobManager.destroyBannerAd(adBannerContainer);
    }
}
