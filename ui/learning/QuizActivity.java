package td.teladoum.baobab.ui.learning;

import android.os.Bundle;
import android.os.CountDownTimer;
import android.widget.Button;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.lifecycle.ViewModelProvider;

import java.util.List;

import es.dmoral.toasty.Toasty;
import td.teladoum.baobab.R;
import td.teladoum.baobab.data.model.QuizQuestion;
import td.teladoum.baobab.helpers.GeminiHelper;

/**
 * Activité des Quiz de révision interactifs (Chronométrés, par matière, IA).
 */
public class QuizActivity extends AppCompatActivity {

    private LearningViewModel viewModel;
    private TextView tvQuestion, tvQuizScore, tvTimer;
    private RadioGroup radioGroupOptions;
    private RadioButton rbOpt1, rbOpt2, rbOpt3, rbOpt4;
    private Button btnNextQuestion, btnAiQuiz;

    private List<QuizQuestion> questionList;
    private int currentIndex = 0;
    private int score = 0;
    private CountDownTimer countDownTimer;
    private static final long TIME_PER_QUESTION_MS = 30000; // 30 secondes par question

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_quiz);

        td.teladoum.baobab.utils.WindowUtils.setupEdgeToEdge(this);

        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (controller != null) {
            controller.setAppearanceLightStatusBars(true);
            controller.setAppearanceLightNavigationBars(true);
        }

        Toolbar toolbar = findViewById(R.id.toolbarQuiz);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle(R.string.title_quiz_revision);
        }

        viewModel = new ViewModelProvider(this).get(LearningViewModel.class);

        tvQuestion = findViewById(R.id.tvQuizQuestion);
        tvQuizScore = findViewById(R.id.tvQuizScore);
        tvTimer = findViewById(R.id.tvTimer);
        radioGroupOptions = findViewById(R.id.radioGroupOptions);
        rbOpt1 = findViewById(R.id.rbOption1);
        rbOpt2 = findViewById(R.id.rbOption2);
        rbOpt3 = findViewById(R.id.rbOption3);
        rbOpt4 = findViewById(R.id.rbOption4);
        btnNextQuestion = findViewById(R.id.btnNextQuestion);
        btnAiQuiz = findViewById(R.id.btnAiQuiz);

        if (btnAiQuiz != null) {
            btnAiQuiz.setOnClickListener(v -> showAiQuizDialog());
        }

        viewModel.getQuizLiveData().observe(this, questions -> {
            if (questions != null && !questions.isEmpty()) {
                questionList = questions;
                currentIndex = 0;
                score = 0;
                showQuestion(currentIndex);
            }
        });

        btnNextQuestion.setOnClickListener(v -> handleAnswerSubmission());

        viewModel.loadQuizzes("TOUT");
    }

    private void showQuestion(int index) {
        if (questionList == null || index >= questionList.size()) return;

        if (countDownTimer != null) {
            countDownTimer.cancel();
        }

        QuizQuestion q = questionList.get(index);
        tvQuestion.setText(getString(R.string.quiz_question_format, index + 1, questionList.size(), q.getQuestion()));
        List<String> options = q.getOptions();
        if (options.size() > 0) rbOpt1.setText(options.get(0));
        if (options.size() > 1) rbOpt2.setText(options.get(1));
        if (options.size() > 2) rbOpt3.setText(options.get(2));
        if (options.size() > 3) rbOpt4.setText(options.get(3));
        radioGroupOptions.clearCheck();
        tvQuizScore.setText(getString(R.string.quiz_score_format, score));

        // Démarrer le chronomètre par question (Chronométré - Priorité 4)
        countDownTimer = new CountDownTimer(TIME_PER_QUESTION_MS, 1000) {
            @Override
            public void onTick(long millisUntilFinished) {
                if (tvTimer != null) {
                    tvTimer.setText("⏱ Temps restant : " + (millisUntilFinished / 1000) + "s");
                }
            }

            @Override
            public void onFinish() {
                Toasty.warning(QuizActivity.this, "Temps écoulé pour cette question !", Toast.LENGTH_SHORT).show();
                moveToNextQuestion();
            }
        }.start();
    }

    private void handleAnswerSubmission() {
        int selectedId = radioGroupOptions.getCheckedRadioButtonId();
        if (selectedId == -1) {
            Toast.makeText(this, R.string.toast_select_answer, Toast.LENGTH_SHORT).show();
            return;
        }

        if (countDownTimer != null) {
            countDownTimer.cancel();
        }

        int selectedOptionIndex = -1;
        if (selectedId == R.id.rbOption1) selectedOptionIndex = 0;
        else if (selectedId == R.id.rbOption2) selectedOptionIndex = 1;
        else if (selectedId == R.id.rbOption3) selectedOptionIndex = 2;
        else if (selectedId == R.id.rbOption4) selectedOptionIndex = 3;

        QuizQuestion current = questionList.get(currentIndex);
        if (selectedOptionIndex == current.getCorrectOptionIndex()) {
            score++;
            Toast.makeText(this, R.string.toast_correct_answer, Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(this, getString(R.string.toast_wrong_answer_format, current.getExplanation()), Toast.LENGTH_LONG).show();
        }

        moveToNextQuestion();
    }

    private void moveToNextQuestion() {
        currentIndex++;
        if (currentIndex < questionList.size()) {
            showQuestion(currentIndex);
        } else {
            if (countDownTimer != null) countDownTimer.cancel();
            tvQuestion.setText(getString(R.string.quiz_finished_score_format, score, questionList.size()));
            radioGroupOptions.setVisibility(android.view.View.GONE);
            btnNextQuestion.setEnabled(false);
            if (tvTimer != null) tvTimer.setText("Quiz terminé 🎉");
        }
    }

    private void showAiQuizDialog() {
        android.widget.EditText etInput = new android.widget.EditText(this);
        etInput.setHint(R.string.quiz_ai_dialog_hint);
        etInput.setPadding(32, 24, 32, 24);

        new AlertDialog.Builder(this)
                .setTitle(R.string.generate_ai_quiz)
                .setView(etInput)
                .setPositiveButton(R.string.quiz_btn_generate, (dialog, which) -> {
                    String topic = etInput.getText().toString().trim();
                    if (topic.isEmpty()) {
                        Toasty.warning(this, R.string.quiz_toast_topic_required, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    Toasty.info(this, R.string.quiz_toast_generating, Toast.LENGTH_SHORT).show();
                    GeminiHelper.generateQuizFromPdf(this, topic, new GeminiHelper.AiCallback() {
                        @Override
                        public void onSuccess(String result) {
                            new AlertDialog.Builder(QuizActivity.this)
                                    .setTitle(R.string.quiz_dialog_title_generated)
                                    .setMessage(result)
                                    .setPositiveButton(android.R.string.ok, null)
                                    .show();
                        }

                        @Override
                        public void onError(String error) {
                            Toasty.error(QuizActivity.this, getString(R.string.quiz_toast_error_format, error), Toast.LENGTH_SHORT).show();
                        }
                    });
                })
                .setNegativeButton("Annuler", null)
                .show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (countDownTimer != null) {
            countDownTimer.cancel();
        }
    }

    @Override
    public boolean onSupportNavigateUp() {
        if (countDownTimer != null) countDownTimer.cancel();
        finish();
        return true;
    }
}
