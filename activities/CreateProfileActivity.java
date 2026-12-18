package td.teladoum.baobab.activities;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.canhub.cropper.CropImageContract;
import com.canhub.cropper.CropImageContractOptions;
import com.canhub.cropper.CropImageOptions;
import com.canhub.cropper.CropImageView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.util.Calendar;

import es.dmoral.toasty.Toasty;
import td.teladoum.baobab.R;
import td.teladoum.baobab.models.User;
import td.teladoum.baobab.repositories.UserRepository;
import td.teladoum.baobab.utils.ImageUtils;
import td.teladoum.baobab.utils.SessionManager;

/**
 * Activité de création de profil utilisateur après la première inscription.
 * Permet de définir le nom, prénom, photo de profil (recadrage) avec téléversement Firebase Storage,
 * date de naissance, profession, situation amoureuse, téléphone, genre et localisation.
 * Conforme aux politiques de confidentialité et de protection des données (Google Play Store).
 */
public class CreateProfileActivity extends AppCompatActivity {

    private ImageView imgCreateProfileAvatar;
    private EditText etLastName, etFirstName, etNeighborhood, etCity, etCountry,
            etProfession, etBio, etRelationshipStatus, etTelephone;
    private TextView tvEmailDisplay, etDob;
    private Spinner spinnerGender;
    private Button btnSubmitProfile;
    private ProgressBar progressBarCreateProfile;

    private UserRepository userRepository;
    private SessionManager sessionManager;

    private Uri selectedImageUri;
    private String userEmail;
    private String userPassword;

    private final ActivityResultLauncher<CropImageContractOptions> imagePickerLauncher =
            registerForActivityResult(new CropImageContract(), (CropImageView.CropResult result) -> {
                if (result.isSuccessful()) {
                    Uri uri = result.getUriContent();
                    if (uri != null) {
                        selectedImageUri = uri;
                        imgCreateProfileAvatar.setImageURI(uri);
                    }
                } else if (result.getError() != null) {
                    Toasty.error(this, getString(R.string.toast_crop_error), Toasty.LENGTH_SHORT).show();
                }
            });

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
     * Point d'entrée de l'activité de création de profil : récupération des données
     * de l'intent et initialisation des vues.
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        //   androidx.activity.EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_create_profile);

        // 2. Ajuster les paddings pour ne pas recouvrir le contenu sous les barres système
        td.teladoum.baobab.utils.WindowUtils.setupEdgeToEdge(this);

        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (controller != null) {
            // true = icônes sombres (pour fond clair), false = icônes blanches (pour fond sombre)
            controller.setAppearanceLightStatusBars(true);
            controller.setAppearanceLightNavigationBars(true);
        }



        Toolbar toolbar = findViewById(R.id.toolbarCreateProfile);
        setSupportActionBar(toolbar);

        userRepository = new UserRepository(this);
        sessionManager = new SessionManager(this);

        imgCreateProfileAvatar = findViewById(R.id.imgCreateProfileAvatar);
        etLastName = findViewById(R.id.etLastName);
        etFirstName = findViewById(R.id.etFirstName);
        etDob = findViewById(R.id.etDob);
        etProfession = findViewById(R.id.profession);
        etBio = findViewById(R.id.biographie);
        etRelationshipStatus = findViewById(R.id.cp_matrimonial);
        etTelephone = findViewById(R.id.setup_telephone);
        tvEmailDisplay = findViewById(R.id.tvEmailDisplay);
        etNeighborhood = findViewById(R.id.etNeighborhood);
        etCity = findViewById(R.id.etCity);
        etCountry = findViewById(R.id.etCountry);
        spinnerGender = findViewById(R.id.spinner);
        btnSubmitProfile = findViewById(R.id.btnSubmitProfile);
        progressBarCreateProfile = findViewById(R.id.progressBarCreateProfile);

