package td.teladoum.baobab.activities;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.util.Base64;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.facebook.CallbackManager;
import com.facebook.FacebookCallback;
import com.facebook.FacebookException;
import com.facebook.GraphRequest;
import com.facebook.login.LoginResult;
import com.facebook.login.widget.LoginButton;
import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.tasks.Task;

import org.json.JSONObject;

import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Locale;

import es.dmoral.toasty.Toasty;
import td.teladoum.baobab.R;
import td.teladoum.baobab.helpers.LocaleHelper;
import td.teladoum.baobab.models.User;
import td.teladoum.baobab.repositories.NotificationRepository;
import td.teladoum.baobab.repositories.UserRepository;
import td.teladoum.baobab.utils.PasswordUtils;
import td.teladoum.baobab.utils.SessionManager;

/**
 * Activité de connexion (Login).
 * Gère l'authentification locale (Email/Mot de passe), la connexion Google SignIn et Facebook Login,
 * la connexion automatique avec "Se souvenir de moi" et le déverrouillage par empreinte biométrique.
 */
public class LoginActivity extends AppCompatActivity {

    private EditText etLoginEmail, etPassword;
    private Button btnLogin, btnGoogleLogin;
    private LoginButton btnFacebookLogin;
    private TextView tvRegister, tvForgotPassword;
    private ProgressBar progressBar;
    private android.widget.LinearLayout phoneLayout;
    private Button btnSelectCountry;
    private td.teladoum.baobab.helpers.CountryPhoneHelper.Country selectedCountry = new td.teladoum.baobab.helpers.CountryPhoneHelper.Country("Tchad", "+235", 8);

    private td.teladoum.baobab.viewmodels.LoginViewModel loginViewModel;
    private UserRepository userRepository;
    private SessionManager sessionManager;

    private GoogleSignInClient googleSignInClient;
    private CallbackManager callbackManager;
    private boolean loginInProgress = false;


