package td.teladoum.baobab.ui.learning;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

import td.teladoum.baobab.R;
import td.teladoum.baobab.adapters.LearningHistoryAdapter;
import td.teladoum.baobab.models.LearningHistoryItem;
import td.teladoum.baobab.utils.SessionManager;

/**
 * Activité affichant l'historique d'activité de l'étudiant ("Mon activité").
 */
public class LearningHistoryActivity extends AppCompatActivity {

    private LearningHistoryAdapter adapter;
    private SessionManager sessionManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_learning_history);

        td.teladoum.baobab.utils.WindowUtils.setupEdgeToEdge(this);

        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (controller != null) {
            controller.setAppearanceLightStatusBars(true);
            controller.setAppearanceLightNavigationBars(true);
        }

        Toolbar toolbar = findViewById(R.id.toolbarHistory);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle(R.string.my_activity_history);
        }

        sessionManager = new SessionManager(this);

        RecyclerView rvHistory = findViewById(R.id.rvHistory);
        rvHistory.setLayoutManager(new LinearLayoutManager(this));

        List<LearningHistoryItem> mockHistory = new ArrayList<>();
        long now = System.currentTimeMillis();
        mockHistory.add(new LearningHistoryItem("1", sessionManager.getUserId(), "res1", "Lecture PDF", "Cours de Mathématiques - Terminale C", now - 3600000L, "45 min"));
        mockHistory.add(new LearningHistoryItem("2", sessionManager.getUserId(), "res2", "Quiz terminé", "Quiz de Physique (Score: 18/20)", now - 86400000L, "15 min"));
        mockHistory.add(new LearningHistoryItem("3", sessionManager.getUserId(), "res3", "Téléchargement", "Annales BAC 2024 - Mathématiques", now - 172800000L, "1 min"));
        mockHistory.add(new LearningHistoryItem("4", sessionManager.getUserId(), "res4", "Question publiée", "Comment résoudre cette intégrale ?", now - 259200000L, "5 min"));
        mockHistory.add(new LearningHistoryItem("5", sessionManager.getUserId(), "res5", "Réponse publiée", "Explication du théorème de Pythagore", now - 345600000L, "10 min"));

        adapter = new LearningHistoryAdapter(mockHistory);
        rvHistory.setAdapter(adapter);
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }
}
