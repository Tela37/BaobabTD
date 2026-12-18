package td.teladoum.baobab.activities;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Spinner;

import androidx.activity.result.ActivityResultLauncher;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.lifecycle.ViewModelProvider;

import com.bumptech.glide.Glide;
import com.canhub.cropper.CropImageContract;
import com.canhub.cropper.CropImageContractOptions;
import com.canhub.cropper.CropImageOptions;

import javax.inject.Inject;

import dagger.hilt.android.AndroidEntryPoint;
import es.dmoral.toasty.Toasty;
import td.teladoum.baobab.R;
import td.teladoum.baobab.models.Institution;
import td.teladoum.baobab.utils.ImageUtils;
import td.teladoum.baobab.utils.SessionManager;
import td.teladoum.baobab.viewmodels.InstitutionViewModel;

@AndroidEntryPoint
public class CreateInstitutionActivity extends AppCompatActivity {

    private InstitutionViewModel viewModel;

    @Inject
    SessionManager sessionManager;

    private ImageView imgLogo;
    private EditText etName, etCity, etAddress, etPhone, etEmail, etDescription;
    private Spinner spinnerType;

    private String logoPath = "";

    private final ActivityResultLauncher<CropImageContractOptions> imageCropperLauncher =
            registerForActivityResult(new CropImageContract(), result -> {
                if (result.isSuccessful() && result.getUriContent() != null) {
                    Uri uri = result.getUriContent();
                    logoPath = ImageUtils.saveImageToInternalStorage(this, uri);
                    if (imgLogo != null) imgLogo.setImageURI(uri);
                }
            });