        ArrayAdapter<CharSequence> adapter = ArrayAdapter.createFromResource(
                this,
                R.array.gender_array,
                android.R.layout.simple_spinner_item
        );
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerGender.setAdapter(adapter);

        userEmail = getIntent().getStringExtra("email");
        userPassword = getIntent().getStringExtra("password");
        String extraFirstName = getIntent().getStringExtra("first_name");
        String extraLastName = getIntent().getStringExtra("last_name");
        String extraPhotoUrl = getIntent().getStringExtra("photo_url");

        if (userEmail != null && tvEmailDisplay != null) {
            tvEmailDisplay.setText(userEmail);
        }
        if (extraFirstName != null && !extraFirstName.trim().isEmpty() && etFirstName != null) {
            etFirstName.setText(extraFirstName);
        }
        if (extraLastName != null && !extraLastName.trim().isEmpty() && etLastName != null) {
            etLastName.setText(extraLastName);
        }
        if (extraPhotoUrl != null && !extraPhotoUrl.trim().isEmpty() && imgCreateProfileAvatar != null) {
            ImageUtils.loadProfileImage(this, extraPhotoUrl, imgCreateProfileAvatar);
        }

        imgCreateProfileAvatar.setOnClickListener(v -> launchImageCropper());
        etDob.setOnClickListener(v -> showDatePicker());
        btnSubmitProfile.setOnClickListener(v -> submitProfile());

