package td.teladoum.baobab.activities;

import android.content.Intent;
import android.text.Editable;
import android.text.TextWatcher;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.canhub.cropper.CropImageContract;
import com.canhub.cropper.CropImageContractOptions;
import com.canhub.cropper.CropImageOptions;
import com.canhub.cropper.CropImageView;

import java.util.Calendar;

import es.dmoral.toasty.Toasty;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import td.teladoum.baobab.R;
import td.teladoum.baobab.firebase.FirebaseHelper;
import td.teladoum.baobab.models.User;
import td.teladoum.baobab.repositories.UserRepository;
import td.teladoum.baobab.utils.ImageUtils;
import td.teladoum.baobab.utils.SessionManager;

/**
 * Activité de mise à jour des informations de profil utilisateur (Mise_a_jour_Activity).
 * Permet d'éditer le nom, prénom, photo de profil avec téléversement Firebase Storage, date de naissance, profession,
 * situation amoureuse, téléphone, genre, quartier, ville et pays.
 */
public class Mise_a_jour_Activity extends AppCompatActivity {

    private ImageView imgUpdateProfileAvatar;
    private EditText etUpdateLastName, etUpdateFirstName, etUpdateNeighborhood, etUpdateCity, etUpdateCountry, etUpdateProfession, etUpdateBio, etUpdateRelationshipStatus, etUpdateTelephone;
    private TextView etUpdateDob, tvUpdateEmail;
    private Spinner spinnerGender;
    private Button btnSaveProfileUpdate;
    private android.widget.ProgressBar progressBarMiseAJour;

    private UserRepository userRepository;
    private SessionManager sessionManager;

    private Uri selectedImageUri;
    private int currentUserId;
    private User currentUser;
    private boolean userEditedForm = false;
    private boolean applyingProfile = false;
    private boolean saving = false;

    private final ActivityResultLauncher<CropImageContractOptions> imagePickerLauncher =
            registerForActivityResult(new CropImageContract(), (CropImageView.CropResult result) -> {
                if (result.isSuccessful()) {
                    Uri uri = result.getUriContent();
                    if (uri != null) {
                        selectedImageUri = uri;
                        userEditedForm = true;
                        if (imgUpdateProfileAvatar != null) imgUpdateProfileAvatar.setImageURI(uri);
                    }
                } else if (result.getError() != null) {
                    Toasty.error(this, getString(R.string.toast_crop_error), Toast.LENGTH_SHORT).show();
                }
            });