    private final ActivityResultLauncher<Intent> googleSignInLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.StartActivityForResult(),
                    result -> {
                        if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                            Task<GoogleSignInAccount> task =
                                    GoogleSignIn.getSignedInAccountFromIntent(result.getData());
                            handleGoogleSignInResult(task);
                        }
                    }
            );

    /**
     * Point d'entrée de l'activité de connexion : initialisation des vues,
     * configuration de l'authentification Google/Facebook et des écouteurs.
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        //   androidx.activity.EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);

        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (controller != null) {
            // true = icônes sombres (pour fond clair), false = icônes blanches (pour fond sombre)
            controller.setAppearanceLightStatusBars(true);
            controller.setAppearanceLightNavigationBars(true);
        }

        SharedPreferences prefs = getSharedPreferences("MessagesSession", MODE_PRIVATE);
        boolean darkMode = prefs.getBoolean("dark_mode", false);
        int targetMode = darkMode ? androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES : androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO;
        if (androidx.appcompat.app.AppCompatDelegate.getDefaultNightMode() != targetMode) {
            androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(targetMode);
        }

        try {
            PackageInfo info = getPackageManager().getPackageInfo(
                    getPackageName(),
                    PackageManager.GET_SIGNING_CERTIFICATES
            );

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                for (Signature signature : info.signingInfo.getApkContentsSigners()) {
                    MessageDigest md = MessageDigest.getInstance("SHA");
                    md.update(signature.toByteArray());
                    Log.d("FB_HASH", Base64.encodeToString(md.digest(), Base64.DEFAULT));
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        setContentView(R.layout.activity_login);

        td.teladoum.baobab.utils.WindowUtils.setupEdgeToEdge(this);

        TextView btnLangFrench = findViewById(R.id.btnLangFrench);
        TextView btnLangEnglish = findViewById(R.id.btnLangEnglish);
        TextView btnLangArabic = findViewById(R.id.btnLangArabic);
        TextView btnLangChinese = findViewById(R.id.btnLangChinese);

        String currentLang = LocaleHelper.getPersistedLanguage(this, "fr");
        highlightLanguageButton(currentLang, btnLangFrench, btnLangEnglish, btnLangArabic, btnLangChinese);

        if (btnLangFrench != null) {
            btnLangFrench.setOnClickListener(v -> changeLanguage("fr"));
        }
        if (btnLangEnglish != null) {
            btnLangEnglish.setOnClickListener(v -> changeLanguage("en"));
        }
        if (btnLangArabic != null) {
            btnLangArabic.setOnClickListener(v -> changeLanguage("ar"));
        }
        if (btnLangChinese != null) {
            btnLangChinese.setOnClickListener(v -> changeLanguage("zh"));
        }

        etLoginEmail = findViewById(R.id.etLoginEmail);
        if (etLoginEmail != null) {
            etLoginEmail.setHint(getString(R.string.hint_email_or_phone));
        }
        phoneLayout = findViewById(R.id.phone_layout);
        etLoginEmail.addTextChangedListener(new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                String input = s.toString().trim();
                if (input.startsWith("00")) {
                    String corrected = "+" + input.substring(2);
                    etLoginEmail.setText(corrected);
                    etLoginEmail.setSelection(corrected.length());
                    return;
                }

                boolean isPhone = !input.isEmpty() && !UserRepository.isEmailInput(input) && input.matches("^[0-9+]+$");
                if (isPhone) {
                    if (phoneLayout != null) phoneLayout.setVisibility(View.VISIBLE);

                    if (!input.startsWith("+") && input.matches("^(235|237|225|33|221|223|226|227|242|243|32|1)[0-9].*")) {
                        String corrected = "+" + input;
                        etLoginEmail.setText(corrected);
                        etLoginEmail.setSelection(corrected.length());
                    }

                    td.teladoum.baobab.helpers.CountryPhoneHelper.Country detected = td.teladoum.baobab.helpers.CountryPhoneHelper.detectCountryFromInput(input);
                    if (detected != null) {
                        selectedCountry = detected;
                        if (btnSelectCountry != null) {
                            btnSelectCountry.setText(detected.name + " (" + detected.code + ")");
                        }
                    }
                } else {
                    if (phoneLayout != null) phoneLayout.setVisibility(View.GONE);
                }
            }

            @Override
            public void afterTextChanged(android.text.Editable s) {}
        });
        etPassword = findViewById(R.id.etPassword);
        btnLogin = findViewById(R.id.btnLogin);
        btnGoogleLogin = findViewById(R.id.btnGoogleLogin);
        btnFacebookLogin = findViewById(R.id.btnFacebookLogin);
        tvRegister = findViewById(R.id.tvRegister);
        tvForgotPassword = findViewById(R.id.tvForgotPassword);
        progressBar = findViewById(R.id.progressBar);
        btnSelectCountry = findViewById(R.id.btnSelectCountry);
        if (btnSelectCountry != null) {
            btnSelectCountry.setOnClickListener(v -> {
                td.teladoum.baobab.helpers.CountryPhoneHelper.showCountrySelectorDialog(this, country -> {
                    selectedCountry = country;
                    btnSelectCountry.setText(country.name + " (" + country.code + ")");
                    if (etLoginEmail != null) {
                        etLoginEmail.setText(country.code);
                        etLoginEmail.setSelection(etLoginEmail.getText().length());
                    }
                });
            });
        }

        loginViewModel = new androidx.lifecycle.ViewModelProvider(this).get(td.teladoum.baobab.viewmodels.LoginViewModel.class);
        loginViewModel.getIsLoadingLiveData().observe(this, isLoading -> {
            if (progressBar != null) progressBar.setVisibility(isLoading ? View.VISIBLE : View.GONE);
            if (btnLogin != null) btnLogin.setEnabled(!isLoading);
            if (btnGoogleLogin != null) btnGoogleLogin.setEnabled(!isLoading);
            if (btnFacebookLogin != null) btnFacebookLogin.setEnabled(!isLoading);
            setFieldsInteractable(!isLoading);
            if (isLoading) {
                setAuxiliaryViewsVisibility(View.GONE);
            }
        });
        loginViewModel.getErrorMessageLiveData().observe(this, msg -> {
            loginInProgress = false;
            if (msg != null && !msg.isEmpty()) {
                Toasty.error(this, msg, Toasty.LENGTH_SHORT).show();
                setAuxiliaryViewsVisibility(View.VISIBLE);
                setFieldsInteractable(true);
                if (progressBar != null) progressBar.setVisibility(View.GONE);
            }
        });
        loginViewModel.getLoginSuccessLiveData().observe(this, user -> {
            loginInProgress = false;
            if (user != null) {
                checkSuspiciousLogin();

                com.google.firebase.auth.FirebaseUser fbUser = com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser();
                userRepository.syncAllUsersFromCloud(() -> {
                    User loggedUser = null;
                    if (fbUser != null && fbUser.getEmail() != null) {
                        String email = fbUser.getEmail();
                        String fbUid = fbUser.getUid();
                        User dbUser = userRepository.getUserByEmail(email);
                        if (dbUser == null && fbUid != null) {
                            dbUser = userRepository.getUserByFirebaseUid(fbUid);
                        }
                        if (dbUser != null) {
                            loggedUser = dbUser;
                            sessionManager.createSession(dbUser.getId(), dbUser.getName(), dbUser.getEmail(), dbUser.getProfileImage(), fbUid);
                            sessionManager.setProfileCreated(true);
                        } else {
                            int generatedId = Math.abs(email.toLowerCase().hashCode());
                            String displayName = fbUser.getDisplayName() != null ? fbUser.getDisplayName() : email;
                            String photoUrl = fbUser.getPhotoUrl() != null ? fbUser.getPhotoUrl().toString() : null;
                            sessionManager.createSession(generatedId, displayName, email, photoUrl, fbUid);
                            sessionManager.setProfileCreated(true);
                            loggedUser = userRepository.getUserById(generatedId);
                        }
                    } else if (sessionManager.getUserId() != -1) {
                        loggedUser = userRepository.getUserById(sessionManager.getUserId());
                    }

                    final User finalLoggedUser = loggedUser;

                    runOnUiThread(() -> {
                        checkAccountDeletionAndProceed(finalLoggedUser, () -> {
                            if (!canEnterApplication()) {
                                showEmailVerificationRequiredDialog();
                                com.google.firebase.auth.FirebaseAuth
                                        .getInstance()
                                        .signOut();
                                sessionManager.logout();
                                return;
                            }

                            if (finalLoggedUser != null && finalLoggedUser.isSuspended()) {
                                Toasty.error(
                                        this,
                                        "Compte suspendu",
                                        Toast.LENGTH_LONG
                                ).show();
                                com.google.firebase.auth.FirebaseAuth
                                        .getInstance()
                                        .signOut();
                                sessionManager.logout();
                                return;
                            }

                            td.teladoum.baobab.helpers
                                    .PresenceManager
                                    .updatePresence(
                                            this,
                                            true
                                    );

                            Toasty.success(
                                    this,
                                    "Bienvenue",
                                    Toast.LENGTH_SHORT
                            ).show();

                            Intent intent =
                                    new Intent(
                                            LoginActivity.this,
                                            AcceuilActivity.class
                                    );

                            intent.addFlags(
                                    Intent.FLAG_ACTIVITY_NEW_TASK
                                    | Intent.FLAG_ACTIVITY_CLEAR_TASK
                            );

                            startActivity(intent);

                            finish();
                        });
                    });
                });
            }
        });

        userRepository = new UserRepository(this);
        sessionManager = new SessionManager(this);

        int btnBioId = getResources().getIdentifier("btnBiometricLogin", "id", getPackageName());
        View btnBiometricLogin = btnBioId != 0 ? findViewById(btnBioId) : null;
        if (btnBiometricLogin != null) {
            SharedPreferences sessionPrefs = getSharedPreferences("BaobabSession", MODE_PRIVATE);
            boolean biometricEnabled = sessionPrefs.getBoolean("biometric_login_enabled", false);
            if (biometricEnabled && td.teladoum.baobab.helpers.BiometricHelper.canAuthenticate(this)) {
                btnBiometricLogin.setVisibility(View.VISIBLE);
                btnBiometricLogin.setOnClickListener(v -> {
                    td.teladoum.baobab.helpers.BiometricHelper.showBiometricPrompt(this, () -> {
                        performBiometricLogin();
                    }, () -> {
                        Toasty.info(this, getString(R.string.login_biometric_cancelled), Toasty.LENGTH_SHORT).show();
                    });
                });
            } else {
                btnBiometricLogin.setVisibility(View.GONE);
            }
        }

        if (tvForgotPassword != null) {
            tvForgotPassword.setOnClickListener(v -> showForgotPasswordDialog());
        }

        setupGoogleSignIn();
        setupFacebookLogin();

        etPassword.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_DONE || (event != null && event.getKeyCode() == android.view.KeyEvent.KEYCODE_ENTER && event.getAction() == android.view.KeyEvent.ACTION_DOWN)) {
                btnLogin.performClick();
                return true;
            }
            return false;
        });

        btnLogin.setOnClickListener(v -> {
            if (loginInProgress) return;

            String identifier = etLoginEmail.getText().toString().trim();
            String password = etPassword.getText().toString().trim();

            if (identifier.isEmpty()) {
                etLoginEmail.setError(getString(R.string.hint_email_or_phone));
                return;
            }

            if (password.isEmpty()) {
                etPassword.setError(getString(R.string.error_password_required));
                return;
            }

            loginInProgress = true;
            setAuxiliaryViewsVisibility(View.GONE);
            if (progressBar != null) progressBar.setVisibility(View.VISIBLE);
            loginViewModel.login(identifier, password);
        });

        tvRegister.setOnClickListener(v -> {
            Intent intent = new Intent(LoginActivity.this, RegisterActivity.class);
            startActivity(intent);
        });

        if (savedInstanceState != null) {
            String savedEmail = savedInstanceState.getString("saved_email");
            String savedPassword = savedInstanceState.getString("saved_password");
            if (savedEmail != null && etLoginEmail != null) etLoginEmail.setText(savedEmail);
            if (savedPassword != null && etPassword != null) etPassword.setText(savedPassword);
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (etLoginEmail != null) outState.putString("saved_email", etLoginEmail.getText().toString());
        if (etPassword != null) outState.putString("saved_password", etPassword.getText().toString());
    }

    private boolean canSendVerificationEmail() {
        SharedPreferences prefs = getSharedPreferences("SecurityPrefs", MODE_PRIVATE);
        long lastTime = prefs.getLong("last_verification_email_time", 0);
        long currentTime = System.currentTimeMillis();
        long fifteenMinutes = 15 * 60 * 1000L;
        if (currentTime - lastTime < fifteenMinutes) {
            return false;
        }
        prefs.edit().putLong("last_verification_email_time", currentTime).apply();
        return true;
    }

    /**
     * Appelée au démarrage de l'activité, déclenche la vérification de connexion automatique.
     */
    @Override
    protected void onStart() {
        super.onStart();
        checkAndAutoLogin();
    }

    /**
     * Vérifie si une session valide existe déjà pour connecter automatiquement l'utilisateur.
     */
    private void checkAndAutoLogin() {
        if (sessionManager == null || userRepository == null) return;

        com.google.firebase.auth.FirebaseUser fbUser = com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser();
        if (sessionManager.isLoggedIn() || fbUser != null) {
            userRepository.syncAllUsersFromCloud(() -> {
                if (fbUser != null && (!sessionManager.isLoggedIn() || sessionManager.getUserId() == -1)) {
                    String email = fbUser.getEmail();
                    String fbUid = fbUser.getUid();
                    if (email != null && !email.trim().isEmpty()) {
                        User user = userRepository.getUserByEmail(email);
                        if (user == null && fbUid != null) {
                            user = userRepository.getUserByFirebaseUid(fbUid);
                        }
                        if (user != null) {
                            sessionManager.createSession(user.getId(), user.getName(), user.getEmail(), user.getProfileImage(), fbUid);
                        } else {
                            String displayName = fbUser.getDisplayName() != null ? fbUser.getDisplayName() : email;
                            String photoUrl = fbUser.getPhotoUrl() != null ? fbUser.getPhotoUrl().toString() : null;
                            User socialUser = userRepository.findOrCreateSocialUser(email, displayName, photoUrl);
                            if (socialUser != null) {
                                sessionManager.createSession(socialUser.getId(), socialUser.getName(), socialUser.getEmail(), socialUser.getProfileImage(), fbUid);
                            }
                        }
                    }
                }
                if (sessionManager.isLoggedIn() && sessionManager.getUserId() != -1) {
                    User user = userRepository.getUserById(sessionManager.getUserId());
                    if (user != null && user.getProfileImage() != null && !user.getProfileImage().isEmpty()) {
                        sessionManager.setProfileImage(user.getProfileImage());
                    }
                    runOnUiThread(() -> {
                        checkAccountDeletionAndProceed(user, () -> {
                            Intent intent = new Intent(LoginActivity.this, AcceuilActivity.class);
                            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                            startActivity(intent);
                            finish();
                        });
                    });
                }
            });
        }
    }

    /**
     * Affiche la boîte de dialogue de récupération de mot de passe oublié par e-mail.
     */
    private void showForgotPasswordDialog() {
        EditText etResetEmail = new EditText(this);
        etResetEmail.setHint("Entrez votre adresse email");

        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.login_forgot_password_title))
                .setMessage(getString(R.string.login_forgot_password_msg))
                .setView(etResetEmail)
                .setPositiveButton("Envoyer l'e-mail", (dialog, which) -> {
                    String resetEmail = etResetEmail.getText().toString().trim();
                    if (resetEmail.isEmpty()) {
                        Toasty.warning(this, "Email requis", Toast.LENGTH_SHORT).show();
                        return;
                    }

                    com.google.firebase.auth.FirebaseAuth.getInstance().sendPasswordResetEmail(resetEmail)
                            .addOnCompleteListener(task -> {
                                if (task.isSuccessful()) {
                                    Toasty.success(this, "E-mail de réinitialisation envoyé avec succès ! Veuillez vérifier votre boîte de réception.", Toast.LENGTH_LONG).show();
                                } else {
                                    Toasty.error(this, "Erreur : " + (task.getException() != null ? task.getException().getMessage() : "Échec"), Toast.LENGTH_LONG).show();
                                }
                            });
                })
                .setNegativeButton("Annuler", null)
                .show();
    }

    /**
     * Affiche le formulaire de réinitialisation du mot de passe.
     */
    private void showResetPasswordFormDialog(String email) {
        android.widget.LinearLayout layout = new android.widget.LinearLayout(this);
        layout.setOrientation(android.widget.LinearLayout.VERTICAL);
        layout.setPadding(32, 16, 32, 16);

        EditText etNewPass = new EditText(this);
        etNewPass.setHint(getString(R.string.login_new_password_hint));
        etNewPass.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);

        EditText etConfirmPass = new EditText(this);
        etConfirmPass.setHint(getString(R.string.hint_confirm_password));
        etConfirmPass.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);

        layout.addView(etNewPass);
        layout.addView(etConfirmPass);

        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.login_reset_password_title))
                .setMessage(getString(R.string.login_account_prefix) + email)
                .setView(layout)
                .setPositiveButton(getString(R.string.login_btn_reset), (dialog, which) -> {
                    String np = etNewPass.getText().toString().trim();
                    String cp = etConfirmPass.getText().toString().trim();

                    if (np.isEmpty() || np.length() < 4) {
                        Toasty.warning(this, getString(R.string.toast_password_too_short), Toasty.LENGTH_SHORT).show();
                        return;
                    }

                    if (!np.equals(cp)) {
                        Toasty.error(this, getString(R.string.toast_passwords_dont_match), Toasty.LENGTH_SHORT).show();
                        return;
                    }

                    User user = userRepository.getUserByEmail(email);
                    if (user != null) {
                        String hashed = PasswordUtils.hashPassword(np);
                        boolean updated = userRepository.updateUserPassword(user.getId(), hashed);
                        if (updated) {
                            Toasty.success(this, getString(R.string.toast_password_reset_success), Toasty.LENGTH_SHORT).show();
                        } else {
                            Toasty.error(this, getString(R.string.toast_password_reset_error), Toasty.LENGTH_SHORT).show();
                        }
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    /**
     * Configure les options et le client de connexion avec Google Sign-In.
     */
    private void setupGoogleSignIn() {
        GoogleSignInOptions.Builder gsoBuilder = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestEmail()
                .requestProfile();

        int webClientIdRes = getResources().getIdentifier("default_web_client_id", "string", getPackageName());
        if (webClientIdRes != 0) {
            gsoBuilder.requestIdToken(getString(webClientIdRes));
        }

        GoogleSignInOptions gso = gsoBuilder.build();
        googleSignInClient = GoogleSignIn.getClient(this, gso);

        btnGoogleLogin.setOnClickListener(v -> {
            if (googleSignInClient != null) {
                googleSignInClient.signOut().addOnCompleteListener(task -> {
                    Intent signInIntent = googleSignInClient.getSignInIntent();
                    googleSignInLauncher.launch(signInIntent);
                });
            }
        });
    }

    /**
     * Traite le résultat de la tentative de connexion Google Sign-In.
     */
    private void handleGoogleSignInResult(Task<GoogleSignInAccount> completedTask) {
        try {
            GoogleSignInAccount account = completedTask.getResult(ApiException.class);
            if (account != null) {
                String email = account.getEmail();
                String firstName = account.getGivenName();
                String lastName = account.getFamilyName();
                String displayName = account.getDisplayName();
                String photoUrl = account.getPhotoUrl() != null ? account.getPhotoUrl().toString() : null;

                if (email != null && !email.isEmpty()) {
                    onGoogleSignInSuccess(email, firstName, lastName, displayName, photoUrl);
                } else {
                    Toasty.warning(this, getString(R.string.toast_google_email_error), Toast.LENGTH_SHORT).show();
                }
            }
        } catch (ApiException e) {
            int statusCode = e.getStatusCode();
            if (statusCode == 12500 || statusCode == 10) {
                Toasty.error(this, getString(R.string.login_google_sha1_error, statusCode), Toasty.LENGTH_LONG).show();
            } else if (statusCode == 12501) {
                Toasty.info(this, getString(R.string.toast_fb_login_cancelled), Toast.LENGTH_SHORT).show();
            } else {
                Toasty.error(this, getString(R.string.login_google_unavailable, statusCode), Toast.LENGTH_SHORT).show();
            }
        }
    }

    /**
     * Gère le succès de la connexion Google et enregistre ou connecte l'utilisateur.
     */
    private void onGoogleSignInSuccess(String email, String firstName, String lastName, String displayName, String photoUrl) {
        String name = displayName != null && !displayName.trim().isEmpty() ? displayName : ((firstName != null ? firstName : "") + " " + (lastName != null ? lastName : "")).trim();
        if (name.isEmpty()) name = getString(R.string.login_google_user_default);

        User user = userRepository.findOrCreateSocialUser(email, name, photoUrl);
        boolean isProfileComplete = user != null &&
                ((user.getDob() != null && !user.getDob().trim().isEmpty()) ||
                        (user.getCountry() != null && !user.getCountry().trim().isEmpty()));

        if (user != null && isProfileComplete) {
            NotificationRepository notificationRepo = new NotificationRepository(this);
            notificationRepo.clearNotificationsForOtherUsers(user.getId());

            sessionManager.createSession(
                    user.getId(),
                    user.getName(),
                    user.getEmail(),
                    user.getProfileImage()
            );
            sessionManager.setProfileCreated(true);

            Toasty.success(this, "Bienvenue " + user.getName(), Toast.LENGTH_SHORT).show();
            startActivity(new Intent(LoginActivity.this, AcceuilActivity.class));
            finish();
        } else {
            Intent intent = new Intent(LoginActivity.this, CreateProfileActivity.class);
            intent.putExtra("email", email);
            intent.putExtra("first_name", firstName != null ? firstName : "");
            intent.putExtra("last_name", lastName != null ? lastName : (displayName != null ? displayName : ""));
            intent.putExtra("photo_url", photoUrl);
            startActivity(intent);
            finish();
        }
    }

    /**
     * Configure le SDK de connexion Facebook pour l'authentification sociale.
     */
    private void setupFacebookLogin() {
        try {
            if (btnFacebookLogin != null) {
                btnFacebookLogin.setVisibility(View.VISIBLE);
            }
            callbackManager = CallbackManager.Factory.create();
            if (btnFacebookLogin == null) return;
            btnFacebookLogin.setPermissions(Arrays.asList("email", "public_profile"));

            btnFacebookLogin.registerCallback(callbackManager, new FacebookCallback<LoginResult>() {
                @Override
                public void onSuccess(LoginResult loginResult) {
                    com.google.firebase.auth.AuthCredential credential = com.google.firebase.auth.FacebookAuthProvider.getCredential(loginResult.getAccessToken().getToken());
                    com.google.firebase.auth.FirebaseAuth.getInstance().signInWithCredential(credential)
                            .addOnCompleteListener(task -> {
                                if (task.isSuccessful()) {
                                    GraphRequest request = GraphRequest.newMeRequest(
                                            loginResult.getAccessToken(),
                                            (object, response) -> {
                                                try {
                                                    String email = null;
                                                    String name = getString(R.string.login_facebook_user_default);
                                                    String photoUrl = null;

                                                    if (object != null) {
                                                        if (object.has("email")) {
                                                            email = object.getString("email");
                                                        }
                                                        if (object.has("name")) {
                                                            name = object.getString("name");
                                                        }
                                                        if (object.has("picture")) {
                                                            JSONObject pictureData = object.getJSONObject("picture").optJSONObject("data");
                                                            if (pictureData != null && pictureData.has("url")) {
                                                                photoUrl = pictureData.getString("url");
                                                            }
                                                        }
                                                    }

                                                    if (email == null || email.isEmpty()) {
                                                        email = "fb_" + loginResult.getAccessToken().getUserId() + "@facebook.com";
                                                    }

                                                    onSocialLoginSuccess(email, name, photoUrl);

                                                } catch (Exception e) {
                                                    Toast.makeText(LoginActivity.this, getString(R.string.login_facebook_profile_error), Toast.LENGTH_SHORT).show();
                                                }
                                            }
                                    );

                                    Bundle parameters = new Bundle();
                                    parameters.putString("fields", "id,name,email,picture.type(large)");
                                    request.setParameters(parameters);
                                    request.executeAsync();
                                } else {
                                    Toasty.error(LoginActivity.this, getString(R.string.login_facebook_auth_error_format, (task.getException() != null ? task.getException().getMessage() : "")), Toasty.LENGTH_SHORT).show();
                                }
                            });
                }

                @Override
                public void onCancel() {
                    Toasty.warning(LoginActivity.this, getString(R.string.toast_fb_login_cancelled), Toasty.LENGTH_SHORT).show();
                }

                @Override
                public void onError(FacebookException error) {
                    Toasty.error(LoginActivity.this, getString(R.string.login_facebook_error_format, error.getMessage()), Toasty.LENGTH_SHORT).show();
                }
            });
        } catch (Exception e) {
            Log.e("LoginActivity", "Facebook SDK setup error: " + e.getMessage());
        }
    }

    private void changeLanguage(String langCode) {
        String current = LocaleHelper.getPersistedLanguage(this, "fr");
        if (!current.equalsIgnoreCase(langCode)) {
            LocaleHelper.setLocale(this, langCode);
            recreate();
        }
    }

    private void highlightLanguageButton(String langCode, TextView btnFr, TextView btnEn, TextView btnAr, TextView btnZh) {
        if (btnFr != null) btnFr.setAlpha("fr".equalsIgnoreCase(langCode) ? 1.0f : 0.4f);
        if (btnEn != null) btnEn.setAlpha("en".equalsIgnoreCase(langCode) ? 1.0f : 0.4f);
        if (btnAr != null) btnAr.setAlpha("ar".equalsIgnoreCase(langCode) ? 1.0f : 0.4f);
        if (btnZh != null) btnZh.setAlpha("zh".equalsIgnoreCase(langCode) ? 1.0f : 0.4f);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        callbackManager.onActivityResult(requestCode, resultCode, data);
        super.onActivityResult(requestCode, resultCode, data);
    }

    /**
     * Gère le succès d'une connexion sociale (Google / Facebook) en créant la session.
     */
    private void onSocialLoginSuccess(String email, String name, String photoUrl) {
        User user = userRepository.findOrCreateSocialUser(email, name, photoUrl);
        if (user != null) {
            NotificationRepository notificationRepo = new NotificationRepository(this);
            notificationRepo.clearNotificationsForOtherUsers(user.getId());

            sessionManager.createSession(
                    user.getId(),
                    user.getName(),
                    user.getEmail(),
                    user.getProfileImage()
            );
            sessionManager.setProfileCreated(true);

            checkSuspiciousLogin();
            checkEmailVerificationOnLogin();

            Toasty.success(this, "Bienvenue " + user.getName(), Toast.LENGTH_SHORT).show();
            startActivity(new Intent(LoginActivity.this, AcceuilActivity.class));
            finish();
        } else {
            Toasty.warning(this, "Erreur lors de la connexion sociale", Toasty.LENGTH_SHORT).show();
        }
    }

    /**
     * Vérifie si la tentative de connexion présente un comportement suspect (ex: IP/appareil inhabituel).
     */
    private void checkSuspiciousLogin() {
        SharedPreferences prefsDevice = getSharedPreferences("SecurityPrefs", MODE_PRIVATE);
        String deviceUuid = prefsDevice.getString("app_device_uuid", "");
        if (deviceUuid.isEmpty()) {
            deviceUuid = java.util.UUID.randomUUID().toString();
            prefsDevice.edit().putString("app_device_uuid", deviceUuid).apply();
        }

        String lastDevice = prefsDevice.getString("last_device_uuid", "");
        if (!lastDevice.isEmpty() && !lastDevice.equals(deviceUuid)) {
            Toasty.error(this, "🚨 Alerte de sécurité : Connexion suspecte depuis un nouvel appareil (" + Build.MODEL + ")", Toast.LENGTH_LONG).show();
            try {
                int uid = sessionManager.getUserId();
                if (uid != -1) {
                    new NotificationRepository(this).addNotification(uid, uid, "SECURITY", 0, "⚠️ Connexion suspecte détectée depuis l'appareil " + Build.MODEL);
                }
            } catch (Exception ignored) {}
        }
        prefsDevice.edit().putString("last_device_uuid", deviceUuid).apply();
    }

    private boolean canEnterApplication() {
        com.google.firebase.auth.FirebaseUser fbUser =
                com.google.firebase.auth.FirebaseAuth
                        .getInstance()
                        .getCurrentUser();
     
        if (fbUser == null) {
            return true;
        }
     
        String email = fbUser.getEmail();
     
        if (email == null) {
            return true;
        }
     
        if (email.startsWith("phone_")
                || email.startsWith("fb_")) {
     
            return true;
        }
     
        return fbUser.isEmailVerified();
    }

    private void showEmailVerificationRequiredDialog() {
        new AlertDialog.Builder(this)
                .setTitle(
                        "Vérification requise"
                )
                .setMessage(
                        "Veuillez vérifier votre adresse email avant de vous connecter."
                )
                .setCancelable(false)
                .setPositiveButton(
                        "Renvoyer l'e-mail",
                        (dialog, which) -> {
                            com.google.firebase.auth.FirebaseUser fbUser =
                                    com.google.firebase.auth.FirebaseAuth
                                            .getInstance()
                                            .getCurrentUser();
     
                            if (fbUser != null) {
                                fbUser.sendEmailVerification();
                                Toasty.info(
                                        this,
                                        getString(
                                                R.string.toast_email_verification_sent
                                        ),
                                        Toast.LENGTH_LONG
                                ).show();
                            }
                        })
                .setNegativeButton(
                        "Fermer",
                        null
                )
                .show();
    }

    /**
     * Vérifie si l'adresse e-mail est vérifiée lors de la connexion et envoie un rappel si besoin.
     */
    private boolean checkEmailVerificationOnLogin() {
        com.google.firebase.auth.FirebaseUser fbUser = com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser();
        if (fbUser != null && !fbUser.isEmailVerified() && fbUser.getEmail() != null && !fbUser.getEmail().startsWith("phone_") && !fbUser.getEmail().startsWith("fb_")) {
            if (canSendVerificationEmail()) {
                fbUser.sendEmailVerification();
            }
            new AlertDialog.Builder(this)
                    .setTitle("Vérification d'e-mail requise")
                    .setMessage("Votre adresse e-mail n'a pas encore été vérifiée. Un e-mail de vérification vous a été envoyé. Veuillez consulter votre boîte de réception pour activer votre compte.")
                    .setPositiveButton("Renvoyer", (d, w) -> {
                        if (canSendVerificationEmail()) {
                            fbUser.sendEmailVerification();
                            Toasty.success(this, "E-mail de vérification renvoyé.", Toast.LENGTH_SHORT).show();
                        } else {
                            Toasty.warning(this, "Veuillez patienter avant de demander un nouvel e-mail de vérification.", Toast.LENGTH_SHORT).show();
                        }
                    })
                    .setNegativeButton("Fermer", null)
                    .show();
            return false;
        }
        return true;
    }

    /**
     * Permet à l'utilisateur de se connecter de manière sécurisée via l'authentification biométrique.
     */
    private void performBiometricLogin() {
        int lastUserId = sessionManager.getUserId();
        User user = null;
        if (lastUserId != -1) {
            user = userRepository.getUserById(lastUserId);
        }
        if (user == null) {
            java.util.List<User> users = userRepository.getAllUsers();
            if (users != null && !users.isEmpty()) {
                user = users.get(0);
            }
        }
        if (user != null) {
            com.google.firebase.auth.FirebaseUser fbUser = com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser();
            String fbUid = fbUser != null ? fbUser.getUid() : user.getFirebaseUid();
            sessionManager.createSession(user.getId(), user.getName(), user.getEmail(), user.getProfileImage(), fbUid);
            checkSuspiciousLogin();
            Toasty.success(this, "Connexion biométrique réussie ! Bienvenue " + user.getName(), Toasty.LENGTH_SHORT).show();
            Intent intent = new Intent(LoginActivity.this, AcceuilActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        } else {
            Toasty.error(this, "Aucun compte enregistré pour la connexion biométrique. Veuillez vous connecter avec votre mot de passe.", Toasty.LENGTH_LONG).show();
        }
    }

    /**
     * Affiche la boîte de dialogue de vérification du numéro de téléphone (WhatsApp ou SMS).
     */
    public static void showPhoneVerificationDialog(Context context, String phone, Runnable onVerified) {
        if (context == null || phone == null) return;

        String formattedPhone = phone.trim();
        if (!formattedPhone.startsWith("+")) {
            formattedPhone = "+" + formattedPhone;
        }

        if (!(context instanceof android.app.Activity)) {
            Toasty.error(context, context.getString(R.string.login_activity_context_required), Toast.LENGTH_SHORT).show();
            return;
        }

        android.app.Activity activity = (android.app.Activity) context;
        String mode = td.teladoum.baobab.utils.VerificationConfigHelper.getVerificationMode(activity);
        final String finalPhone = formattedPhone;

        if ("whatsapp".equals(mode)) {
            executeWhatsAppVerification(activity, finalPhone, onVerified);
        } else if ("sms".equals(mode)) {
            executeSmsVerification(activity, finalPhone, onVerified);
        } else {
            String[] options = {activity.getString(R.string.verify_whatsapp), activity.getString(R.string.verify_sms_otp)};
            new AlertDialog.Builder(activity)
                    .setTitle(activity.getString(R.string.login_verify_phone_title_format, finalPhone))
                    .setItems(options, (dialog, which) -> {
                        if (which == 0) {
                            executeWhatsAppVerification(activity, finalPhone, onVerified);
                        } else {
                            executeSmsVerification(activity, finalPhone, onVerified);
                        }
                    })
                    .setNegativeButton(android.R.string.cancel, null)
                    .show();
        }
    }

    /**
     * Exécute le flux de vérification par WhatsApp.
     */
    private static void executeWhatsAppVerification(android.app.Activity activity, String phone, Runnable onVerified) {
        String generatedCode = String.format(Locale.getDefault(), "%04d", new java.util.Random().nextInt(9000) + 1000);
        try {
            String msg = activity.getString(R.string.login_whatsapp_code_msg_format, generatedCode);
            Intent whatsappIntent = new Intent(Intent.ACTION_VIEW, Uri.parse("https://api.whatsapp.com/send?phone=" + phone.replaceAll("[^0-9]", "") + "&text=" + Uri.encode(msg)));
            activity.startActivity(whatsappIntent);
        } catch (Exception e) {
            Toasty.error(activity, activity.getString(R.string.login_whatsapp_open_error), Toast.LENGTH_SHORT).show();
        }
        showCodeEntryDialog(activity, generatedCode, onVerified);
    }

    /**
     * Exécute le flux de vérification par SMS (OTP).
     */
    private static void executeSmsVerification(android.app.Activity activity, String phone, Runnable onVerified) {
        com.google.firebase.auth.FirebaseAuth mAuth = com.google.firebase.auth.FirebaseAuth.getInstance();
        Toasty.info(activity, activity.getString(R.string.login_sms_sending_format, phone), Toast.LENGTH_LONG).show();

        com.google.firebase.auth.PhoneAuthProvider.OnVerificationStateChangedCallbacks mCallbacks = new com.google.firebase.auth.PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
            @Override
            public void onVerificationCompleted(@NonNull com.google.firebase.auth.PhoneAuthCredential credential) {
                mAuth.signInWithCredential(credential).addOnCompleteListener(activity, task -> {
                    if (task.isSuccessful()) {
                        Toasty.success(activity, activity.getString(R.string.login_sms_verified_success), Toast.LENGTH_SHORT).show();
                        if (onVerified != null) onVerified.run();
                    } else {
                        Toasty.error(activity, activity.getString(R.string.login_auto_verify_failed), Toast.LENGTH_SHORT).show();
                    }
                });
            }

            @Override
            public void onVerificationFailed(@NonNull com.google.firebase.FirebaseException e) {
                Toasty.error(activity, activity.getString(R.string.login_sms_send_error_format, e.getLocalizedMessage()), Toast.LENGTH_LONG).show();
            }

            @Override
            public void onCodeSent(@NonNull String verificationId,
                                   @NonNull com.google.firebase.auth.PhoneAuthProvider.ForceResendingToken token) {
                Toasty.success(activity, activity.getString(R.string.login_sms_sent_success), Toast.LENGTH_SHORT).show();
                showSmsOtpInputPrompt(activity, verificationId, onVerified);
            }
        };

        com.google.firebase.auth.PhoneAuthOptions options =
                com.google.firebase.auth.PhoneAuthOptions.newBuilder(mAuth)
                        .setPhoneNumber(phone)
                        .setTimeout(60L, java.util.concurrent.TimeUnit.SECONDS)
                        .setActivity(activity)
                        .setCallbacks(mCallbacks)
                        .build();
        com.google.firebase.auth.PhoneAuthProvider.verifyPhoneNumber(options);
    }

    /**
     * Affiche la boîte de dialogue pour la saisie du code de vérification WhatsApp.
     */
    private static void showCodeEntryDialog(android.app.Activity activity, String expectedCode, Runnable onVerified) {
        final EditText etCode = new EditText(activity);
        etCode.setHint(activity.getString(R.string.login_enter_4_digit_code));
        etCode.setInputType(InputType.TYPE_CLASS_NUMBER);

        new AlertDialog.Builder(activity)
                .setTitle(activity.getString(R.string.login_enter_whatsapp_code_title))
                .setMessage(activity.getString(R.string.login_enter_whatsapp_code_msg))
                .setView(etCode)
                .setPositiveButton(activity.getString(R.string.validate_code), (dialog, which) -> {
                    String inputCode = etCode.getText().toString().trim();
                    if (inputCode.equals(expectedCode)) {
                        Toasty.success(activity, activity.getString(R.string.login_phone_verified_whatsapp_success), Toast.LENGTH_SHORT).show();
                        if (onVerified != null) onVerified.run();
                    } else {
                        Toasty.error(activity, activity.getString(R.string.login_code_incorrect), Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    /**
     * Affiche l'invite de saisie du code OTP SMS.
     */
    private static void showSmsOtpInputPrompt(android.app.Activity activity, String verificationId, Runnable onVerified) {
        final EditText etOtp = new EditText(activity);
        etOtp.setHint(activity.getString(R.string.login_enter_6_digit_code));
        etOtp.setInputType(InputType.TYPE_CLASS_NUMBER);

        new AlertDialog.Builder(activity)
                .setTitle(activity.getString(R.string.login_sms_otp_verification_title))
                .setMessage(activity.getString(R.string.login_sms_otp_verification_msg))
                .setView(etOtp)
                .setPositiveButton(activity.getString(R.string.validate_code), (dialog, which) -> {
                    String code = etOtp.getText().toString().trim();
                    if (code.length() < 4) {
                        Toasty.error(activity, activity.getString(R.string.login_code_invalid), Toast.LENGTH_SHORT).show();
                        return;
                    }

                    com.google.firebase.auth.PhoneAuthCredential credential =
                            com.google.firebase.auth.PhoneAuthProvider.getCredential(verificationId, code);

                    com.google.firebase.auth.FirebaseAuth.getInstance().signInWithCredential(credential)
                            .addOnCompleteListener(activity, task -> {
                                if (task.isSuccessful()) {
                                    Toasty.success(activity, activity.getString(R.string.login_phone_verified_auth_success), Toast.LENGTH_SHORT).show();
                                    if (onVerified != null) onVerified.run();
                                } else {
                                    Toasty.error(activity, activity.getString(R.string.login_code_incorrect_or_expired), Toast.LENGTH_LONG).show();
                                }
                            });
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    /**
     * Définit la visibilité des vues auxiliaires de connexion.
     */
    private void setAuxiliaryViewsVisibility(int visibility) {
        if (btnLogin != null) btnLogin.setVisibility(visibility);
        if (btnGoogleLogin != null) btnGoogleLogin.setVisibility(visibility);
        if (btnFacebookLogin != null) btnFacebookLogin.setVisibility(visibility);
        int btnBioId = getResources().getIdentifier("btnBiometricLogin", "id", getPackageName());
        View btnBiometricLogin = btnBioId != 0 ? findViewById(btnBioId) : null;
        if (btnBiometricLogin != null) btnBiometricLogin.setVisibility(visibility);
        if (tvRegister != null) tvRegister.setVisibility(visibility);
        if (tvForgotPassword != null) tvForgotPassword.setVisibility(visibility);
        if (phoneLayout != null) phoneLayout.setVisibility(visibility);
        View layoutLanguageSelector = findViewById(R.id.layoutLanguageSelector);
        if (layoutLanguageSelector != null) layoutLanguageSelector.setVisibility(visibility);
        View layoutOrDivider = findViewById(R.id.layoutOrDivider);
        if (layoutOrDivider != null) layoutOrDivider.setVisibility(visibility);
    }


    private void checkAccountDeletionAndProceed(User user, Runnable onProceed) {
        if (user != null && user.isScheduledForDeletion()) {
            if (System.currentTimeMillis() > user.getDeletionScheduledAt()) {
                userRepository.deleteUser(user.getId());
                Toasty.error(this, getString(R.string.account_permanently_deleted), Toast.LENGTH_LONG).show();
                sessionManager.logout();
            } else {
                new AlertDialog.Builder(this)
                        .setTitle(getString(R.string.reactivate_account_title))
                        .setMessage(getString(R.string.reactivate_account_message))
                        .setPositiveButton(getString(R.string.reactivate_account_btn), (dialog, which) -> {
                            userRepository.cancelAccountDeletion(user.getId());
                            Toasty.success(this, getString(R.string.reactivate_account_success), Toast.LENGTH_SHORT).show();
                            onProceed.run();
                        })
                        .setNegativeButton(getString(R.string.param_cancel), (dialog, which) -> {
                            sessionManager.logout();
                        })
                        .setCancelable(false)
                        .show();
            }
        } else {
            onProceed.run();
        }
    }

    /**
     * Active ou désactive l'interactivité des champs du formulaire de connexion.
     */
    private void setFieldsInteractable(boolean interactable) {
        if (etLoginEmail != null) {
            etLoginEmail.setFocusable(interactable);
            etLoginEmail.setFocusableInTouchMode(interactable);
            etLoginEmail.setClickable(interactable);
        }
        if (etPassword != null) {
            etPassword.setFocusable(interactable);
            etPassword.setFocusableInTouchMode(interactable);
            etPassword.setClickable(interactable);
        }
    }
}