        checkExistingProfileOnFirebase();
    }

    /**
     * Lance la sélection et le rognage de la photo de profil initiale.
     */
    private void launchImageCropper() {
        Intent intent = new Intent(Intent.ACTION_PICK);
        intent.setDataAndType(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/*");
        directGalleryLauncher.launch(intent);
    }

    /**
     * Affiche un sélecteur de date (MaterialDatePicker) pour la date de naissance.
     */
    private void showDatePicker() {
        long initialSelection = com.google.android.material.datepicker.MaterialDatePicker.todayInUtcMilliseconds();
        String currentText = etDob.getText().toString().trim();
        if (!currentText.isEmpty()) {
            try {
                java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.getDefault());
                sdf.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
                java.util.Date date = sdf.parse(currentText);
                if (date != null) {
                    initialSelection = date.getTime();
                }
            } catch (Exception e) {
                android.util.Log.e("CreateProfileActivity", "Error parsing date", e);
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
            etDob.setText(selectedDate);
        });

        materialDatePicker.show(getSupportFragmentManager(), "MATERIAL_DATE_PICKER");
    }

    /**
     * Valide les informations saisies par l'utilisateur (nom, prénom, etc.) et initie la création du profil.
     */
    private void submitProfile() {
        String lastName = etLastName.getText().toString().trim();
        String firstName = etFirstName.getText().toString().trim();
        String dob = etDob.getText().toString().trim();
        String profession = etProfession.getText().toString().trim();
        String bio = etBio.getText().toString().trim();
        String relationshipStatus = etRelationshipStatus.getText().toString().trim();
        String telephone = etTelephone.getText().toString().trim();
        String gender = spinnerGender.getSelectedItem() != null ? spinnerGender.getSelectedItem().toString() : "";
        String neighborhood = etNeighborhood.getText().toString().trim();
        String city = etCity.getText().toString().trim();
        String country = etCountry.getText().toString().trim();

        if (spinnerGender.getSelectedItemPosition() == 0 || gender.isEmpty() || gender.contains("Choisir") || gender.contains("Select") || gender.contains("اختر") || gender.contains("选择")) {
            Toasty.warning(this, getString(R.string.toast_select_gender), Toasty.LENGTH_SHORT).show();
            return;
        }

        if (lastName.isEmpty()) {
            etLastName.setError(getString(R.string.error_name_required));
            return;
        }

        if (firstName.isEmpty()) {
            etFirstName.setError(getString(R.string.error_firstname_required));
            return;
        }

        if (dob.isEmpty()) {
            Toasty.warning(
                    this,
                    getString(R.string.label_birth_date) + " obligatoire",
                    Toasty.LENGTH_SHORT
            ).show();
            return;
        }

        if (!telephone.isEmpty() && telephone.length() < 8) {
            etTelephone.setError(getString(R.string.invalid_phone));
            return;
        }

        View view = getCurrentFocus();
        if (view != null) {
            android.view.inputmethod.InputMethodManager imm = (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(view.getWindowToken(), 0);
        }

        if (btnSubmitProfile != null) btnSubmitProfile.setVisibility(View.GONE);
        if (progressBarCreateProfile != null) progressBarCreateProfile.setVisibility(View.VISIBLE);
        setFieldsInteractable(false);

        String savedImagePath = null;

        if (selectedImageUri != null) {
            String base64Image = ImageUtils.uriToBase64(this, selectedImageUri);
            if (base64Image != null && !base64Image.trim().isEmpty()) {
                savedImagePath = base64Image;
            } else {
                savedImagePath = ImageUtils.saveImageToInternalStorage(this, selectedImageUri);
            }
        }

        finalizeProfileCreation(firstName, lastName, userEmail, dob, neighborhood, city, country, savedImagePath, profession, relationshipStatus, gender, telephone, bio);
    }

    /**
     * Enregistre le nouveau profil dans Firebase Auth, Firestore et la base de données locale.
     */
    private void finalizeProfileCreation(String firstName, String lastName, String userEmail,
                                       String dob, String neighborhood, String city, String country,
                                       String imagePath, String profession, String relationshipStatus,
                                       String gender, String telephone, String bio) {
        FirebaseUser firebaseUser = FirebaseAuth.getInstance().getCurrentUser();
        String firebaseUid = "";
        if (firebaseUser != null) {
            firebaseUid = firebaseUser.getUid();
        }
        final String finalFirebaseUid = firebaseUid;

        User user = new User();
        int generatedId;
        if (finalFirebaseUid != null && !finalFirebaseUid.isEmpty()) {
            generatedId = Math.abs(finalFirebaseUid.hashCode());
        } else {
            generatedId = Math.abs(String.valueOf(System.currentTimeMillis()).hashCode());
        }
        user.setId(generatedId);
        String fullName = ((lastName != null ? lastName : "") + " " + (firstName != null ? firstName : "")).trim();
        user.setName(fullName.isEmpty() ? getString(R.string.default_user_name) : fullName);
        user.setFirstName(firstName);
        user.setLastName(lastName);
        user.setEmail(userEmail);
        user.setFirebaseUid(finalFirebaseUid);
        user.setDob(dob);
        user.setNeighborhood(neighborhood);
        user.setCity(city);
        user.setCountry(country);
        user.setProfileImage(imagePath);
        user.setProfession(profession);
        user.setRelationshipStatus(relationshipStatus);
        user.setGender(gender);
        user.setPhone(telephone);
        user.setBio(bio);

        userRepository.insertFullUser(
                firstName, lastName, userEmail, null, dob, neighborhood, city, country,
                imagePath, profession, relationshipStatus, gender, telephone, bio, finalFirebaseUid
        );

        try {
            td.teladoum.baobab.firebase.FirebaseHelper.getInstance().syncUserToRealtimeDbWithListener(
                    user,
                    aVoid -> {
                        if (isFinishing() || isDestroyed()) return;
                        sessionManager.createSession(
                                user.getId(),
                                user.getName(),
                                userEmail,
                                imagePath,
                                finalFirebaseUid
                        );
                        sessionManager.setProfileCreated(true);
                        Toasty.success(this, getString(R.string.toast_profile_created), Toast.LENGTH_SHORT).show();
                        startActivity(new Intent(CreateProfileActivity.this, AcceuilActivity.class));
                        finish();
                    },
                    e -> {
                        if (isFinishing() || isDestroyed()) return;
                        if (progressBarCreateProfile != null) progressBarCreateProfile.setVisibility(View.GONE);
                        setFieldsInteractable(true);
                        if (btnSubmitProfile != null) btnSubmitProfile.setVisibility(View.VISIBLE);
                        Toasty.error(this, getString(R.string.toast_cloud_save_error, e.getMessage() != null ? e.getMessage() : getString(R.string.toast_error)), Toast.LENGTH_SHORT).show();
                    }
            );
        } catch (Exception e) {
            if (!isFinishing() && !isDestroyed()) {
                if (progressBarCreateProfile != null) progressBarCreateProfile.setVisibility(View.GONE);
                setFieldsInteractable(true);
                if (btnSubmitProfile != null) btnSubmitProfile.setVisibility(View.VISIBLE);
                Toasty.error(this, "Erreur d'enregistrement cloud : " + (e.getMessage() != null ? e.getMessage() : "Permission refusée ou erreur réseau"), Toast.LENGTH_LONG).show();
            }
        }
    }

    /**
     * Active ou désactive l'interactivité des champs lors du chargement ou de la soumission.
     */
    private void setFieldsInteractable(boolean interactable) {
        if (etLastName != null) {
            etLastName.setFocusable(interactable);
            etLastName.setFocusableInTouchMode(interactable);
            etLastName.setClickable(interactable);
        }
        if (etFirstName != null) {
            etFirstName.setFocusable(interactable);
            etFirstName.setFocusableInTouchMode(interactable);
            etFirstName.setClickable(interactable);
        }
        if (etDob != null) etDob.setEnabled(interactable);
        if (etProfession != null) {
            etProfession.setFocusable(interactable);
            etProfession.setFocusableInTouchMode(interactable);
            etProfession.setClickable(interactable);
        }
        if (etBio != null) {
            etBio.setFocusable(interactable);
            etBio.setFocusableInTouchMode(interactable);
            etBio.setClickable(interactable);
        }
        if (etRelationshipStatus != null) {
            etRelationshipStatus.setFocusable(interactable);
            etRelationshipStatus.setFocusableInTouchMode(interactable);
            etRelationshipStatus.setClickable(interactable);
        }
        if (etTelephone != null) {
            etTelephone.setFocusable(interactable);
            etTelephone.setFocusableInTouchMode(interactable);
            etTelephone.setClickable(interactable);
        }
        if (etNeighborhood != null) {
            etNeighborhood.setFocusable(interactable);
            etNeighborhood.setFocusableInTouchMode(interactable);
            etNeighborhood.setClickable(interactable);
        }
        if (etCity != null) {
            etCity.setFocusable(interactable);
            etCity.setFocusableInTouchMode(interactable);
            etCity.setClickable(interactable);
        }
        if (etCountry != null) {
            etCountry.setFocusable(interactable);
            etCountry.setFocusableInTouchMode(interactable);
            etCountry.setClickable(interactable);
        }
        if (spinnerGender != null) spinnerGender.setEnabled(interactable);
        if (imgCreateProfileAvatar != null) imgCreateProfileAvatar.setEnabled(interactable);
    }

    /**
     * Vérifie si un profil existe déjà sur Firebase pour cet utilisateur afin d'éviter les doublons.
     */
    private void checkExistingProfileOnFirebase() {
        int userId = sessionManager.getUserId();

        if (userId <= 0) {
            return;
        }

        td.teladoum.baobab.firebase.FirebaseHelper.getInstance()
                .getRealtimeDb()
                .getReference("users")
                .child(String.valueOf(userId))
                .addListenerForSingleValueEvent(new com.google.firebase.database.ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull com.google.firebase.database.DataSnapshot snapshot) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }

                        if (snapshot.exists()) {
                            sessionManager.setProfileCreated(true);
                            startActivity(
                                    new Intent(
                                            CreateProfileActivity.this,
                                            AcceuilActivity.class
                                    )
                            );
                            finish();
                        }
                    }

                    @Override
                    public void onCancelled(@NonNull com.google.firebase.database.DatabaseError error) {
                    }
                });
    }
}