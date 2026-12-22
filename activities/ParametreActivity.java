package td.teladoum.baobab.activities;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.appcompat.widget.Toolbar;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.canhub.cropper.CropImageContract;
import com.canhub.cropper.CropImageContractOptions;
import com.canhub.cropper.CropImageOptions;
import com.google.android.material.switchmaterial.SwitchMaterial;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.PhoneAuthOptions;
import com.google.firebase.auth.PhoneAuthProvider;
import com.google.firebase.auth.PhoneAuthCredential;
import com.google.firebase.FirebaseException;
import java.util.concurrent.TimeUnit;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import es.dmoral.toasty.Toasty;
import td.teladoum.baobab.R;
import td.teladoum.baobab.models.User;
import td.teladoum.baobab.repositories.UserRepository;
import td.teladoum.baobab.utils.PasswordUtils;
import td.teladoum.baobab.utils.SessionManager;

/**
 * Activité des paramètres de l'application.
 * Permet de gérer le statut en ligne, les notifications, le mode sombre (Dark Mode),
 * l'activation des publicités, la modification du numéro/email et la sécurité du compte.
 */
public class ParametreActivity extends AppCompatActivity {

    private SwitchMaterial switchOnlineStatus;
    private SwitchMaterial switchNotifications;
    private SwitchMaterial switchDarkMode;
    private SwitchMaterial switchAds;
    private SwitchMaterial switchPrivateProfile;
    private Button btnChangeEmailParam;
    private Button btnChangePasswordParam;
    private Button btnPrivacyPolicyParam;
    private Button btnAdminPanel;
    private Button btnVerifyEmailParam, btnBlockedUsersParam;
    private SwitchMaterial switchBiometricLogin;

    private SharedPreferences prefs;
    private UserRepository userRepository;
    private SessionManager sessionManager;
    private int currentUserId;

    /**
     * [CYCLE DE VIE - onCreate]
     * Initialise l'activité, configure l'affichage Edge-to-Edge, la barre d'outils,
     * charge les préférences partagées et appelle les méthodes d'initialisation des vues, des paramètres et des écouteurs.
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_parametre);

        td.teladoum.baobab.utils.WindowUtils.setupEdgeToEdge(this);
        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (controller != null) {
            controller.setAppearanceLightStatusBars(true);
            controller.setAppearanceLightNavigationBars(true);
        }

        Toolbar toolbar = findViewById(R.id.toolbarParametre);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setDisplayShowTitleEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> finish());

        prefs = getSharedPreferences("MessagesSession", MODE_PRIVATE);
        userRepository = new UserRepository(this);
        sessionManager = new SessionManager(this);
        currentUserId = sessionManager.getUserId();

        initViews();
        loadSettings();
        setupListeners();
    }

    /**
     * Lie les composants graphiques du fichier XML (interrupteurs, boutons) aux variables Java.
     */
    private void initViews() {
        switchOnlineStatus = findViewById(R.id.switchOnlineStatus);
        switchNotifications = findViewById(R.id.switchNotifications);
        switchDarkMode = findViewById(R.id.switchDarkMode);
        switchAds = findViewById(R.id.switchAds);
        switchPrivateProfile = findViewById(R.id.switchPrivateProfile);
        btnChangeEmailParam = findViewById(R.id.btnChangeEmailParam);
        btnChangePasswordParam = findViewById(R.id.btnChangePasswordParam);
        btnPrivacyPolicyParam = findViewById(R.id.btnPrivacyPolicyParam);
        btnAdminPanel = findViewById(R.id.btnAdminPanel);
        btnVerifyEmailParam = findViewById(R.id.btnVerifyEmailParam);
        btnBlockedUsersParam = findViewById(R.id.btnBlockedUsersParam);
        switchBiometricLogin = findViewById(R.id.switchBiometricLogin);
    }

    /**
     * Charge et affiche l'état actuel des préférences utilisateur (mode en ligne, notifications, mode sombre, langue, etc.).
     */
    private void loadSettings() {
        boolean online = prefs.getBoolean("is_online", true);
        boolean notifications = prefs.getBoolean("notifications_enabled", true);
        boolean darkMode = prefs.getBoolean("dark_mode", false);

        switchOnlineStatus.setOnCheckedChangeListener(null);
        switchNotifications.setOnCheckedChangeListener(null);
        switchDarkMode.setOnCheckedChangeListener(null);
        if (switchAds != null) switchAds.setOnCheckedChangeListener(null);
        if (switchPrivateProfile != null) switchPrivateProfile.setOnCheckedChangeListener(null);

        switchOnlineStatus.setChecked(online);
        switchNotifications.setChecked(notifications);
        switchDarkMode.setChecked(darkMode);
        if (switchAds != null) switchAds.setChecked(sessionManager.isAdsEnabled());

        SharedPreferences sessionPrefs = getSharedPreferences("BaobabSession", MODE_PRIVATE);
        if (switchBiometricLogin != null) {
            switchBiometricLogin.setOnCheckedChangeListener(null);
            switchBiometricLogin.setChecked(sessionPrefs.getBoolean("biometric_login_enabled", false));
        }

        User currentUserObj = userRepository.getUserById(currentUserId);
        String sessionEmail = sessionManager.getEmail();
        boolean isPhoneUser = sessionEmail != null && (sessionEmail.startsWith("phone_") || sessionEmail.contains("@baobabtd.app"));

        View emailLayout = findViewById(R.id.email_layout);
        View phoneLayout = findViewById(R.id.phone_layout);
        if (emailLayout != null) {
            emailLayout.setVisibility(isPhoneUser ? View.GONE : View.VISIBLE);
        }
        if (phoneLayout != null) {
            phoneLayout.setVisibility(isPhoneUser ? View.VISIBLE : View.GONE);
        }

        if (btnChangeEmailParam != null) {
            btnChangeEmailParam.setText(isPhoneUser ? getString(R.string.param_change_phone) : getString(R.string.param_change_email));
        }

        if (btnVerifyEmailParam != null) {
            boolean isPhoneVerified = currentUserObj != null && currentUserObj.isPhoneVerified();
            com.google.firebase.auth.FirebaseUser fbUser = com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser();
            boolean isEmailVerified = fbUser != null && fbUser.isEmailVerified();

            if (isPhoneUser) {
                btnVerifyEmailParam.setText(isPhoneVerified ? getString(R.string.param_phone_verified) : getString(R.string.param_verify_phone));
            } else {
                btnVerifyEmailParam.setText(isEmailVerified ? getString(R.string.param_email_verified) : getString(R.string.param_verify_email));
            }
        }

        if (btnAdminPanel != null) {
            User u = userRepository.getUserById(currentUserId);
            boolean isAdmin = u != null && (u.isAdmin() || userRepository.isSuperAdmin(currentUserId));
            btnAdminPanel.setVisibility(isAdmin ? View.VISIBLE : View.GONE);
        }

        TextView btnLangFrench = findViewById(R.id.btnParamLangFrench);
        TextView btnLangEnglish = findViewById(R.id.btnParamLangEnglish);
        TextView btnLangArabic = findViewById(R.id.btnParamLangArabic);
        TextView btnLangChinese = findViewById(R.id.btnParamLangChinese);

        String currentLang = td.teladoum.baobab.helpers.LocaleHelper.getPersistedLanguage(this, "fr");
        highlightLanguageButton(currentLang, btnLangFrench, btnLangEnglish, btnLangArabic, btnLangChinese);

        if (btnLangFrench != null) btnLangFrench.setOnClickListener(v -> changeLanguage("fr"));
        if (btnLangEnglish != null) btnLangEnglish.setOnClickListener(v -> changeLanguage("en"));
        if (btnLangArabic != null) btnLangArabic.setOnClickListener(v -> changeLanguage("ar"));
        if (btnLangChinese != null) btnLangChinese.setOnClickListener(v -> changeLanguage("zh"));
    }

