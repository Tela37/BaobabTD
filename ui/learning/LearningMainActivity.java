package td.teladoum.baobab.ui.learning;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.lifecycle.ViewModelProvider;

import td.teladoum.baobab.R;
import td.teladoum.baobab.utils.SessionManager;

/**
 * Activité principale de Baobab Learning (Bibliothèque, Annales, Quiz, Tableau de bord, Niveau, XP, Historique, Parcours).
 */
public class LearningMainActivity extends AppCompatActivity {

    private LearningViewModel viewModel;
    private SessionManager sessionManager;
    private TextView tvDocsRead, tvCoursesDown, tvStudyTime, tvQuizzesPassed;
    private TextView tvUserLevel, tvXpProgress;
    private ProgressBar progressBarXp;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_learning_main);

        td.teladoum.baobab.utils.WindowUtils.setupEdgeToEdge(this);

        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (controller != null) {
            controller.setAppearanceLightStatusBars(true);
            controller.setAppearanceLightNavigationBars(true);
        }

        Toolbar toolbar = findViewById(R.id.toolbarLearning);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle(R.string.title_baobab_learning);
        }

        sessionManager = new SessionManager(this);
        viewModel = new ViewModelProvider(this).get(LearningViewModel.class);

        tvDocsRead = findViewById(R.id.tvDocsRead);
        tvCoursesDown = findViewById(R.id.tvCoursesDown);
        tvStudyTime = findViewById(R.id.tvStudyTime);
        tvQuizzesPassed = findViewById(R.id.tvQuizzesPassed);
        tvUserLevel = findViewById(R.id.tvUserLevel);
        tvXpProgress = findViewById(R.id.tvXpProgress);
        progressBarXp = findViewById(R.id.progressBarXp);

        Button btnLibrary = findViewById(R.id.btnOpenLibrary);
        Button btnAnnales = findViewById(R.id.btnOpenAnnales);
        Button btnQuiz = findViewById(R.id.btnOpenQuiz);
        Button btnFavorites = findViewById(R.id.btnOpenFavorites);
        Button btnHistory = findViewById(R.id.btnOpenHistory);
        Button btnPaths = findViewById(R.id.btnOpenPaths);

        btnLibrary.setOnClickListener(v -> startActivity(new Intent(this, LibraryActivity.class)));
        btnAnnales.setOnClickListener(v -> startActivity(new Intent(this, ExamAnnalesActivity.class)));
        btnQuiz.setOnClickListener(v -> startActivity(new Intent(this, QuizActivity.class)));
        btnFavorites.setOnClickListener(v -> startActivity(new Intent(this, FavoritesActivity.class)));
        btnHistory.setOnClickListener(v -> startActivity(new Intent(this, LearningHistoryActivity.class)));
        if (btnPaths != null) {
            btnPaths.setOnClickListener(v -> startActivity(new Intent(this, LearningPathActivity.class)));
        }

        viewModel.getProgressLiveData().observe(this, progress -> {
            if (progress != null) {
                tvDocsRead.setText(String.valueOf(progress.getDocumentsReadCount()));
                tvCoursesDown.setText(String.valueOf(progress.getCoursesDownloadedCount()));
                tvStudyTime.setText(getString(R.string.format_hours, progress.getStudyTimeMinutes() / 60));
                tvQuizzesPassed.setText(String.valueOf(progress.getQuizzesPassedCount()));

                if (tvUserLevel != null) tvUserLevel.setText("Niveau " + progress.getUserLevel());
                if (tvXpProgress != null) tvXpProgress.setText(progress.getCurrentXp() + " / " + progress.getMaxXp() + " XP");
                if (progressBarXp != null) {
                    progressBarXp.setMax(progress.getMaxXp());
                    progressBarXp.setProgress(progress.getCurrentXp());
                }
            }
        });

        viewModel.loadStudentProgress(sessionManager.getUserId());
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }
}
