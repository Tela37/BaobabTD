package td.teladoum.baobab.activities;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.MenuItem;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import javax.inject.Inject;

import dagger.hilt.android.AndroidEntryPoint;
import es.dmoral.toasty.Toasty;
import td.teladoum.baobab.R;
import td.teladoum.baobab.helpers.GeminiHelper;
import td.teladoum.baobab.models.User;
import td.teladoum.baobab.repositories.MarketplaceRepository;
import td.teladoum.baobab.repositories.UserRepository;
import td.teladoum.baobab.utils.ImageUtils;
import td.teladoum.baobab.utils.SessionManager;

/**
 * 📚 [GUIDE PÉDAGOGIQUE - PublishMarketplaceActivity]
 * Cette activité permet à un utilisateur de publier une annonce sur la Marketplace.
 * Elle met en œuvre :
 * - L'injection de dépendances avec Hilt (@AndroidEntryPoint).
 * - La sélection multiple de photos depuis la galerie (ActivityResultLauncher).
 * - L'assistance rédactionnelle par Intelligence Artificielle (Gemini).
 * - La gestion des états de chargement (ProgressBar) lors de la soumission de l'annonce.
 */
@AndroidEntryPoint
public class PublishMarketplaceActivity extends AppCompatActivity {

    // Injection automatique des dépendances par Hilt (pas besoin de faire "new Repository()")
    @Inject
    MarketplaceRepository repository;

    @Inject
    SessionManager sessionManager;

    @Inject
    UserRepository userRepository;

    // Listes et tableaux pour gérer la sélection multiple de photos (jusqu'à 5 photos)
    private final java.util.List<Uri> selectedImageUris = new java.util.ArrayList<>();
    private final ImageView[] imgPhotos = new ImageView[5];
    private final View[] layoutPlaceholders = new View[5];
    private String savedImagePath;

    // Champs de saisie et listes déroulantes (Spinners)
    private EditText etItemTitle, etItemPrice, etSellerPhone, etItemDescription;
    private Spinner spinnerCategory, spinnerCity;
    private int editItemId = -1;

    /**
     * [CONTRAT DE RÉSULTAT - Gallery Picker]
     * Permet de lancer le sélecteur de fichiers de la galerie et de récupérer les photos sélectionnées par l'utilisateur.
     */
    private final ActivityResultLauncher<Intent> multipleImagePickerLauncher =
            registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    Intent data = result.getData();
                    java.util.List<Uri> uris = new java.util.ArrayList<>();

                    // Gestion de la sélection multiple ou simple
                    if (data.getClipData() != null) {
                        int count = data.getClipData().getItemCount();
                        for (int i = 0; i < count; i++) {
                            uris.add(data.getClipData().getItemAt(i).getUri());
                        }
                    } else if (data.getData() != null) {
                        uris.add(data.getData());
                    }

