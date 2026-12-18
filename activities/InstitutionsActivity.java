package td.teladoum.baobab.activities;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.Button;
import android.widget.EditText;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.ChipGroup;

import java.util.ArrayList;
import java.util.List;

import dagger.hilt.android.AndroidEntryPoint;

import td.teladoum.baobab.R;
import td.teladoum.baobab.adapters.InstitutionAdapter;
import td.teladoum.baobab.helpers.BottomNavigationHelper;
import td.teladoum.baobab.models.Institution;
import td.teladoum.baobab.viewmodels.InstitutionViewModel;

@AndroidEntryPoint
public class InstitutionsActivity extends AppCompatActivity {

    private InstitutionViewModel viewModel;

    private InstitutionAdapter adapter;
    private final List<Institution> institutionList = new ArrayList<>();
    private final List<Institution> filteredList = new ArrayList<>();
    private String currentCategoryFilter = "TOUT";

    /**
     * Point d'entrée de l'activité des institutions : initialisation des vues,
     * du ViewModel, des filtres par catégorie et de la barre de recherche.
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_institutions);

        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(),
                getWindow().getDecorView());
        if (controller != null) {
            controller.setAppearanceLightStatusBars(true);
            controller.setAppearanceLightNavigationBars(true);
        }

        td.teladoum.baobab.utils.WindowUtils.setupEdgeToEdge(this);

        BottomNavigationHelper.setupBottomNavigation(this, BottomNavigationHelper.TAB_INSTITUTIONS);

        viewModel = new androidx.lifecycle.ViewModelProvider(this).get(InstitutionViewModel.class);

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> finish());

        EditText etSearch = findViewById(R.id.etSearchInstitution);
        Button btnCreate = findViewById(R.id.btnCreateInstitution);
        RecyclerView rvInstitutions = findViewById(R.id.rvInstitutions);
        ChipGroup chipGroup = findViewById(R.id.chipGroupCategories);

        rvInstitutions.setLayoutManager(new LinearLayoutManager(this));
        adapter = new InstitutionAdapter(filteredList, institution -> {
            Intent intent = new Intent(this, InstitutionDetailActivity.class);
            intent.putExtra("institution", institution);
            startActivity(intent);
        });
        rvInstitutions.setAdapter(adapter);

        btnCreate.setOnClickListener(v -> {
            startActivity(new Intent(this, CreateInstitutionActivity.class));
        });

        if (chipGroup != null) {
            chipGroup.setOnCheckedChangeListener((group, checkedId) -> {
                if (checkedId == R.id.chipUniversities) currentCategoryFilter = "Université";
                else if (checkedId == R.id.chipSchools) currentCategoryFilter = "École";
                else if (checkedId == R.id.chipHospitals) currentCategoryFilter = "Hôpital";
                else if (checkedId == R.id.chipMinistries) currentCategoryFilter = "Ministère";
                else currentCategoryFilter = "TOUT";
                filterList(etSearch.getText().toString());
            });
        }

        viewModel.getInstitutionsLiveData().observe(this, institutions -> {
            institutionList.clear();
            if (institutions != null) {
                institutionList.addAll(institutions);
            }
            filterList(etSearch.getText().toString());
        });

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                filterList(s.toString());
            }
            @Override public void afterTextChanged(Editable s) {}
        });
    }

    /**
     * Filtre la liste des institutions selon la catégorie sélectionnée et le texte recherché.
     */
    private void filterList(String query) {
        filteredList.clear();
        String lowerQuery = query != null ? query.trim().toLowerCase() : "";

        for (Institution inst : institutionList) {
            boolean matchCategory = "TOUT".equalsIgnoreCase(currentCategoryFilter) ||
                    (inst.getType() != null && inst.getType().toLowerCase().contains(currentCategoryFilter.toLowerCase()));
            boolean matchQuery = lowerQuery.isEmpty() ||
                    (inst.getName() != null && inst.getName().toLowerCase().contains(lowerQuery)) ||
                    (inst.getCity() != null && inst.getCity().toLowerCase().contains(lowerQuery)) ||
                    (inst.getType() != null && inst.getType().toLowerCase().contains(lowerQuery));

            if (matchCategory && matchQuery) {
                filteredList.add(inst);
            }
        }
        if (adapter != null) adapter.notifyDataSetChanged();
    }
}