    /**
     * Modifie la langue de l'application et recrée l'activité si elle est différente de la langue actuelle.
     */
    private void changeLanguage(String langCode) {
        String current = td.teladoum.baobab.helpers.LocaleHelper.getPersistedLanguage(this, "fr");
        if (!current.equalsIgnoreCase(langCode)) {
            td.teladoum.baobab.helpers.LocaleHelper.setLocale(this, langCode);
            recreate();
        }
    }

    /**
     * Met en surbrillance (opacité 1.0) le bouton de la langue active et atténue les autres (0.4).
     */
    private void highlightLanguageButton(String langCode, TextView btnFr, TextView btnEn, TextView btnAr, TextView btnZh) {
        if (btnFr != null) btnFr.setAlpha("fr".equalsIgnoreCase(langCode) ? 1.0f : 0.4f);
        if (btnEn != null) btnEn.setAlpha("en".equalsIgnoreCase(langCode) ? 1.0f : 0.4f);
        if (btnAr != null) btnAr.setAlpha("ar".equalsIgnoreCase(langCode) ? 1.0f : 0.4f);
        if (btnZh != null) btnZh.setAlpha("zh".equalsIgnoreCase(langCode) ? 1.0f : 0.4f);
    }

    /**
     * Configure tous les écouteurs d'événements (Switchs, boutons de sécurité, modification du profil et panneau admin).
     */
    private void setupListeners() {
        switchOnlineStatus.setOnCheckedChangeListener((buttonView, isChecked) -> {
            prefs.edit().putBoolean("is_online", isChecked).apply();
            Toasty.info(this, isChecked ? getString(R.string.param_online_status_enabled) : getString(R.string.param_online_status_disabled), Toast.LENGTH_SHORT).show();
        });

        switchNotifications.setOnCheckedChangeListener((buttonView, isChecked) -> {
            prefs.edit().putBoolean("notifications_enabled", isChecked).apply();
            Toasty.info(this, isChecked ? getString(R.string.param_notifications_enabled) : getString(R.string.param_notifications_disabled), Toast.LENGTH_SHORT).show();
        });

        if (switchAds != null) {
            switchAds.setOnCheckedChangeListener((buttonView, isChecked) -> {
                sessionManager.setAdsEnabled(isChecked);
                Toasty.info(this, isChecked ? getString(R.string.param_ads_enabled) : getString(R.string.param_ads_disabled), Toast.LENGTH_SHORT).show();
            });
        }

        switchDarkMode.setOnCheckedChangeListener((buttonView, isChecked) -> {
            prefs.edit().putBoolean("dark_mode", isChecked).apply();
            int targetMode = isChecked ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO;
            AppCompatDelegate.setDefaultNightMode(targetMode);
        });

        if (switchBiometricLogin != null) {
            switchBiometricLogin.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (isChecked && !td.teladoum.baobab.helpers.BiometricHelper.canAuthenticate(this)) {
                    Toasty.warning(this, getString(R.string.param_biometric_not_configured), Toast.LENGTH_LONG).show();
                    switchBiometricLogin.setChecked(false);
                    return;
                }
                SharedPreferences sessionPrefs = getSharedPreferences("BaobabSession", MODE_PRIVATE);
                sessionPrefs.edit().putBoolean("biometric_login_enabled", isChecked).apply();
                Toasty.info(this, isChecked ? getString(R.string.param_biometric_enabled) : getString(R.string.param_biometric_disabled), Toast.LENGTH_SHORT).show();
            });
        }

        if (btnChangeEmailParam != null) {
            btnChangeEmailParam.setOnClickListener(v -> {
                String sessionEmail = sessionManager.getEmail();
                boolean isPhoneUser = sessionEmail != null && (sessionEmail.startsWith("phone_") || sessionEmail.contains("@baobabtd.app"));
                if (isPhoneUser) {
                    showChangePhoneDialog();
                } else {
                    showChangeEmailDialog();
                }
            });
        }

        if (btnVerifyEmailParam != null) {
            btnVerifyEmailParam.setOnClickListener(v -> {
                String sessionEmail = sessionManager.getEmail();
                boolean isPhoneUser = sessionEmail != null && (sessionEmail.startsWith("phone_") || sessionEmail.contains("@baobabtd.app"));
                User currentUserObj = userRepository.getUserById(currentUserId);
                boolean isPhoneVerified = currentUserObj != null && currentUserObj.isPhoneVerified();
                com.google.firebase.auth.FirebaseUser fbUser = com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser();

                if (isPhoneUser) {
                    if (!isPhoneVerified) {
                        String phoneToVerify = currentUserObj != null && currentUserObj.getPhone() != null ? currentUserObj.getPhone() : "";
                        showPhoneVerificationDialog(phoneToVerify);
                    } else {
                        Toasty.success(this, getString(R.string.param_phone_already_verified), Toast.LENGTH_SHORT).show();
                    }
                } else {
                    if (fbUser != null) {
                        if (fbUser.isEmailVerified()) {
                            Toasty.success(this, getString(R.string.param_email_already_verified_format, fbUser.getEmail()), Toast.LENGTH_SHORT).show();
                        } else {
                            fbUser.sendEmailVerification();
                            Toasty.info(this, getString(R.string.param_email_verification_sent_format, fbUser.getEmail()), Toast.LENGTH_LONG).show();
                        }
                    } else {
                        Toasty.warning(this, getString(R.string.param_no_firebase_user), Toast.LENGTH_SHORT).show();
                    }
                }
            });
        }

        if (btnChangePasswordParam != null) {
            btnChangePasswordParam.setOnClickListener(v -> showChangePasswordDialog());
        }

        if (btnPrivacyPolicyParam != null) {
            btnPrivacyPolicyParam.setOnClickListener(v -> RegisterActivity.showPrivacyPolicyDialog(this));
        }

        if (btnAdminPanel != null) {
            btnAdminPanel.setOnClickListener(v -> startActivity(new Intent(this, AdminActivity.class)));
        }

        if (btnBlockedUsersParam != null) {
            btnBlockedUsersParam.setOnClickListener(v -> showBlockedUsersDialog());
        }

        Button btnRequestBlueBadge = findViewById(R.id.btnRequestBlueBadge);
        TextView tvCertInProgress = findViewById(R.id.tvCertInProgress);
        if (btnRequestBlueBadge != null && tvCertInProgress != null) {
            User currentUser = userRepository.getUserById(currentUserId);
            boolean isAdminOrSuperAdminOrFounder = currentUser != null && (currentUser.isAdmin() || currentUser.isSuperAdmin() || currentUser.isFondateur() || userRepository.isSuperAdmin(currentUserId));
            if (isAdminOrSuperAdminOrFounder) {
                btnRequestBlueBadge.setVisibility(View.GONE);
                tvCertInProgress.setVisibility(View.GONE);
            } else {
                FirebaseDatabase.getInstance().getReference("certification_requests").child(String.valueOf(currentUserId))
                        .addListenerForSingleValueEvent(new com.google.firebase.database.ValueEventListener() {
                            @Override
                            public void onDataChange(@NonNull com.google.firebase.database.DataSnapshot snapshot) {
                                if (snapshot.exists()) {
                                    btnRequestBlueBadge.setVisibility(View.GONE);
                                    tvCertInProgress.setVisibility(View.VISIBLE);
                                } else {
                                    btnRequestBlueBadge.setVisibility(View.VISIBLE);
                                    tvCertInProgress.setVisibility(View.GONE);
                                }
                            }

                            @Override
                            public void onCancelled(@NonNull com.google.firebase.database.DatabaseError error) {}
                        });

                String uName = currentUser != null ? currentUser.getName() : getString(R.string.param_default_user);
                String uEmail = currentUser != null ? currentUser.getEmail() : "";

                btnRequestBlueBadge.setOnClickListener(v -> showRequestBlueBadgeDialog(currentUserId, uName, uEmail, btnRequestBlueBadge, tvCertInProgress));
            }
        }
    }

    private AlertDialog currentCertDialog;
    private Uri certSelfieUri;
    private Uri certRectoUri;
    private Uri certVersoUri;
    private Uri cameraImageUri;

    private final ActivityResultLauncher<Uri> certSelfieLauncher = registerForActivityResult(
            new androidx.activity.result.contract.ActivityResultContracts.TakePicture(),
            success -> {
                if (success && cameraImageUri != null) {
                    certSelfieUri = cameraImageUri;
                    Toasty.success(this, getString(R.string.param_kyc_selfie_captured), Toast.LENGTH_SHORT).show();
                    if (currentCertDialog != null) {
                        ImageView imgPreview = currentCertDialog.findViewById(R.id.imgCertSelfiePreview);
                        if (imgPreview != null) {
                            imgPreview.setVisibility(View.VISIBLE);
                            com.bumptech.glide.Glide.with(this).load(certSelfieUri).into(imgPreview);
                        }
                        updateCertDialogSendButtonVisibility(currentCertDialog);
                    }
                }
            }
    );

    private final ActivityResultLauncher<CropImageContractOptions> certRectoLauncher = registerForActivityResult(
            new CropImageContract(),
            result -> {
                if (result.isSuccessful() && result.getUriContent() != null) {
                    certRectoUri = result.getUriContent();
                    Toasty.success(this, getString(R.string.param_kyc_recto_attached), Toast.LENGTH_SHORT).show();
                    if (currentCertDialog != null) {
                        TextView tvStatus = currentCertDialog.findViewById(R.id.tvCertFilesStatus);
                        if (tvStatus != null) {
                            tvStatus.setText(getString(R.string.param_kyc_status_format, "✔️", certVersoUri != null ? "✔️" : "❌"));
                        }
                        updateCertDialogSendButtonVisibility(currentCertDialog);
                    }
                }
            }
    );

    private final ActivityResultLauncher<CropImageContractOptions> certVersoLauncher = registerForActivityResult(
            new CropImageContract(),
            result -> {
                if (result.isSuccessful() && result.getUriContent() != null) {
                    certVersoUri = result.getUriContent();
                    Toasty.success(this, getString(R.string.param_kyc_verso_attached), Toast.LENGTH_SHORT).show();
                    if (currentCertDialog != null) {
                        TextView tvStatus = currentCertDialog.findViewById(R.id.tvCertFilesStatus);
                        if (tvStatus != null) {
                            tvStatus.setText(getString(R.string.param_kyc_status_format, certRectoUri != null ? "✔️" : "❌", "✔️"));
                        }
                        updateCertDialogSendButtonVisibility(currentCertDialog);
                    }
                }
            }
    );

    private final ActivityResultLauncher<Intent> directCertRectoGalleryLauncher =
            registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    Uri uri = result.getData().getData();
                    if (uri != null) {
                        CropImageOptions options = td.teladoum.baobab.utils.ImageUtils.getDefaultCropImageOptions();
                        options.activityTitle = getString(R.string.cert_crop_recto);
                        certRectoLauncher.launch(new CropImageContractOptions(uri, options));
                    }
                }
            });

    private final ActivityResultLauncher<Intent> directCertVersoGalleryLauncher =
            registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    Uri uri = result.getData().getData();
                    if (uri != null) {
                        CropImageOptions options = td.teladoum.baobab.utils.ImageUtils.getDefaultCropImageOptions();
                        options.activityTitle = getString(R.string.cert_crop_verso);
                        certVersoLauncher.launch(new CropImageContractOptions(uri, options));
                    }
                }
            });



    private void showRequestBlueBadgeDialog(int userId, String userName, String userEmail, Button btnRequestBlueBadge, TextView tvCertInProgress) {
        Context context = this;
        certSelfieUri = null;
        certRectoUri = null;
        certVersoUri = null;

        View dialogView = LayoutInflater.from(context).inflate(R.layout.dialog_certification_request, null);
        EditText etCertFullName = dialogView.findViewById(R.id.etCertFullName);
        Spinner spinnerDocType = dialogView.findViewById(R.id.spinnerDocType);
        EditText etCertDocNumber = dialogView.findViewById(R.id.etCertDocNumber);
        Button btnCertRecto = dialogView.findViewById(R.id.btnCertRecto);
        Button btnCertVerso = dialogView.findViewById(R.id.btnCertVerso);
        TextView tvCertFilesStatus = dialogView.findViewById(R.id.tvCertFilesStatus);
        Button btnCertSelfie = dialogView.findViewById(R.id.btnCertSelfie);
        ImageView imgCertSelfiePreview = dialogView.findViewById(R.id.imgCertSelfiePreview);

        String[] docTypes = getResources().getStringArray(R.array.param_doc_types);
        android.widget.ArrayAdapter<String> adapter = new android.widget.ArrayAdapter<>(
                context,
                android.R.layout.simple_spinner_item,
                docTypes
        );
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        if (spinnerDocType != null) spinnerDocType.setAdapter(adapter);

        if (btnCertRecto != null) {
            btnCertRecto.setOnClickListener(v -> {
                Intent intent = new Intent(Intent.ACTION_PICK);
                intent.setDataAndType(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/*");
                directCertRectoGalleryLauncher.launch(intent);
            });
        }

        if (btnCertVerso != null) {
            btnCertVerso.setOnClickListener(v -> {
                Intent intent = new Intent(Intent.ACTION_PICK);
                intent.setDataAndType(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/*");
                directCertVersoGalleryLauncher.launch(intent);
            });
        }

        if (btnCertSelfie != null) {
            btnCertSelfie.setOnClickListener(v -> {
                if (!td.teladoum.baobab.utils.CameraHelper.checkAndRequestCameraPermission(this)) {
                    return;
                }
                try {
                    java.io.File photoFile = java.io.File.createTempFile("kyc_selfie_", ".jpg", getCacheDir());
                    cameraImageUri = androidx.core.content.FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", photoFile);
                    certSelfieLauncher.launch(cameraImageUri);
                } catch (Exception e) {
                    Toasty.error(this, getString(R.string.param_camera_access_error), Toast.LENGTH_SHORT).show();
                }
            });
        }

        currentCertDialog = new AlertDialog.Builder(context)
                .setTitle(getString(R.string.param_certification_dialog_title))
                .setView(dialogView)
                .setPositiveButton(getString(R.string.param_send_request), (dialog, which) -> {
                    String fullName = etCertFullName != null ? etCertFullName.getText().toString().trim() : "";
                    String docType = spinnerDocType != null ? spinnerDocType.getSelectedItem().toString() : "CNI";
                    String docNumber = etCertDocNumber != null ? etCertDocNumber.getText().toString().trim() : "";

                    if (fullName.isEmpty() || docNumber.isEmpty() || certRectoUri == null || certVersoUri == null || certSelfieUri == null) {
                        Toasty.error(context, getString(R.string.param_fill_all_fields_and_photos), Toast.LENGTH_LONG).show();
                        return;
                    }

                    DatabaseReference reqRef = FirebaseDatabase.getInstance().getReference("certification_requests").child(String.valueOf(userId));
                    Map<String, Object> map = new HashMap<>();
                    map.put("userId", userId);
                    map.put("userName", userName);
                    map.put("userEmail", userEmail);
                    map.put("fullNameOnDoc", fullName);
                    map.put("docType", docType);
                    map.put("docNumber", docNumber);
                    map.put("rectoUri", certRectoUri.toString());
                    map.put("versoUri", certVersoUri.toString());
                    map.put("selfieUri", certSelfieUri.toString());
                    map.put("timestamp", System.currentTimeMillis());

                    reqRef.setValue(map).addOnCompleteListener(task -> {
                        if (task.isSuccessful()) {
                            Toasty.success(context, getString(R.string.param_certification_sent), Toast.LENGTH_LONG).show();
                            if (btnRequestBlueBadge != null) btnRequestBlueBadge.setVisibility(View.GONE);
                            if (tvCertInProgress != null) tvCertInProgress.setVisibility(View.VISIBLE);
                        } else {
                            Toasty.error(context, getString(R.string.param_certification_send_error), Toast.LENGTH_SHORT).show();
                        }
                    });
                })
                .setNegativeButton(getString(R.string.param_cancel), null)
                .create();

        currentCertDialog.show();
        updateCertDialogSendButtonVisibility(currentCertDialog);
    }

    private void updateCertDialogSendButtonVisibility(AlertDialog dialog) {
        if (dialog == null) return;
        Button posBtn = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        if (posBtn != null) {
            EditText etName = dialog.findViewById(R.id.etCertFullName);
            EditText etDoc = dialog.findViewById(R.id.etCertDocNumber);
            boolean hasName = etName != null && !etName.getText().toString().trim().isEmpty();
            boolean hasDoc = etDoc != null && !etDoc.getText().toString().trim().isEmpty();
            boolean valid = hasName && hasDoc && certRectoUri != null && certVersoUri != null && certSelfieUri != null;
            posBtn.setEnabled(valid);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        td.teladoum.baobab.utils.CameraHelper.onRequestPermissionsResult(requestCode, permissions, grantResults, () -> {
            try {
                java.io.File photoFile = java.io.File.createTempFile("kyc_selfie_", ".jpg", getCacheDir());
                cameraImageUri = androidx.core.content.FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", photoFile);
                if (certSelfieLauncher != null) {
                    certSelfieLauncher.launch(cameraImageUri);
                }
            } catch (Exception e) {
                Toasty.error(this, getString(R.string.param_camera_access_error), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void showChangePhoneDialog() {
        android.widget.LinearLayout layout = new android.widget.LinearLayout(this);
        layout.setOrientation(android.widget.LinearLayout.VERTICAL);
        layout.setPadding(32, 16, 32, 16);

        final EditText etOldPhone = new EditText(this);
        etOldPhone.setHint(getString(R.string.param_old_phone_hint));
        etOldPhone.setInputType(android.text.InputType.TYPE_CLASS_PHONE);
        User curUser = userRepository.getUserById(currentUserId);
        if (curUser != null && curUser.getPhone() != null) {
            etOldPhone.setText(curUser.getPhone());
        }

        final EditText etNewPhone = new EditText(this);
        etNewPhone.setHint(getString(R.string.param_new_phone_hint));
        etNewPhone.setInputType(android.text.InputType.TYPE_CLASS_PHONE);

        layout.addView(etOldPhone);
        layout.addView(etNewPhone);

        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.param_change_phone_title))
                .setMessage(getString(R.string.param_change_phone_message))
                .setView(layout)
                .setPositiveButton(getString(R.string.param_validation), (dialog, which) -> {
                    String oldPhone = etOldPhone.getText().toString().trim();
                    String newPhone = etNewPhone.getText().toString().trim();

                    if (oldPhone.isEmpty() || newPhone.isEmpty()) {
                        Toasty.warning(this, getString(R.string.param_fill_all_fields), Toast.LENGTH_SHORT).show();
                        return;
                    }

                    if (curUser != null && curUser.getPhone() != null && !oldPhone.equals(curUser.getPhone())) {
                        Toasty.error(this, getString(R.string.param_old_phone_incorrect), Toast.LENGTH_SHORT).show();
                        return;
                    }

                    if (newPhone.equals(oldPhone)) {
                        Toasty.warning(this, getString(R.string.param_new_phone_identical), Toast.LENGTH_SHORT).show();
                        return;
                    }

                    String newEmail = "phone_" + newPhone.replaceAll("[^0-9]", "") + "@baobabtd.app";
                    curUser.setPhone(newPhone);
                    curUser.setEmail(newEmail);
                    curUser.setPhoneVerified(false);

                    userRepository.updateUserProfile(currentUserId, curUser.getFirstName(), curUser.getLastName(), curUser.getDob(), curUser.getNeighborhood(), curUser.getCity(), curUser.getCountry(), curUser.getProfileImage(), curUser.getProfession(), curUser.getRelationshipStatus(), curUser.getGender(), newPhone, curUser.getBio());
                    userRepository.updateUserEmail(currentUserId, newEmail);
                    sessionManager.createSession(currentUserId, sessionManager.getName(), newEmail, sessionManager.getProfileImage());

                    Toasty.success(this, getString(R.string.param_phone_updated_success), Toast.LENGTH_LONG).show();
                    loadSettings();
                })
                .setNegativeButton(getString(R.string.param_cancel), null)
                .show();
    }

    private void showChangeEmailDialog() {
        android.widget.LinearLayout layout = new android.widget.LinearLayout(this);
        layout.setOrientation(android.widget.LinearLayout.VERTICAL);
        layout.setPadding(32, 16, 32, 16);

        TextView tvOldEmail = new TextView(this);
        tvOldEmail.setText(getString(R.string.label_old_email) + sessionManager.getEmail());
        tvOldEmail.setTextColor(android.graphics.Color.GRAY);
        tvOldEmail.setTextSize(13);
        tvOldEmail.setPadding(0, 0, 0, 16);
        layout.addView(tvOldEmail);

        EditText etNewEmail = new EditText(this);
        etNewEmail.setHint(getString(R.string.param_new_email_hint));
        layout.addView(etNewEmail);

        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.param_change_email_title))
                .setMessage(getString(R.string.param_change_email_message))
                .setView(layout)
                .setPositiveButton(getString(R.string.param_validation), (dialog, which) -> {
                    String newEmail = etNewEmail.getText().toString().trim();
                    String oldEmail = sessionManager.getEmail();

                    if (newEmail.isEmpty()) {
                        Toasty.warning(this, getString(R.string.toast_enter_new_email), Toast.LENGTH_SHORT).show();
                        return;
                    }

                    if (newEmail.equalsIgnoreCase(oldEmail)) {
                        Toasty.error(this, getString(R.string.toast_email_must_be_different), Toast.LENGTH_SHORT).show();
                        return;
                    }

                    boolean success = userRepository.updateUserEmail(currentUserId, newEmail);
                    if (success) {
                        sessionManager.createSession(currentUserId, sessionManager.getName(), newEmail);
                        Toasty.success(this, getString(R.string.param_email_updated_success), Toast.LENGTH_SHORT).show();
                        loadSettings();
                    } else {
                        Toasty.error(this, getString(R.string.param_email_update_error), Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton(getString(R.string.param_cancel), null)
                .show();
    }

    private void showChangePasswordDialog() {
        android.widget.LinearLayout layout = new android.widget.LinearLayout(this);
        layout.setOrientation(android.widget.LinearLayout.VERTICAL);
        layout.setPadding(32, 16, 32, 16);

        EditText etOldPass = new EditText(this);
        etOldPass.setHint(getString(R.string.param_old_password_hint));
        etOldPass.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);

        EditText etNewPass = new EditText(this);
        etNewPass.setHint(getString(R.string.param_new_password_hint));
        etNewPass.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);

        layout.addView(etOldPass);
        layout.addView(etNewPass);

        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.param_change_password_title))
                .setView(layout)
                .setPositiveButton(getString(R.string.param_validate), (dialog, which) -> {
                    String oldP = etOldPass.getText().toString();
                    String newP = etNewPass.getText().toString();
                    if (oldP.isEmpty() || newP.isEmpty()) {
                        Toasty.warning(this, getString(R.string.param_fill_all_fields), Toast.LENGTH_SHORT).show();
                        return;
                    }
                    User u = userRepository.getUserById(currentUserId);
                    if (u != null) {
                        String storedHash = u.getPassword();
                        String oldHash = PasswordUtils.hashPassword(oldP);
                        if (storedHash != null && (storedHash.equals(oldHash) || storedHash.equals(oldP))) {
                            userRepository.updateUserPassword(currentUserId, PasswordUtils.hashPassword(newP));
                            Toasty.success(this, getString(R.string.param_password_updated_success), Toast.LENGTH_SHORT).show();
                        } else {
                            Toasty.error(this, getString(R.string.param_old_password_incorrect), Toast.LENGTH_SHORT).show();
                        }
                    }
                })
                .setNegativeButton(getString(R.string.param_cancel), null)
                .show();
    }

    private void showPhoneVerificationDialog(String phone) {
        if (phone == null || phone.trim().isEmpty()) {
            Toasty.warning(this, getString(R.string.param_no_phone_registered), Toast.LENGTH_SHORT).show();
            return;
        }

        String formattedPhone = phone.trim();
        if (!formattedPhone.startsWith("+")) {
            formattedPhone = "+" + formattedPhone;
        }

        android.app.Activity activity = this;
        com.google.firebase.auth.FirebaseAuth mAuth = com.google.firebase.auth.FirebaseAuth.getInstance();

        Toasty.info(activity, getString(R.string.param_sms_sending_format, formattedPhone), Toast.LENGTH_LONG).show();

        com.google.firebase.auth.PhoneAuthProvider.OnVerificationStateChangedCallbacks mCallbacks = new com.google.firebase.auth.PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
            @Override
            public void onVerificationCompleted(@NonNull com.google.firebase.auth.PhoneAuthCredential credential) {
                mAuth.signInWithCredential(credential).addOnCompleteListener(activity, task -> {
                    if (task.isSuccessful()) {
                        User curUser = userRepository.getUserById(currentUserId);
                        if (curUser != null) {
                            curUser.setPhoneVerified(true);
                            userRepository.updateUserProfile(currentUserId, curUser.getFirstName(), curUser.getLastName(), curUser.getDob(), curUser.getNeighborhood(), curUser.getCity(), curUser.getCountry(), curUser.getProfileImage(), curUser.getProfession(), curUser.getRelationshipStatus(), curUser.getGender(), curUser.getPhone(), curUser.getBio());
                        }
                        Toasty.success(activity, getString(R.string.param_sms_phone_verified), Toast.LENGTH_SHORT).show();
                        loadSettings();
                    } else {
                        Toasty.error(activity, getString(R.string.param_auto_verification_failed), Toast.LENGTH_SHORT).show();
                    }
                });
            }

            @Override
            public void onVerificationFailed(@NonNull com.google.firebase.FirebaseException e) {
                Toasty.error(activity, getString(R.string.param_sms_send_error_format, e.getLocalizedMessage()), Toast.LENGTH_LONG).show();
            }

            @Override
            public void onCodeSent(@NonNull String verificationId,
                                   @NonNull com.google.firebase.auth.PhoneAuthProvider.ForceResendingToken token) {
                Toasty.success(activity, getString(R.string.param_sms_code_sent), Toast.LENGTH_SHORT).show();
                showSmsOtpInputPromptForParam(activity, verificationId);
            }
        };

        com.google.firebase.auth.PhoneAuthOptions options =
                com.google.firebase.auth.PhoneAuthOptions.newBuilder(mAuth)
                        .setPhoneNumber(formattedPhone)
                        .setTimeout(60L, java.util.concurrent.TimeUnit.SECONDS)
                        .setActivity(activity)
                        .setCallbacks(mCallbacks)
                        .build();
        com.google.firebase.auth.PhoneAuthProvider.verifyPhoneNumber(options);
    }

    private void showSmsOtpInputPromptForParam(android.app.Activity activity, String verificationId) {
        final EditText etOtp = new EditText(activity);
        etOtp.setHint(getString(R.string.param_otp_hint));
        etOtp.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);

        new AlertDialog.Builder(activity)
                .setTitle(getString(R.string.param_otp_dialog_title))
                .setMessage(getString(R.string.param_otp_dialog_message))
                .setView(etOtp)
                .setPositiveButton(getString(R.string.param_validate), (dialog, which) -> {
                    String code = etOtp.getText().toString().trim();
                    if (code.length() < 4) {
                        Toasty.error(activity, getString(R.string.param_invalid_code), Toast.LENGTH_SHORT).show();
                        return;
                    }

                    com.google.firebase.auth.PhoneAuthCredential credential =
                            com.google.firebase.auth.PhoneAuthProvider.getCredential(verificationId, code);

                    com.google.firebase.auth.FirebaseAuth.getInstance().signInWithCredential(credential)
                            .addOnCompleteListener(activity, task -> {
                                if (task.isSuccessful()) {
                                    User curUser = userRepository.getUserById(currentUserId);
                                    if (curUser != null) {
                                        curUser.setPhoneVerified(true);
                                        userRepository.updateUserProfile(currentUserId, curUser.getFirstName(), curUser.getLastName(), curUser.getDob(), curUser.getNeighborhood(), curUser.getCity(), curUser.getCountry(), curUser.getProfileImage(), curUser.getProfession(), curUser.getRelationshipStatus(), curUser.getGender(), curUser.getPhone(), curUser.getBio());
                                    }
                                    Toasty.success(activity, getString(R.string.param_phone_verified_success), Toast.LENGTH_SHORT).show();
                                    loadSettings();
                                } else {
                                    Toasty.error(activity, getString(R.string.param_otp_incorrect_or_expired), Toast.LENGTH_LONG).show();
                                }
                            });
                })
                .setNegativeButton(getString(R.string.param_cancel), null)
                .show();
    }

    private void showBlockedUsersDialog() {
        List<Integer> blockedIds = userRepository.getBlockedUserIds(currentUserId);
        if (blockedIds == null || blockedIds.isEmpty()) {
            Toasty.info(this, getString(R.string.param_no_blocked_users), Toast.LENGTH_SHORT).show();
            return;
        }

        List<User> blockedUsers = new ArrayList<>();
        for (int id : blockedIds) {
            User u = userRepository.getUserById(id);
            if (u != null) blockedUsers.add(u);
        }

        String[] names = new String[blockedUsers.size()];
        for (int i = 0; i < blockedUsers.size(); i++) {
            names[i] = blockedUsers.get(i).getName() != null ? blockedUsers.get(i).getName() : getString(R.string.param_default_user);
        }

        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.param_blocked_users_title))
                .setItems(names, (dialog, which) -> {
                    User target = blockedUsers.get(which);
                    new AlertDialog.Builder(this)
                            .setTitle(getString(R.string.param_unblock_user_title_format, target.getName()))
                            .setPositiveButton(getString(R.string.param_unblock), (d, w) -> {
                                userRepository.unblockUser(currentUserId, target.getId());
                                Toasty.success(this, getString(R.string.param_user_unblocked_format, target.getName()), Toast.LENGTH_SHORT).show();
                            })
                            .setNegativeButton(getString(R.string.param_cancel), null)
                            .show();
                })
                .setNegativeButton(getString(R.string.param_close), null)
                .show();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.parametre_menu, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == R.id.action_delete_account) {
            showDeleteAccountConfirmationDialog();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    // L'identite Firebase doit correspondre au compte Baobab TD en session.
    private boolean isAccountOwner(FirebaseUser user, int userId) {
        if (user == null || userId <= 0 || sessionManager.getUserId() != userId) return false;
        User profile = userRepository.getUserById(userId);
        return profile != null && profile.getFirebaseUid() != null
                && user.getUid().equals(profile.getFirebaseUid());
    }

    private void showDeleteAccountConfirmationDialog() {
        FirebaseUser firebaseUser = FirebaseAuth.getInstance().getCurrentUser();
        final int userId = currentUserId;
        if (!isAccountOwner(firebaseUser, userId)) {
            Toasty.error(this, "Session non vérifiée. Reconnectez-vous.", Toast.LENGTH_LONG).show();
            return;
        }

        boolean phoneProvider = false;
        boolean passwordProvider = false;
        for (com.google.firebase.auth.UserInfo info : firebaseUser.getProviderData()) {
            if (PhoneAuthProvider.PROVIDER_ID.equals(info.getProviderId())) phoneProvider = true;
            if (EmailAuthProvider.PROVIDER_ID.equals(info.getProviderId())) passwordProvider = true;
        }
        // Pour les comptes téléphone, verifier par le numero Firebase authentifie,
        // jamais avec un numero saisi librement ou seulement present dans la session locale.
        if (phoneProvider) {
            String phone = firebaseUser.getPhoneNumber();
            if (phone == null || phone.isEmpty() || !phone.startsWith("+")) {
                Toasty.error(this, "Numéro Firebase introuvable pour ce compte.", Toast.LENGTH_LONG).show();
                return;
            }
            new AlertDialog.Builder(this)
                    .setTitle("Confirmation par SMS")
                    .setMessage("Un code sera envoyé au numéro enregistré sur votre compte : "
                            + phone + ". Confirmez pour poursuivre.")
                    .setPositiveButton("Envoyer le SMS", (dialog, which) ->
                            startDeleteAccountSmsVerification(firebaseUser, userId, phone))
                    .setNegativeButton(getString(R.string.param_cancel), null)
                    .show();
            return;
        }
        if (passwordProvider && firebaseUser.getEmail() != null) {
            showDeletePasswordPrompt(firebaseUser, userId);
        } else {
            Toasty.warning(this, "Ce type de connexion nécessite une nouvelle authentification "
                    + "adaptée à son fournisseur.", Toast.LENGTH_LONG).show();
        }
    }

    private void showDeletePasswordPrompt(FirebaseUser user, int userId) {
        EditText password = new EditText(this);
        password.setHint("Mot de passe actuel");
        password.setSingleLine(true);
        password.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        int padding = (int) (20 * getResources().getDisplayMetrics().density);
        android.widget.LinearLayout box = new android.widget.LinearLayout(this);
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        box.setPadding(padding, padding / 2, padding, 0);
        box.addView(password);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Vérifier votre identité")
                .setMessage("Saisissez le mot de passe du compte avant la suppression.")
                .setView(box)
                .setPositiveButton("Vérifier", null)
                .setNegativeButton(getString(R.string.param_cancel), null)
                .create();
        dialog.setOnShowListener(ignored -> {
            Button confirm = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            confirm.setOnClickListener(v -> {
                String value = password.getText().toString();
                if (value.isEmpty()) { password.setError("Mot de passe obligatoire"); return; }
                confirm.setEnabled(false);
                user.reauthenticate(EmailAuthProvider.getCredential(user.getEmail(), value))
                        .addOnCompleteListener(this, result -> {
                            password.setText("");
                            confirm.setEnabled(true);
                            if (!result.isSuccessful()) {
                                password.setError("Mot de passe incorrect ou vérification impossible");
                                return;
                            }
                            if (!isStillSameAccount(user, userId)) return;
                            dialog.dismiss();
                            confirmScheduledAccountDeletion(user.getUid(), userId);
                        });
            });
        });
        dialog.show();
    }

    private void startDeleteAccountSmsVerification(FirebaseUser user, int userId,
                                                   String phone) {
        if (!isStillSameAccount(user, userId)) return;
        final boolean[] verified = {false};
        PhoneAuthProvider.OnVerificationStateChangedCallbacks callbacks =
                new PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
                    @Override
                    public void onVerificationCompleted(@NonNull PhoneAuthCredential credential) {
                        verifyDeletionPhoneCredential(user, userId, credential, verified);
                    }
                    @Override
                    public void onVerificationFailed(@NonNull FirebaseException error) {
                        Toasty.error(ParametreActivity.this,
                                "Échec de la vérification SMS. Réessayez.", Toast.LENGTH_LONG).show();
                    }
                    @Override
                    public void onCodeSent(@NonNull String verificationId,
                                           @NonNull PhoneAuthProvider.ForceResendingToken token) {
                        showDeleteSmsCodeDialog(user, userId, verificationId, verified);
                    }
                };
        try {
            PhoneAuthOptions options = PhoneAuthOptions.newBuilder(FirebaseAuth.getInstance())
                    .setPhoneNumber(phone)
                    .setTimeout(60L, TimeUnit.SECONDS)
                    .setActivity(this)
                    .setCallbacks(callbacks)
                    .build();
            PhoneAuthProvider.verifyPhoneNumber(options);
        } catch (Exception exception) {
            Toasty.error(this, "Impossible de lancer l'envoi du SMS.", Toast.LENGTH_LONG).show();
        }
    }

    private void showDeleteSmsCodeDialog(FirebaseUser user, int userId,
                                         String verificationId, boolean[] verified) {
        if (verified[0] || !isStillSameAccount(user, userId)) return;
        EditText codeField = new EditText(this);
        codeField.setHint("Code reçu par SMS");
        codeField.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        codeField.setSingleLine(true);
        int padding = (int) (20 * getResources().getDisplayMetrics().density);
        android.widget.LinearLayout box = new android.widget.LinearLayout(this);
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        box.setPadding(padding, padding / 2, padding, 0);
        box.addView(codeField);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Vérifier le code SMS")
                .setMessage("Saisissez le code envoyé par Firebase au numéro de votre compte.")
                .setView(box)
                .setPositiveButton("Vérifier", null)
                .setNegativeButton(getString(R.string.param_cancel), null)
                .create();
        dialog.setOnShowListener(ignored -> {
            Button confirm = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            confirm.setOnClickListener(v -> {
                String code = codeField.getText().toString().trim();
                if (code.length() < 4 || code.length() > 8) {
                    codeField.setError("Code SMS invalide");
                    return;
                }
                confirm.setEnabled(false);
                PhoneAuthCredential credential = PhoneAuthProvider.getCredential(verificationId, code);
                // Reauthentifier le compte courant, NE PAS signInWithCredential.
                verifyDeletionPhoneCredential(user, userId, credential, verified, () -> {
                    confirm.setEnabled(true);
                    if (verified[0]) dialog.dismiss();
                    else codeField.setError("Code incorrect ou expiré");
                    codeField.setText("");
                });
            });
        });
        dialog.show();
    }

    private void verifyDeletionPhoneCredential(FirebaseUser user, int userId,
                                               PhoneAuthCredential credential, boolean[] verified) {
        verifyDeletionPhoneCredential(user, userId, credential, verified, null);
    }

    private void verifyDeletionPhoneCredential(FirebaseUser user, int userId,
                                               PhoneAuthCredential credential, boolean[] verified,
                                               Runnable afterVerification) {
        if (verified[0] || !isStillSameAccount(user, userId)) return;
        user.reauthenticate(credential).addOnCompleteListener(this, task -> {
            if (task.isSuccessful() && !verified[0] && isStillSameAccount(user, userId)) {
                verified[0] = true;
                confirmScheduledAccountDeletion(user.getUid(), userId);
            } else if (!task.isSuccessful()) {
                Toasty.error(this, "Code SMS incorrect ou vérification échouée.",
                        Toast.LENGTH_SHORT).show();
            }
            if (afterVerification != null) afterVerification.run();
        });
    }

    private boolean isStillSameAccount(FirebaseUser original, int userId) {
        FirebaseUser active = FirebaseAuth.getInstance().getCurrentUser();
        return original != null && active != null
                && original.getUid().equals(active.getUid()) && isAccountOwner(active, userId);
    }

    private void confirmScheduledAccountDeletion(String verifiedUid, int verifiedUserId) {
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.param_delete_account_title))
                .setMessage(getString(R.string.param_delete_account_message)
                        + "\n\n⚠️ " + getString(R.string.param_delete_account_grace_period_warning))
                .setPositiveButton(getString(R.string.param_delete), (dialog, which) -> {
                    FirebaseUser active = FirebaseAuth.getInstance().getCurrentUser();
                    if (active == null || !verifiedUid.equals(active.getUid())
                            || !isAccountOwner(active, verifiedUserId)) {
                        Toasty.error(this, "La session a changé. Réessayez.", Toast.LENGTH_LONG).show();
                        return;
                    }
                    // Conservation du délai de grâce du UserRepository existant.
                    userRepository.scheduleAccountDeletion(verifiedUserId);
                    sessionManager.logout();
                    FirebaseAuth.getInstance().signOut();
                    Intent intent = new Intent(this, LoginActivity.class);
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    finish();
                })
                .setNegativeButton(getString(R.string.param_cancel), null)
                .show();
    }
}