                    // Limitation à 5 photos maximum
                    if (!uris.isEmpty()) {
                        selectedImageUris.clear();
                        int limit = Math.min(uris.size(), 5);
                        for (int i = 0; i < limit; i++) {
                            selectedImageUris.add(uris.get(i));
                        }
                        if (uris.size() > 5) {
                            Toasty.info(this, "Maximum 5 photos autorisées.", Toasty.LENGTH_SHORT).show();
                        } else {
                            Toasty.success(this, selectedImageUris.size() + " photo(s) sélectionnée(s).", Toasty.LENGTH_SHORT).show();
                        }
                        updatePhotoSlotsUI();
                    }
                }
            });

    /**
     * Met à jour l'interface graphique des emplacements de photos (miniatures) selon les images choisies.
     */
    private void updatePhotoSlotsUI() {
        for (int i = 0; i < 5; i++) {
            if (imgPhotos[i] != null && layoutPlaceholders[i] != null) {
                if (i < selectedImageUris.size()) {
                    ImageUtils.loadPostImage(this, selectedImageUris.get(i).toString(), imgPhotos[i]);
                    imgPhotos[i].setVisibility(View.VISIBLE);
                    layoutPlaceholders[i].setVisibility(View.GONE);
                } else {
                    imgPhotos[i].setImageURI(null);
                    imgPhotos[i].setImageDrawable(null);
                    imgPhotos[i].setVisibility(View.GONE);
                    layoutPlaceholders[i].setVisibility(View.VISIBLE);
                }
            }
        }
    }

    /**
     * Ouvre la galerie pour sélectionner des images.
     */
    private void launchImagePicker() {
        Intent intent = new Intent(Intent.ACTION_PICK);
        intent.setDataAndType(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/*");
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        intent.putExtra(android.provider.DocumentsContract.EXTRA_INITIAL_URI, android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        multipleImagePickerLauncher.launch(intent);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_publish_marketplace);

        // Configuration de l'affichage Edge-to-Edge (bords de l'écran)
        td.teladoum.baobab.utils.WindowUtils.setupEdgeToEdge(this);

        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (controller != null) {
            controller.setAppearanceLightStatusBars(true);
            controller.setAppearanceLightNavigationBars(true);
        }

        // Configuration de la barre d'outils (Toolbar)
        Toolbar toolbar = findViewById(R.id.toolbarPublishMarketplace);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setDisplayShowHomeEnabled(true);
        }

        // Liaison des vues d'images miniatures
        imgPhotos[0] = findViewById(R.id.imgPhoto1);
        imgPhotos[1] = findViewById(R.id.imgPhoto2);
        imgPhotos[2] = findViewById(R.id.imgPhoto3);
        imgPhotos[3] = findViewById(R.id.imgPhoto4);
        imgPhotos[4] = findViewById(R.id.imgPhoto5);

        layoutPlaceholders[0] = findViewById(R.id.layoutPlaceholder1);
        layoutPlaceholders[1] = findViewById(R.id.layoutPlaceholder2);
        layoutPlaceholders[2] = findViewById(R.id.layoutPlaceholder3);
        layoutPlaceholders[3] = findViewById(R.id.layoutPlaceholder4);
        layoutPlaceholders[4] = findViewById(R.id.layoutPlaceholder5);

        // Écouteurs de clics pour l'ajout de photos
        View.OnClickListener photoClickListener = v -> launchImagePicker();
        View card1 = findViewById(R.id.cardPhoto1);
        View card2 = findViewById(R.id.cardPhoto2);
        View card3 = findViewById(R.id.cardPhoto3);
        View card4 = findViewById(R.id.cardPhoto4);
        View card5 = findViewById(R.id.cardPhoto5);
        if (card1 != null) card1.setOnClickListener(photoClickListener);
        if (card2 != null) card2.setOnClickListener(photoClickListener);
        if (card3 != null) card3.setOnClickListener(photoClickListener);
        if (card4 != null) card4.setOnClickListener(photoClickListener);
        if (card5 != null) card5.setOnClickListener(photoClickListener);

        // Liaison des champs de texte et des listes déroulantes
        etItemTitle = findViewById(R.id.etItemTitle);
        etItemPrice = findViewById(R.id.etItemPrice);
        etSellerPhone = findViewById(R.id.etSellerPhone);
        etItemDescription = findViewById(R.id.etItemDescription);

        User currentUser = userRepository.getUserById(sessionManager.getUserId());
        if (currentUser != null && currentUser.getPhone() != null && !currentUser.getPhone().trim().isEmpty()) {
            if (etSellerPhone != null) {
                etSellerPhone.setText(currentUser.getPhone());
            }
        }

        spinnerCategory = findViewById(R.id.spinnerCategory);
        setupCategorySpinner();

        spinnerCity = findViewById(R.id.spinnerCity);
        setupCitySpinner();

        editItemId = getIntent().getIntExtra("edit_item_id", -1);
        if (editItemId != -1) {
            if (getSupportActionBar() != null) {
                getSupportActionBar().setTitle(R.string.title_edit_ad);
            }
            if (etItemTitle != null) etItemTitle.setText(getIntent().getStringExtra("title"));
            double price = getIntent().getDoubleExtra("price", 0);
            if (etItemPrice != null && price > 0) etItemPrice.setText(String.valueOf((long) price));
            if (etItemDescription != null) etItemDescription.setText(getIntent().getStringExtra("description"));
            String phone = getIntent().getStringExtra("seller_phone");
            if (etSellerPhone != null && phone != null) etSellerPhone.setText(phone);

            String cat = getIntent().getStringExtra("category");
            if (cat != null && spinnerCategory != null) {
                String[] cats = getResources().getStringArray(R.array.marketplace_publish_categories);
                for (int i = 0; i < cats.length; i++) {
                    if (cats[i].equalsIgnoreCase(cat) || cats[i].toUpperCase().contains(cat.toUpperCase())) {
                        spinnerCategory.setSelection(i);
                        break;
                    }
                }
            }

            String city = getIntent().getStringExtra("city");
            if (city != null && spinnerCity != null) {
                String[] cities = getResources().getStringArray(R.array.marketplace_publish_cities);
                for (int i = 0; i < cities.length; i++) {
                    if (cities[i].equalsIgnoreCase(city)) {
                        spinnerCity.setSelection(i);
                        break;
                    }
                }
            }

            Button btnSubmitInit = findViewById(R.id.btnSubmitPublish);
            if (btnSubmitInit != null) btnSubmitInit.setText("Mettre à jour");
        }

        // Bouton de publication
        Button btnSubmit = findViewById(R.id.btnSubmitPublish);
        if (btnSubmit != null) {
            btnSubmit.setOnClickListener(v -> submitPublish());
        }

        // Bouton d'aide à la rédaction par IA (Gemini)
        Button btnAi = findViewById(R.id.btnGenerateDescriptionAi);
        if (btnAi != null) {
            btnAi.setOnClickListener(v -> generateDescriptionWithAi());
        }
    }

    /**
     * [INTELLIGENCE ARTIFICIELLE - Gemini]
     * Génère automatiquement une description professionnelle pour l'annonce en se basant sur le titre et la ville.
     */
    private void generateDescriptionWithAi() {
        String title = etItemTitle.getText().toString().trim();
        String price = etItemPrice.getText().toString().trim();
        String city = (String) spinnerCity.getSelectedItem();

        String prompt = getString(R.string.marketplace_ai_prompt_prefix) + (title.isEmpty() ? getString(R.string.marketplace_ai_default_item) : title)
                + getString(R.string.marketplace_ai_prompt_at) + (city != null ? city : getString(R.string.default_city_ndjamena)) + (price.isEmpty() ? "" : getString(R.string.marketplace_ai_prompt_price_prefix) + price + getString(R.string.currency_fcfa)) + ".";

        Toasty.info(this, getString(R.string.marketplace_ai_generating), Toasty.LENGTH_SHORT).show();
        GeminiHelper.generateWritingAssistant(this, prompt, new GeminiHelper.AiCallback() {
            @Override
            public void onSuccess(String result) {
                if (etItemDescription != null) etItemDescription.setText(result);
                Toasty.success(PublishMarketplaceActivity.this, getString(R.string.marketplace_ai_generated_success), Toasty.LENGTH_SHORT).show();
            }

            @Override
            public void onError(String error) {
                Toasty.error(PublishMarketplaceActivity.this, getString(R.string.marketplace_ai_error_format, error), Toasty.LENGTH_SHORT).show();
            }
        });
    }

    /**
     * Initialise le Spinner des catégories d'annonces à l'aide d'un ArrayAdapter.
     */
    private void setupCategorySpinner() {
        String[] categories = getResources().getStringArray(R.array.marketplace_publish_categories);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, categories);
        spinnerCategory.setAdapter(adapter);
    }

    /**
     * Initialise le Spinner des villes du Tchad.
     */
    private void setupCitySpinner() {
        String[] cities = getResources().getStringArray(R.array.marketplace_publish_cities);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, cities);
        spinnerCity.setAdapter(adapter);
    }

    /**
     * [SOUMMISSION DE L'ANNONCE]
     * Valide les champs obligatoires, enregistre les images en local, active la barre de progression (ProgressBar)
     * et publie l'annonce via le repository.
     */
    private void submitPublish() {
        String title = etItemTitle.getText().toString().trim();
        String priceStr = etItemPrice.getText().toString().trim();
        String phone = etSellerPhone.getText().toString().trim();
        String description = etItemDescription.getText().toString().trim();

        // Validation du titre
        if (title.isEmpty()) {
            Toasty.warning(this, getString(R.string.marketplace_toast_title_required), Toast.LENGTH_SHORT).show();
            return;
        }

        // Validation du téléphone
        if (phone.isEmpty()) {
            Toasty.warning(this, getString(R.string.marketplace_toast_phone_required), Toast.LENGTH_SHORT).show();
            return;
        }

        // Sauvegarde des images sélectionnées dans le stockage interne de l'appareil
        StringBuilder pathBuilder = new StringBuilder();
        for (Uri uri : selectedImageUris) {
            String path = ImageUtils.saveImageToInternalStorage(this, uri);
            if (path != null && !path.trim().isEmpty()) {
                if (pathBuilder.length() > 0) pathBuilder.append("||");
                pathBuilder.append(path);
            }
        }
        savedImagePath = pathBuilder.toString();

        // Désactivation des champs et affichage de la ProgressBar pendant le chargement
        setFieldsInteractable(false);
        View btnSubmit = findViewById(R.id.btnSubmitPublish);
        if (btnSubmit != null) btnSubmit.setEnabled(false);
        android.widget.ProgressBar progressPublish = findViewById(R.id.progressPublish);
        if (progressPublish != null) progressPublish.setVisibility(View.VISIBLE);

        double price = 0;
        if (!priceStr.isEmpty()) {
            try {
                price = Double.parseDouble(priceStr);
            } catch (Exception ignored) {}
        }

        int catPos = spinnerCategory.getSelectedItemPosition();
        String category = "VENTE";
        if (catPos == 1) category = "ACHAT";
        else if (catPos == 2) category = "SERVICES";
        else if (catPos == 3) category = "IMMOBILIER";
        else if (catPos == 4) category = "EMPLOI";

        String city = (String) spinnerCity.getSelectedItem();

        User currentUser = userRepository.getUserById(sessionManager.getUserId());
        String sellerName = currentUser != null && currentUser.getName() != null ? currentUser.getName() : getString(R.string.marketplace_default_user);

        // Publication effective via le Repository (Cloud / Base de données)
        if (editItemId != -1) {
            String existingImagePath = getIntent().getStringExtra("image_path");
            String finalImagePath = savedImagePath.isEmpty() ? (existingImagePath != null ? existingImagePath : "") : savedImagePath;
            repository.updateItem(editItemId, title, description, price, category, city, finalImagePath, () -> {
                if (progressPublish != null) progressPublish.setVisibility(View.GONE);
                Toasty.success(this, getString(R.string.marketplace_toast_item_updated), Toast.LENGTH_LONG).show();
                finish();
            }, () -> {
                if (progressPublish != null) progressPublish.setVisibility(View.GONE);
                setFieldsInteractable(true);
                View btnSubmitRefresh = findViewById(R.id.btnSubmitPublish);
                if (btnSubmitRefresh != null) btnSubmitRefresh.setEnabled(true);
                Toasty.error(this, getString(R.string.marketplace_toast_publish_error), Toast.LENGTH_SHORT).show();
            });
        } else {
            repository.publishItem(sessionManager.getUserId(), sellerName, phone, title, description, price, category, city, savedImagePath, () -> {
                if (progressPublish != null) progressPublish.setVisibility(View.GONE);
                Toasty.success(this, getString(R.string.marketplace_toast_published_success), Toast.LENGTH_LONG).show();
                finish();
            }, () -> {
                if (progressPublish != null) progressPublish.setVisibility(View.GONE);
                setFieldsInteractable(true);
                View btnSubmitRefresh = findViewById(R.id.btnSubmitPublish);
                if (btnSubmitRefresh != null) btnSubmitRefresh.setEnabled(true);
                Toasty.error(this, getString(R.string.marketplace_toast_publish_error), Toast.LENGTH_SHORT).show();
            });
        }
    }

    /**
     * Active ou désactive l'interactivité des champs du formulaire pendant la publication.
     */
    private void setFieldsInteractable(boolean interactable) {
        if (etItemTitle != null) {
            etItemTitle.setFocusable(interactable);
            etItemTitle.setFocusableInTouchMode(interactable);
            etItemTitle.setClickable(interactable);
        }
        if (etItemPrice != null) {
            etItemPrice.setFocusable(interactable);
            etItemPrice.setFocusableInTouchMode(interactable);
            etItemPrice.setClickable(interactable);
        }
        if (etSellerPhone != null) {
            etSellerPhone.setFocusable(interactable);
            etSellerPhone.setFocusableInTouchMode(interactable);
            etSellerPhone.setClickable(interactable);
        }
        if (etItemDescription != null) {
            etItemDescription.setFocusable(interactable);
            etItemDescription.setFocusableInTouchMode(interactable);
            etItemDescription.setClickable(interactable);
        }
        if (spinnerCategory != null) spinnerCategory.setEnabled(interactable);
        if (spinnerCity != null) spinnerCity.setEnabled(interactable);
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == android.R.color.background_dark || item.getItemId() == android.R.id.home) {
            finish();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }
}