    private final ActivityResultLauncher<Intent> directGalleryLauncher =
            registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    Uri uri = result.getData().getData();
                    if (uri != null) {
                        CropImageOptions options = ImageUtils.getDefaultCropImageOptions();
                        options.aspectRatioX = 1;
                        options.aspectRatioY = 1;
                        options.fixAspectRatio = true;
                        imageCropperLauncher.launch(new CropImageContractOptions(uri, options));
                    }
                }
            });

    /**
     * Point d'entrée de l'activité de création d'institution : initialisation des vues,
     * configuration du logo et du spinner de type.
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
     //   androidx.activity.EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_create_institution);

        viewModel = new ViewModelProvider(this).get(InstitutionViewModel.class);

        Toolbar toolbar = findViewById(R.id.toolbarCreateInstitution);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        toolbar.setNavigationOnClickListener(v -> finish());

        imgLogo = findViewById(R.id.imgInstitutionLogo);
        Button btnSelectLogo = findViewById(R.id.btnSelectLogo);
        etName = findViewById(R.id.etInstitutionName);
        etCity = findViewById(R.id.etInstitutionCity);
        etAddress = findViewById(R.id.etInstitutionAddress);
        etPhone = findViewById(R.id.etInstitutionPhone);
        etEmail = findViewById(R.id.etInstitutionEmail);
        etDescription = findViewById(R.id.etInstitutionDescription);
        spinnerType = findViewById(R.id.spinnerInstitutionType);
        Button btnSubmit = findViewById(R.id.btnSubmitInstitution);

        String[] types = getResources().getStringArray(R.array.institution_types);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, types);
        spinnerType.setAdapter(adapter);

        Institution editingInstitution = (Institution) getIntent().getSerializableExtra("institution");
        if (editingInstitution != null) {
            toolbar.setTitle(R.string.title_edit_institution);
            etName.setText(editingInstitution.getName());
            etCity.setText(editingInstitution.getCity());
            etAddress.setText(editingInstitution.getAddress());
            etPhone.setText(editingInstitution.getPhone());
            etEmail.setText(editingInstitution.getEmail());
            etDescription.setText(editingInstitution.getDescription());
            logoPath = editingInstitution.getLogoUrl() != null ? editingInstitution.getLogoUrl() : "";
            if (logoPath != null && !logoPath.isEmpty() && imgLogo != null) {
                Glide.with(this).load(logoPath).placeholder(R.drawable.baobab).into(imgLogo);
            }
            if (editingInstitution.getType() != null) {
                for (int i = 0; i < types.length; i++) {
                    if (types[i].equalsIgnoreCase(editingInstitution.getType())) {
                        spinnerType.setSelection(i);
                        break;
                    }
                }
            }
            btnSubmit.setText(R.string.update);
        }

        btnSelectLogo.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_PICK);
            intent.setDataAndType(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/*");
            directGalleryLauncher.launch(intent);
        });

        btnSubmit.setOnClickListener(v -> {
            String name = etName.getText().toString().trim();
            String city = etCity.getText().toString().trim();
            String address = etAddress.getText().toString().trim();
            String phone = etPhone.getText().toString().trim();
            String email = etEmail.getText().toString().trim();
            String desc = etDescription.getText().toString().trim();
            String type = spinnerType.getSelectedItem().toString();

            if (name.isEmpty() || city.isEmpty()) {
                Toasty.error(this, getString(R.string.toast_fill_name_city), Toasty.LENGTH_SHORT).show();
                return;
            }

            setFieldsInteractable(false);
            btnSubmit.setEnabled(false);

            String userId = sessionManager != null ? String.valueOf(sessionManager.getUserId()) : "admin";

            if (editingInstitution != null) {
                editingInstitution.setName(name);
                editingInstitution.setCity(city);
                editingInstitution.setAddress(address);
                editingInstitution.setPhone(phone);
                editingInstitution.setEmail(email);
                editingInstitution.setDescription(desc);
                editingInstitution.setType(type);
                if (logoPath != null && !logoPath.isEmpty()) {
                    editingInstitution.setLogoUrl(logoPath);
                }
                viewModel.updateInstitution(editingInstitution, () -> {
                    Toasty.success(this, getString(R.string.toast_institution_updated), Toasty.LENGTH_SHORT).show();
                    finish();
                }, () -> {
                    setFieldsInteractable(true);
                    btnSubmit.setEnabled(true);
                    Toasty.error(this, getString(R.string.toast_update_error), Toasty.LENGTH_SHORT).show();
                });
            } else {
                Institution institution = new Institution(
                        null, name, type, city, desc, logoPath, "", address, phone, email, userId, System.currentTimeMillis()
                );

                viewModel.createInstitution(institution, () -> {
                    Toasty.success(this, getString(R.string.toast_institution_created), Toasty.LENGTH_SHORT).show();
                    finish();
                }, () -> {
                    setFieldsInteractable(true);
                    btnSubmit.setEnabled(true);
                    Toasty.error(this, getString(R.string.toast_creation_error), Toasty.LENGTH_SHORT).show();
                });
            }
        });
    }

    /**
     * Active ou désactive l'interactivité des champs du formulaire de création d'institution.
     */
    private void setFieldsInteractable(boolean interactable) {
        if (etName != null) {
            etName.setFocusable(interactable);
            etName.setFocusableInTouchMode(interactable);
            etName.setClickable(interactable);
        }
        if (etCity != null) {
            etCity.setFocusable(interactable);
            etCity.setFocusableInTouchMode(interactable);
            etCity.setClickable(interactable);
        }
        if (etAddress != null) {
            etAddress.setFocusable(interactable);
            etAddress.setFocusableInTouchMode(interactable);
            etAddress.setClickable(interactable);
        }
        if (etPhone != null) {
            etPhone.setFocusable(interactable);
            etPhone.setFocusableInTouchMode(interactable);
            etPhone.setClickable(interactable);
        }
        if (etEmail != null) {
            etEmail.setFocusable(interactable);
            etEmail.setFocusableInTouchMode(interactable);
            etEmail.setClickable(interactable);
        }
        if (etDescription != null) {
            etDescription.setFocusable(interactable);
            etDescription.setFocusableInTouchMode(interactable);
            etDescription.setClickable(interactable);
        }
        if (spinnerType != null) spinnerType.setEnabled(interactable);
    }
}