    // cette ligne de code permet de ronger l'image dans galerie photo
    private final ActivityResultLauncher<Intent> directGalleryLauncher =
            registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    Uri uri = result.getData().getData();
                    if (uri != null) {
                        CropImageOptions options = ImageUtils.getDefaultCropImageOptions();
                        options.activityTitle = getString(R.string.crop_activity_title);
                        options.aspectRatioX = 1;
                        options.aspectRatioY = 1;
                        options.fixAspectRatio = true;
                        imagePickerLauncher.launch(new CropImageContractOptions(uri, options));
                    }
                }
            });

    /**
     * Point d'entrée de l'activité de mise à jour du profil : initialisation des vues
     * et chargement des données actuelles de l'utilisateur.
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        //   androidx.activity.EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_mise_a_jour);

        td.teladoum.baobab.utils.WindowUtils.setupEdgeToEdge(this);

        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (controller != null) {
            controller.setAppearanceLightStatusBars(true);
            controller.setAppearanceLightNavigationBars(true);
        }



        Toolbar toolbar = findViewById(R.id.toolbarProfileUpdate);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        userRepository = new UserRepository(this);
        sessionManager = new SessionManager(this);
        currentUserId = sessionManager.getUserId();
        currentUser = findCurrentUser();
        if (currentUser != null) currentUserId = currentUser.getId();

        imgUpdateProfileAvatar = findViewById(R.id.mAj_img_Profile);
        etUpdateLastName = findViewById(R.id.etUpdateLastName);
        etUpdateFirstName = findViewById(R.id.etUpdateFirstName);
        etUpdateDob = findViewById(R.id.etUpdateDob);
        etUpdateProfession = findViewById(R.id.mAj_profession);
        etUpdateBio = findViewById(R.id.mAj_bio);
        etUpdateRelationshipStatus = findViewById(R.id.mAj_matrimonial_Et);
        etUpdateTelephone = findViewById(R.id.update_telephone);
        tvUpdateEmail = findViewById(R.id.update_email_btn);
        etUpdateNeighborhood = findViewById(R.id.etUpdateNeighborhood);
        etUpdateCity = findViewById(R.id.etUpdateCity);
        etUpdateCountry = findViewById(R.id.etUpdateCountry);
        spinnerGender = findViewById(R.id.spinner);
        btnSaveProfileUpdate = findViewById(R.id.btnSaveProfileUpdate);
        progressBarMiseAJour = findViewById(R.id.progressBarMiseAJour);

        ArrayAdapter<CharSequence> adapter = ArrayAdapter.createFromResource(
                this,
                R.array.gender_array,
                android.R.layout.simple_spinner_item
        );
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerGender.setAdapter(adapter);

        populateUserData(true);

        userRepository.syncAllUsersFromCloud(() -> {
            if (isFinishing() || isDestroyed()) return;
            currentUser = userRepository.getUserById(currentUserId);
            if (currentUser == null && sessionManager.getEmail() != null && !sessionManager.getEmail().isEmpty()) {
                currentUser = userRepository.getUserByEmail(sessionManager.getEmail());
            }
            populateUserData(false);
        });

        imgUpdateProfileAvatar.setOnClickListener(v -> launchImageCropper());
        etUpdateDob.setOnClickListener(v -> showDatePicker());
        btnSaveProfileUpdate.setOnClickListener(v -> saveProfileChanges());
    }

    private User findCurrentUser() {
        if (userRepository == null || sessionManager == null) return null;
        User user = currentUserId > 0 ? userRepository.getUserById(currentUserId) : null;
        String email = sessionManager.getEmail();
        if (user == null && email != null && !email.trim().isEmpty()) {
            user = userRepository.getUserByEmail(email);
            if (user == null) user = userRepository.getUserByIdentifier(email);
        }
        return user != null && user.getId() > 0 ? user : null;
    }

    private void installDirtyListeners() {
        TextWatcher watcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (!applyingProfile) userEditedForm = true;
            }
            @Override public void afterTextChanged(Editable s) {}
        };
        for (EditText field : new EditText[]{etUpdateLastName, etUpdateFirstName,
                etUpdateNeighborhood, etUpdateCity, etUpdateCountry, etUpdateProfession,
                etUpdateBio, etUpdateRelationshipStatus, etUpdateTelephone}) {
            if (field != null) field.addTextChangedListener(watcher);
        }
        etUpdateDob.addTextChangedListener(watcher);
        spinnerGender.setOnTouchListener((v, event) -> {
            if (event.getAction() == android.view.MotionEvent.ACTION_DOWN && !applyingProfile) {
                userEditedForm = true;
            }
            return false;
        });
    }

    private void showSaving(boolean busy) {
        saving = busy;
        if (btnSaveProfileUpdate != null) btnSaveProfileUpdate.setEnabled(!busy);
        if (btnSaveProfileUpdate != null) btnSaveProfileUpdate.setVisibility(busy ? View.GONE : View.VISIBLE);
        if (progressBarMiseAJour != null) progressBarMiseAJour.setVisibility(busy ? View.VISIBLE : View.GONE);
        setFieldsInteractable(!busy);
    }

    /**
     * Remplit les champs de l'interface avec les informations existantes de l'utilisateur.
     */
    private void populateUserData() {
        populateUserData(false);
    }

    private void populateUserData(boolean force) {
        if (!force && (userEditedForm || saving)) return;
        applyingProfile = true;
        try {
            if (currentUser == null) {
                // Fallback si currentUser est toujours null, on essaie de pré-remplir avec la session
                if (sessionManager != null) {
                    if (sessionManager.getEmail() != null && tvUpdateEmail != null) tvUpdateEmail.setText(sessionManager.getEmail());
                    if (sessionManager.getName() != null && etUpdateFirstName != null) {
                        String[] parts = sessionManager.getName().split(" ", 2);
                        if (parts.length > 0) etUpdateFirstName.setText(parts[0]);
                        if (parts.length > 1) etUpdateLastName.setText(parts[1]);
                    }
                }
                return;
            }

            if (etUpdateLastName != null) {
                etUpdateLastName.setText(currentUser.getLastName() != null ? currentUser.getLastName() : "");
            }
            if (etUpdateFirstName != null) {
                etUpdateFirstName.setText(currentUser.getFirstName() != null ? currentUser.getFirstName() : "");
            }
            if ((currentUser.getLastName() == null || currentUser.getLastName().isEmpty()) &&
                    (currentUser.getFirstName() == null || currentUser.getFirstName().isEmpty()) &&
                    currentUser.getName() != null) {
                String[] parts = currentUser.getName().split(" ", 2);
                if (parts.length > 0 && etUpdateFirstName != null) etUpdateFirstName.setText(parts[0]);
                if (parts.length > 1 && etUpdateLastName != null) etUpdateLastName.setText(parts[1]);
            }

            if (etUpdateDob != null) etUpdateDob.setText(currentUser.getDob() != null ? currentUser.getDob() : "");
            if (etUpdateProfession != null) etUpdateProfession.setText(currentUser.getProfession() != null ? currentUser.getProfession() : "");
            if (etUpdateBio != null) etUpdateBio.setText(currentUser.getBio() != null ? currentUser.getBio() : "");
            if (etUpdateRelationshipStatus != null) etUpdateRelationshipStatus.setText(currentUser.getRelationshipStatus() != null ? currentUser.getRelationshipStatus() : "");
            if (etUpdateTelephone != null) etUpdateTelephone.setText(currentUser.getPhone() != null ? currentUser.getPhone() : "");

            String emailToDisplay = currentUser.getEmail() != null ? currentUser.getEmail() : sessionManager.getEmail();
            if (emailToDisplay != null && tvUpdateEmail != null) tvUpdateEmail.setText(emailToDisplay);

            if (etUpdateNeighborhood != null) etUpdateNeighborhood.setText(currentUser.getNeighborhood() != null ? currentUser.getNeighborhood() : "");
            if (etUpdateCity != null) etUpdateCity.setText(currentUser.getCity() != null ? currentUser.getCity() : "");
            if (etUpdateCountry != null) etUpdateCountry.setText(currentUser.getCountry() != null ? currentUser.getCountry() : "");
            if (currentUser.getProfileImage() != null && !currentUser.getProfileImage().isEmpty() && imgUpdateProfileAvatar != null) {
                ImageUtils.loadProfileImage(this, currentUser.getProfileImage(), imgUpdateProfileAvatar);
            }

            String gender = currentUser.getGender();
            if (gender != null && !gender.isEmpty() && spinnerGender != null) {
                ArrayAdapter adapter = (ArrayAdapter) spinnerGender.getAdapter();
                if (adapter != null) {
                    int position = adapter.getPosition(gender);
                    if (position >= 0) spinnerGender.setSelection(position);
                }
            }
        } finally {
            applyingProfile = false;
        }
    }

    /**
     * Lance la sélection et le rognage de la nouvelle photo de profil.
     */
    private void launchImageCropper() {
        Intent intent = new Intent(Intent.ACTION_PICK);
        intent.setDataAndType(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/*");
        directGalleryLauncher.launch(intent);
    }

    /**
     * Affiche un sélecteur de date matériel (MaterialDatePicker) pour choisir la date de naissance.
     */
    private void showDatePicker() {
        long initialSelection = com.google.android.material.datepicker.MaterialDatePicker.todayInUtcMilliseconds();
        String currentText = etUpdateDob.getText().toString().trim();
        if (!currentText.isEmpty()) {
            try {
                java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.getDefault());
                sdf.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
                java.util.Date date = sdf.parse(currentText);
                if (date != null) {
                    initialSelection = date.getTime();
                }
            } catch (Exception e) {
                android.util.Log.e("Mise_a_jour_Activity", "Error parsing date", e);
            }
        }

        com.google.android.material.datepicker.MaterialDatePicker<Long> materialDatePicker = com.google.android.material.datepicker.MaterialDatePicker.Builder.datePicker()
                .setTitleText(getString(R.string.label_birth_date))
                .setSelection(initialSelection)
                .build();

        materialDatePicker.addOnPositiveButtonClickListener(selection -> {
            Calendar calendar = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"));
            calendar.setTimeInMillis(selection);
            int day = calendar.get(Calendar.DAY_OF_MONTH);
            int month = calendar.get(Calendar.MONTH);
            int year = calendar.get(Calendar.YEAR);
            String selectedDate = String.format(java.util.Locale.getDefault(), "%02d/%02d/%04d", day, month + 1, year);
            etUpdateDob.setText(selectedDate);
        });

        materialDatePicker.show(getSupportFragmentManager(), "MATERIAL_DATE_PICKER");
    }

    /**
     * Active ou désactive l'interactivité des champs du formulaire de mise à jour.
     */
    private void setFieldsInteractable(boolean interactable) {
        if (etUpdateLastName != null) {
            etUpdateLastName.setFocusable(interactable);
            etUpdateLastName.setFocusableInTouchMode(interactable);
            etUpdateLastName.setClickable(interactable);
        }
        if (etUpdateFirstName != null) {
            etUpdateFirstName.setFocusable(interactable);
            etUpdateFirstName.setFocusableInTouchMode(interactable);
            etUpdateFirstName.setClickable(interactable);
        }
        if (etUpdateDob != null) etUpdateDob.setEnabled(interactable);
        if (etUpdateProfession != null) {
            etUpdateProfession.setFocusable(interactable);
            etUpdateProfession.setFocusableInTouchMode(interactable);
            etUpdateProfession.setClickable(interactable);
        }
        if (etUpdateBio != null) {
            etUpdateBio.setFocusable(interactable);
            etUpdateBio.setFocusableInTouchMode(interactable);
            etUpdateBio.setClickable(interactable);
        }
        if (etUpdateRelationshipStatus != null) {
            etUpdateRelationshipStatus.setFocusable(interactable);
            etUpdateRelationshipStatus.setFocusableInTouchMode(interactable);
            etUpdateRelationshipStatus.setClickable(interactable);
        }
        if (etUpdateTelephone != null) {
            etUpdateTelephone.setFocusable(interactable);
            etUpdateTelephone.setFocusableInTouchMode(interactable);
            etUpdateTelephone.setClickable(interactable);
        }
        if (etUpdateNeighborhood != null) {
            etUpdateNeighborhood.setFocusable(interactable);
            etUpdateNeighborhood.setFocusableInTouchMode(interactable);
            etUpdateNeighborhood.setClickable(interactable);
        }
        if (etUpdateCity != null) {
            etUpdateCity.setFocusable(interactable);
            etUpdateCity.setFocusableInTouchMode(interactable);
            etUpdateCity.setClickable(interactable);
        }
        if (etUpdateCountry != null) {
            etUpdateCountry.setFocusable(interactable);
            etUpdateCountry.setFocusableInTouchMode(interactable);
            etUpdateCountry.setClickable(interactable);
        }
        if (spinnerGender != null) spinnerGender.setEnabled(interactable);
        if (imgUpdateProfileAvatar != null) imgUpdateProfileAvatar.setEnabled(interactable);
    }

    /**
     * Valide les modifications du profil et prépare l'enregistrement.
     */
    private void saveProfileChanges() {
        if (saving) return;
        User resolved = findCurrentUser();
        if (resolved == null || resolved.getId() <= 0 || !sessionManager.isLoggedIn()) {
            Toasty.error(this, getString(R.string.toast_profile_update_error), Toast.LENGTH_SHORT).show();
            return;
        }
        currentUser = resolved;
        currentUserId = resolved.getId();
        String lastName = etUpdateLastName.getText().toString().trim();
        String firstName = etUpdateFirstName.getText().toString().trim();
        String dob = etUpdateDob.getText().toString().trim();
        String profession = etUpdateProfession.getText().toString().trim();
        String bio = etUpdateBio.getText().toString().trim();
        String relationshipStatus = etUpdateRelationshipStatus.getText().toString().trim();
        String telephone = etUpdateTelephone.getText().toString().trim();
        String gender = spinnerGender.getSelectedItem() != null ? spinnerGender.getSelectedItem().toString() : getString(R.string.gender_male);
        String neighborhood = etUpdateNeighborhood.getText().toString().trim();
        String city = etUpdateCity.getText().toString().trim();
        String country = etUpdateCountry.getText().toString().trim();

        if (spinnerGender.getSelectedItemPosition() == 0 || gender.isEmpty()) {
            Toasty.warning(this, getString(R.string.toast_select_gender), Toasty.LENGTH_SHORT).show();
            return;
        }

        if (lastName.isEmpty()) {
            etUpdateLastName.setError(getString(R.string.error_name_required));
            return;
        }

        if (firstName.isEmpty()) {
            etUpdateFirstName.setError(getString(R.string.error_firstname_required));
            return;
        }

        View view = getCurrentFocus();
        if (view != null) {
            android.view.inputmethod.InputMethodManager imm = (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(view.getWindowToken(), 0);
        }

        showSaving(true);

        String savedImagePath = currentUser != null ? currentUser.getProfileImage() : null;

        if (selectedImageUri != null) {
            try {
                String base64Image = ImageUtils.uriToBase64(this, selectedImageUri);
                savedImagePath = base64Image != null && !base64Image.trim().isEmpty()
                        ? base64Image : ImageUtils.saveImageToInternalStorage(this, selectedImageUri);
                if (savedImagePath == null || savedImagePath.trim().isEmpty()) {
                    showSaving(false);
                    Toasty.error(this, getString(R.string.toast_profile_update_error), Toast.LENGTH_SHORT).show();
                    return;
                }
            } catch (Exception e) {
                showSaving(false);
                Toasty.error(this, getString(R.string.toast_profile_update_error), Toast.LENGTH_SHORT).show();
                return;
            }
        }

        finalizeProfileUpdate(currentUserId, firstName, lastName, dob, neighborhood, city, country, savedImagePath, profession, relationshipStatus, gender, telephone, bio);
    }

    /**
     * Enregistre les modifications du profil dans le cache et declenche Firebase.
     * Le callback ci-dessous confirme Realtime Database, pas Firestore.
     */
    private void finalizeProfileUpdate(int currentUserId, String firstName, String lastName, String dob,
                                       String neighborhood, String city, String country, String imagePath,
                                       String profession, String relationshipStatus, String gender,
                                       String telephone, String bio) {
        FirebaseUser fbUser = FirebaseAuth.getInstance().getCurrentUser();
        if (fbUser == null) {
            android.util.Log.e("Mise_a_jour_Activity", getString(R.string.unauthenticated_user));
            showSaving(false);
            Toasty.error(this, getString(R.string.unauthenticated_user), Toast.LENGTH_SHORT).show();
            return;
        }
        String uid = fbUser.getUid();

        User u = userRepository.getUserById(currentUserId);
        if (u != null) {
            u.setFirebaseUid(uid);
        }

        boolean updated = userRepository.updateUserProfile(
                currentUserId, firstName, lastName, dob, neighborhood, city, country,
                imagePath, profession, relationshipStatus, gender, telephone, bio
        );

        if (updated) {
            currentUser = userRepository.getUserById(currentUserId);
            String combinedName = ((lastName != null ? lastName : "") + " " + (firstName != null ? firstName : "")).trim();
            User updatedUser = currentUser != null ? currentUser : userRepository.getUserById(currentUserId);
            if (updatedUser != null) {
                updatedUser.setFirebaseUid(uid);
                FirebaseHelper.getInstance().syncUserToRealtimeDbWithListener(
                        updatedUser,
                        aVoid -> {
                            if (isFinishing() || isDestroyed()) return;
                            sessionManager.createSession(currentUserId, combinedName, sessionManager.getEmail(), imagePath, uid);
                            setResult(RESULT_OK);
                            Toasty.success(this, getString(R.string.toast_profile_updated), Toast.LENGTH_SHORT).show();
                            finish();
                        },
                        e -> {
                            if (isFinishing() || isDestroyed()) return;

                            showSaving(false);
                            Toasty.error(this, getString(R.string.toast_cloud_save_error, e.getMessage() != null ? e.getMessage() : getString(R.string.error_generic)), Toast.LENGTH_SHORT).show();
                        }
                );
            } else {

                showSaving(false);
                Toasty.error(this, getString(R.string.toast_profile_update_error), Toast.LENGTH_SHORT).show();
            }
        } else {

            showSaving(false);
            Toasty.error(this, getString(R.string.toast_profile_update_error), Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public boolean onSupportNavigateUp() {
        if (saving) return true;
        finish();
        return true;
    }
}
