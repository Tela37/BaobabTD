package td.teladoum.baobab.ui.learning;

import android.os.Bundle;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.ChipGroup;

import java.util.ArrayList;
import java.util.List;

import td.teladoum.baobab.R;
import td.teladoum.baobab.adapters.ExamAnnalAdapter;
import td.teladoum.baobab.models.ExamAnnal;

/**
 * Activité du Centre d'Examen et Annales (BEPC, BAC, ENA, IUSTA, Concours, Universités).
 */
public class ExamAnnalesActivity extends AppCompatActivity implements ExamAnnalAdapter.OnExamClickListener {

    private ExamAnnalAdapter adapter;
    private List<ExamAnnal> allAnnales;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_exam_annales);

        td.teladoum.baobab.utils.WindowUtils.setupEdgeToEdge(this);

        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (controller != null) {
            controller.setAppearanceLightStatusBars(true);
            controller.setAppearanceLightNavigationBars(true);
        }

        Toolbar toolbar = findViewById(R.id.toolbarAnnales);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle(R.string.title_annales_concours);
        }

        RecyclerView rvAnnales = findViewById(R.id.rvAnnales);
        rvAnnales.setLayoutManager(new LinearLayoutManager(this));

        loadMockAnnales();
        adapter = new ExamAnnalAdapter(new ArrayList<>(allAnnales), this);
        rvAnnales.setAdapter(adapter);

        ChipGroup chipGroup = findViewById(R.id.chipGroupCategories);
        chipGroup.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == R.id.chipAll) {
                adapter.updateData(allAnnales);
            } else if (checkedId == R.id.chipBepc) {
                filterByCategory("BEPC");
            } else if (checkedId == R.id.chipBac) {
                filterByCategory("BAC");
            } else if (checkedId == R.id.chipEna) {
                filterByCategory("ENA");
            } else if (checkedId == R.id.chipIusta) {
                filterByCategory("IUSTA");
            } else if (checkedId == R.id.chipConcours) {
                filterByCategory("Concours");
            } else if (checkedId == R.id.chipUniversites) {
                filterByCategory("Universités");
            }
        });
    }

    private void loadMockAnnales() {
        allAnnales = new ArrayList<>();
        allAnnales.add(new ExamAnnal("1", "Épreuve de Mathématiques - Session Normale", "BAC", "Mathématiques", "2024", "4h", "Terminale C", "", ""));
        allAnnales.add(new ExamAnnal("2", "Composition de Physique-Chimie", "BAC", "Physique-Chimie", "2024", "3h", "Terminale D", "", ""));
        allAnnales.add(new ExamAnnal("3", "Sujet de Français - Examen du BEPC", "BEPC", "Français", "2023", "2h", "3ème", "", ""));
        allAnnales.add(new ExamAnnal("4", "Concours d'entrée à l'ENA - Culture Générale", "ENA", "Culture Générale", "2023", "3h", "Concours National", "", ""));
        allAnnales.add(new ExamAnnal("5", "Examen de Génie Civil - IUSTA", "IUSTA", "Génie Civil", "2024", "4h", "Licence 3", "", ""));
        allAnnales.add(new ExamAnnal("6", "Concours Administratif - Note de Synthèse", "Concours", "Synthèse de Dossier", "2023", "4h", "Fonction Publique", "", ""));
        allAnnales.add(new ExamAnnal("7", "Algèbre Avancée - Examen Semestriel", "Universités", "Mathématiques Sup", "2024", "3h", "1ère Année Université", "", ""));
    }

    private void filterByCategory(String category) {
        List<ExamAnnal> filtered = new ArrayList<>();
        for (ExamAnnal annal : allAnnales) {
            if (category.equals(annal.getCategory())) {
                filtered.add(annal);
            }
        }
        adapter.updateData(filtered);
    }

    @Override
    public void onTakeExamClick(ExamAnnal annal) {
        Toast.makeText(this, getString(R.string.exam_launch_mode_format, annal.getTitle()), Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onViewPdfClick(ExamAnnal annal) {
        Toast.makeText(this, getString(R.string.exam_open_pdf_format, annal.getTitle()), Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onViewCorrectionClick(ExamAnnal annal) {
        Toast.makeText(this, getString(R.string.exam_open_correction_format, annal.getTitle()), Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onCreateQuizClick(ExamAnnal annal) {
        Toast.makeText(this, getString(R.string.exam_generate_ai_quiz_format, annal.getTitle()), Toast.LENGTH_SHORT).show();
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }
}
