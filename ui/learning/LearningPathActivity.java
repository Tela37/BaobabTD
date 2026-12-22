package td.teladoum.baobab.ui.learning;

import android.os.Bundle;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

import td.teladoum.baobab.R;
import td.teladoum.baobab.adapters.LearningPathAdapter;
import td.teladoum.baobab.models.LearningPath;

/**
 * Activité des Parcours d'Apprentissage (La fonctionnalité clé unifiée : Cours, Exercices, Quiz, Annales, IA).
 */
public class LearningPathActivity extends AppCompatActivity implements LearningPathAdapter.OnPathClickListener {

    private LearningPathAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_learning_path);

        td.teladoum.baobab.utils.WindowUtils.setupEdgeToEdge(this);

        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (controller != null) {
            controller.setAppearanceLightStatusBars(true);
            controller.setAppearanceLightNavigationBars(true);
        }

        Toolbar toolbar = findViewById(R.id.toolbarPath);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle(R.string.learning_path_title);
        }

        RecyclerView rvPaths = findViewById(R.id.rvLearningPaths);
        rvPaths.setLayoutManager(new LinearLayoutManager(this));

        List<LearningPath> paths = new ArrayList<>();
        paths.add(new LearningPath("p1", "Mathématiques - Terminale C & D", "Parcours complet couvrant Analyse, Algèbre, Probabilités et Annales BAC.", "Mathématiques", "Terminale", 65, 14, 30, 10, 6));
        paths.add(new LearningPath("p2", "Physique-Chimie - Terminale Scientifique", "Mécanique, Électricité, Thermodynamique, Optique et sujets corrigés.", "Physique", "Terminale", 40, 10, 20, 8, 5));
        paths.add(new LearningPath("p3", "Culture Générale & Préparation ENA", "Philosophie, Institutions, Économie et dissertations types.", "Culture Générale", "ENA / Concours", 20, 8, 15, 6, 4));
        paths.add(new LearningPath("p4", "Français & Expression Écrite - BEPC", "Grammaire, Conjugaison, Résumé de texte et dictées préparées.", "Français", "3ème (BEPC)", 85, 12, 25, 12, 8));

        adapter = new LearningPathAdapter(paths, this);
        rvPaths.setAdapter(adapter);
    }

    @Override
    public void onPathClick(LearningPath path) {
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.path_dialog_title_format, path.getTitle()))
                .setMessage(getString(R.string.path_dialog_msg_format, path.getDescription(), path.getProgressPercent()))
                .setPositiveButton(R.string.btn_resume_course, (dialog, which) -> Toast.makeText(this, R.string.toast_opening_path, Toast.LENGTH_SHORT).show())
                .setNeutralButton(R.string.btn_view_annales, (dialog, which) -> Toast.makeText(this, R.string.toast_opening_annales, Toast.LENGTH_SHORT).show())
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }
}
