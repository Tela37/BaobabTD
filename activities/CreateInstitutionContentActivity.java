package td.teladoum.baobab.activities;

import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.Spinner;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.lifecycle.ViewModelProvider;

import dagger.hilt.android.AndroidEntryPoint;

import es.dmoral.toasty.Toasty;
import td.teladoum.baobab.R;
import td.teladoum.baobab.viewmodels.InstitutionViewModel;

@AndroidEntryPoint
public class CreateInstitutionContentActivity extends AppCompatActivity {

    private InstitutionViewModel viewModel;
    private String institutionId;

    private Spinner spinnerType;
    private EditText etTitle;
    private EditText etDetails;
    private EditText etExtra;
    private Button btnSubmit;
    private ProgressBar progressBar;

    /**
     * Point d'entrée de l'activité d'ajout de contenu d'institution (actualités, résultats, événements).
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_create_institution_content);

        viewModel = new ViewModelProvider(this).get(InstitutionViewModel.class);

        institutionId = getIntent().getStringExtra("institutionId");
        int defaultTab = getIntent().getIntExtra("defaultTab", 0);

        if (institutionId == null) {
            finish();
            return;
        }

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        toolbar.setNavigationOnClickListener(v -> finish());

        spinnerType = findViewById(R.id.spinnerContentType);
        etTitle = findViewById(R.id.etTitle);
        etDetails = findViewById(R.id.etDetailsOrContent);
        etExtra = findViewById(R.id.etExtraField);
        btnSubmit = findViewById(R.id.btnSubmitContent);
        progressBar = findViewById(R.id.progressBarPublish);

        String[] types = getResources().getStringArray(R.array.institution_content_types);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, types);
        spinnerType.setAdapter(adapter);
        spinnerType.setSelection(Math.min(defaultTab, 2));

        spinnerType.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                if (position == 0) {
                    etExtra.setHint(R.string.hint_image_link_optional);
                    etExtra.setVisibility(View.VISIBLE);
                } else if (position == 1) {
                    etExtra.setHint(R.string.hint_doc_link_optional);
                    etExtra.setVisibility(View.VISIBLE);
                } else {
                    etExtra.setHint(R.string.hint_date_location);
                    etExtra.setVisibility(View.VISIBLE);
                }
            }
            @Override public void onNothingSelected(android.widget.AdapterView<?> parent) {}
        });

        btnSubmit.setOnClickListener(v -> submitContent());
    }

    /**
     * Valide et soumet le nouveau contenu de l'institution via le ViewModel.
     */
    private void submitContent() {
        String title = etTitle.getText().toString().trim();
        String details = etDetails.getText().toString().trim();
        String extra = etExtra.getText().toString().trim();
        int typePos = spinnerType.getSelectedItemPosition();

        if (title.isEmpty() || details.isEmpty()) {
            Toasty.error(this, getString(R.string.toast_fill_title_content), Toasty.LENGTH_SHORT).show();
            return;
        }

        setPublishingState(true);

        Runnable onFailure = () -> {
            setPublishingState(false);
            Toasty.error(this, getString(R.string.toast_publish_error), Toasty.LENGTH_SHORT).show();
        };

        if (typePos == 0) {
            viewModel.addNews(institutionId, title, details, extra, () -> {
                Toasty.success(this, getString(R.string.toast_news_published), Toasty.LENGTH_SHORT).show();
                finish();
            }, onFailure);
        } else if (typePos == 1) {
            viewModel.addResult(institutionId, title, details, extra, () -> {
                Toasty.success(this, getString(R.string.toast_result_published), Toasty.LENGTH_SHORT).show();
                finish();
            }, onFailure);
        } else {
            viewModel.addEvent(institutionId, title, details, extra, getString(R.string.institution_event_default_location), extra, () -> {
                Toasty.success(this, getString(R.string.toast_event_published), Toasty.LENGTH_SHORT).show();
                finish();
            }, onFailure);
        }
    }

    /**
     * Active ou désactive l'interactivité des champs pendant la publication du contenu.
     */
    private void setPublishingState(boolean isPublishing) {
        if (btnSubmit != null) btnSubmit.setVisibility(isPublishing ? View.GONE : View.VISIBLE);
        if (progressBar != null) progressBar.setVisibility(isPublishing ? View.VISIBLE : View.GONE);
        if (spinnerType != null) spinnerType.setEnabled(!isPublishing);
        if (etTitle != null) etTitle.setEnabled(!isPublishing);
        if (etDetails != null) etDetails.setEnabled(!isPublishing);
        if (etExtra != null) etExtra.setEnabled(!isPublishing);
    }
}
