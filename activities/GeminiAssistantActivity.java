package td.teladoum.baobab.activities;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Bundle;
import android.view.MenuItem;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import es.dmoral.toasty.Toasty;
import td.teladoum.baobab.R;
import td.teladoum.baobab.helpers.GeminiHelper;

/**
 * Activité Hub de l'Assistant IA Google Gemini.
 * Permet de générer des textes d'annonces de vente, des publications attrayantes ou des messages.
 */
public class GeminiAssistantActivity extends AppCompatActivity {

    private EditText etAiPrompt;
    private ProgressBar progressLoading;
    private View cardResult;
    private TextView tvAiResult;

    /**
     * Point d'entrée de l'assistant IA Gemini : initialisation des vues et configuration
     * du bouton de génération de contenu.
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        //   androidx.activity.EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_gemini_assistant);

        td.teladoum.baobab.utils.WindowUtils.setupEdgeToEdge(this);

        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (controller != null) {
            // true = icônes sombres (pour fond clair), false = icônes blanches (pour fond sombre)
            controller.setAppearanceLightStatusBars(true);
            controller.setAppearanceLightNavigationBars(true);
        }

        Toolbar toolbar = findViewById(R.id.toolbarGeminiAssistant);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setDisplayShowHomeEnabled(true);
        }

        etAiPrompt = findViewById(R.id.etAiPrompt);
        progressLoading = findViewById(R.id.progressAiLoading);
        cardResult = findViewById(R.id.cardResult);
        tvAiResult = findViewById(R.id.tvAiResult);

        Button btnQuickSale = findViewById(R.id.btnQuickSale);
        Button btnQuickPost = findViewById(R.id.btnQuickPost);
        Button btnQuickService = findViewById(R.id.btnQuickService);

        if (btnQuickSale != null) {
            btnQuickSale.setOnClickListener(v -> etAiPrompt.setText(getString(R.string.gemini_prompt_sale)));
        }
        if (btnQuickPost != null) {
            btnQuickPost.setOnClickListener(v -> etAiPrompt.setText(getString(R.string.gemini_prompt_post)));
        }
        if (btnQuickService != null) {
            btnQuickService.setOnClickListener(v -> etAiPrompt.setText(getString(R.string.gemini_prompt_service)));
        }

        Button btnGenerate = findViewById(R.id.btnGenerateAi);
        if (btnGenerate != null) {
            btnGenerate.setOnClickListener(v -> generateAiContent());
        }

        Button btnCopy = findViewById(R.id.btnCopyResult);
        if (btnCopy != null) {
            btnCopy.setOnClickListener(v -> copyResultToClipboard());
        }

        String initialPrompt = getIntent().getStringExtra("initial_prompt");
        if (initialPrompt != null && !initialPrompt.trim().isEmpty()) {
            etAiPrompt.setText(initialPrompt);
            generateAiContent();
        }
    }

    /**
     * Envoie le prompt à l'assistant Gemini et affiche le résultat généré.
     */
    private void generateAiContent() {
        String prompt = etAiPrompt.getText().toString().trim();
        if (prompt.isEmpty()) {
            Toasty.warning(this, getString(R.string.toast_enter_prompt), Toasty.LENGTH_SHORT).show();
            return;
        }

        if (progressLoading != null) progressLoading.setVisibility(View.VISIBLE);
        if (cardResult != null) cardResult.setVisibility(View.GONE);

        GeminiHelper.generateWritingAssistant(this, prompt, new GeminiHelper.AiCallback() {
            @Override
            public void onSuccess(String result) {
                if (progressLoading != null) progressLoading.setVisibility(View.GONE);
                if (cardResult != null) cardResult.setVisibility(View.VISIBLE);
                if (tvAiResult != null) tvAiResult.setText(result);
            }

            @Override
            public void onError(String error) {
                if (progressLoading != null) progressLoading.setVisibility(View.GONE);
                Toasty.error(GeminiAssistantActivity.this, getString(R.string.toast_ai_error, error), Toasty.LENGTH_SHORT).show();
            }
        });
    }

    /**
     * Copie le texte généré par l'IA dans le presse-papiers du système.
     */
    private void copyResultToClipboard() {
        String text = tvAiResult != null ? tvAiResult.getText().toString() : "";
        if (text.isEmpty()) return;

        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        ClipData clip = ClipData.newPlainText(getString(R.string.clipboard_label_gemini), text);
        if (clipboard != null) {
            clipboard.setPrimaryClip(clip);
            Toasty.success(this, getString(R.string.toast_text_copied), Toasty.LENGTH_SHORT).show();
        }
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
