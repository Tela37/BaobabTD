package td.teladoum.baobab.ui.learning;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.tabs.TabLayout;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import es.dmoral.toasty.Toasty;
import td.teladoum.baobab.R;
import td.teladoum.baobab.adapters.LivreAdapter;
import td.teladoum.baobab.adapters.StudyQuestionAdapter;
import td.teladoum.baobab.data.model.Livre;
import td.teladoum.baobab.data.repository.LearningRepository;
import td.teladoum.baobab.data.repository.RepositoryCallback;
import td.teladoum.baobab.models.StudyQuestion;
import td.teladoum.baobab.models.User;
import td.teladoum.baobab.repositories.StudyHelpRepository;
import td.teladoum.baobab.repositories.UserRepository;
import td.teladoum.baobab.utils.ImageUtils;
import td.teladoum.baobab.utils.SessionManager;

/**
 * Activité de la Bibliothèque Numérique (Par Niveaux et Matières) avec module d'entraide scolaire (Q&A).
 */
public class LibraryActivity extends AppCompatActivity {

    private LearningViewModel viewModel;
    private Spinner spinnerNiveau, spinnerMatiere;
    private RecyclerView rvLivres, rvStudyQuestions;
    private View layoutBooksTab, layoutStudyTab;
    private FloatingActionButton fabAskQuestion;

    private StudyHelpRepository studyHelpRepository;
    private SessionManager sessionManager;
    private UserRepository userRepository;

    private StudyQuestionAdapter studyAdapter;
    private final List<StudyQuestion> studyQuestionList = new ArrayList<>();

    private LivreAdapter livreAdapter;
    private final List<Livre> livreList = new ArrayList<>();

    private String savedFilePath;
    private TextView tvAttachedFileName;

    private final ActivityResultLauncher<Intent> directGalleryLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    Uri uri = result.getData().getData();
                    if (uri != null) {
                        savedFilePath = ImageUtils.saveImageToInternalStorage(this, uri);
                        if (savedFilePath == null) savedFilePath = uri.toString();
                        if (tvAttachedFileName != null) {
                            tvAttachedFileName.setText(getString(R.string.attached_file_format, uri.getLastPathSegment()));
                            tvAttachedFileName.setVisibility(View.VISIBLE);
                        }
                        Toasty.success(this, getString(R.string.toast_file_attached_success), Toasty.LENGTH_SHORT).show();
                    }
                }
            });

    private final ActivityResultLauncher<String[]> filePickerLauncherForPdf =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) {
                    try {
                        getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    } catch (Exception e) {
                        Log.e("LibraryActivity", "Erreur takePersistableUriPermission", e);
                    }

                    String thumbnailPath = ImageUtils.savePdfThumbnailToInternalStorage(this, uri);
                    int pageCount = ImageUtils.getPdfPageCount(this, uri);
                    String fileSize = ImageUtils.getPdfFileSizeString(this, uri);

                    String title = uri.getLastPathSegment() != null ? uri.getLastPathSegment() : "Document PDF";
                    String bookId = "book_" + System.currentTimeMillis();
                    Livre newLivre = new Livre(bookId, title, "Utilisateur", "Lycée", "Divers", "LIVRE", uri.toString(), "https://images.unsplash.com/photo-1543002588-bfa74002ed7e", "");
                    newLivre.setPdfThumbnailUrl(thumbnailPath);
                    newLivre.setPageCount(pageCount);
                    newLivre.setFileSize(fileSize);

                    LearningRepository learningRepo = new LearningRepository(this);
                    learningRepo.addLivre(newLivre, new RepositoryCallback<Livre>() {
                        @Override
                        public void onSuccess(Livre result) {
                            Toasty.success(LibraryActivity.this, getString(R.string.toast_book_added_success), Toasty.LENGTH_SHORT).show();
                            viewModel.loadLivres("TOUT", "TOUT");
                        }

                        @Override
                        public void onError(String message, Exception exception) {
                            Toasty.error(LibraryActivity.this, message, Toasty.LENGTH_SHORT).show();
                        }
                    });

                    Intent intent = new Intent(LibraryActivity.this, PdfViewerActivity.class);
                    intent.putExtra("pdf_path", uri.toString());
                    intent.putExtra("pdf_title", title);
                    intent.putExtra("livre_id", bookId);
                    intent.putExtra("is_downloadable", true);
                    startActivity(intent);
                }
            });

    private final ActivityResultLauncher<String[]> pdfQuestionPickerLauncher =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) {
                    try {
                        getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    } catch (Exception e) {
                        Log.e("LibraryActivity", "Erreur takePersistableUriPermission", e);
                    }
                    String savedPath = ImageUtils.saveFileToInternalStorage(this, uri, "pdf");
                    if (savedPath != null) {
                        savedFilePath = savedPath;
                    } else {
                        savedFilePath = uri.toString();
                    }
                    if (tvAttachedFileName != null) {
                        tvAttachedFileName.setText(getString(R.string.attached_file_format, uri.getLastPathSegment()));
                        tvAttachedFileName.setVisibility(View.VISIBLE);
                    }
                    Toasty.success(this, getString(R.string.toast_file_attached_success), Toasty.LENGTH_SHORT).show();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        td.teladoum.baobab.utils.WindowUtils.prepareWindow(this);
        setContentView(R.layout.activity_library);
        td.teladoum.baobab.utils.WindowUtils.applyToActivity(this);

        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (controller != null) {
            // true = icônes sombres (pour fond clair), false = icônes blanches (pour fond sombre)
            controller.setAppearanceLightStatusBars(true);
            controller.setAppearanceLightNavigationBars(true);
        }

        Toolbar toolbar = findViewById(R.id.toolbarLibrary);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle(R.string.menu_digital_library);
        }

        td.teladoum.baobab.helpers.BottomNavigationHelper.setupBottomNavigation(this, td.teladoum.baobab.helpers.BottomNavigationHelper.TAB_LIBRARY);

        viewModel = new ViewModelProvider(this).get(LearningViewModel.class);
        studyHelpRepository = new StudyHelpRepository(this);
        sessionManager = new SessionManager(this);
        userRepository = new UserRepository(this);

        spinnerNiveau = findViewById(R.id.spinnerNiveau);
        spinnerMatiere = findViewById(R.id.spinnerMatiere);
        rvLivres = findViewById(R.id.rvLivres);
        rvLivres.setLayoutManager(new LinearLayoutManager(this));

        androidx.swiperefreshlayout.widget.SwipeRefreshLayout swipeRefreshBooks = findViewById(R.id.swipeRefreshBooks);
        androidx.swiperefreshlayout.widget.SwipeRefreshLayout swipeRefreshStudy = findViewById(R.id.swipeRefreshStudy);

        if (swipeRefreshBooks != null) {
            swipeRefreshBooks.setOnRefreshListener(() -> {
                if (spinnerNiveau != null && spinnerMatiere != null) {
                    String niv = spinnerNiveau.getSelectedItem() != null ? spinnerNiveau.getSelectedItem().toString() : "TOUT";
                    String mat = spinnerMatiere.getSelectedItem() != null ? spinnerMatiere.getSelectedItem().toString() : "TOUT";
                    viewModel.loadLivres(niv, mat);
                }
                swipeRefreshBooks.setRefreshing(false);
            });
        }

        if (swipeRefreshStudy != null) {
            swipeRefreshStudy.setOnRefreshListener(() -> {
                if (studyHelpRepository != null) {
                    studyHelpRepository.syncQuestionsFromCloud(() -> {
                        studyQuestionList.clear();
                        studyQuestionList.addAll(studyHelpRepository.getAllQuestions());
                        EditText etSearchQuestions = findViewById(R.id.etSearchQuestions);
                        filterQuestions(etSearchQuestions != null ? etSearchQuestions.getText().toString() : "");
                        swipeRefreshStudy.setRefreshing(false);
                    });
                } else {
                    swipeRefreshStudy.setRefreshing(false);
                }
            });
        }

        layoutBooksTab = findViewById(R.id.layoutBooksTab);
        layoutStudyTab = findViewById(R.id.layoutStudyTab);
        rvStudyQuestions = findViewById(R.id.rvStudyQuestions);
        rvStudyQuestions.setLayoutManager(new LinearLayoutManager(this));
        fabAskQuestion = findViewById(R.id.fabAskQuestion);
        td.teladoum.baobab.utils.WindowUtils.makeViewMovable(fabAskQuestion);
        // Garder le bouton de question au-dessus de la navigation propre à l'application.
        View bottomNav = findViewById(R.id.layoutBottomNavContainer);
        if (fabAskQuestion != null && bottomNav != null) {
            final int originalBottomMargin =
                    ((android.view.ViewGroup.MarginLayoutParams) fabAskQuestion.getLayoutParams()).bottomMargin;
            bottomNav.addOnLayoutChangeListener((v, left, top, right, bottom,
                                                 oldLeft, oldTop, oldRight, oldBottom) -> {
                android.view.ViewGroup.MarginLayoutParams params =
                        (android.view.ViewGroup.MarginLayoutParams) fabAskQuestion.getLayoutParams();
                int desiredMargin = originalBottomMargin + v.getHeight();
                if (params.bottomMargin != desiredMargin) {
                    params.bottomMargin = desiredMargin;
                    fabAskQuestion.setLayoutParams(params);
                }
            });
            bottomNav.post(() -> {
                android.view.ViewGroup.MarginLayoutParams params =
                        (android.view.ViewGroup.MarginLayoutParams) fabAskQuestion.getLayoutParams();
                int desiredMargin = originalBottomMargin + bottomNav.getHeight();
                if (params.bottomMargin != desiredMargin) {
                    params.bottomMargin = desiredMargin;
                    fabAskQuestion.setLayoutParams(params);
                }
            });
        }

        studyQuestionList.clear();
        studyQuestionList.addAll(studyHelpRepository.getAllQuestions());

        studyAdapter = new StudyQuestionAdapter(studyHelpRepository, question -> {
            Intent intent = new Intent(LibraryActivity.this, StudyQuestionDetailActivity.class);
            intent.putExtra("question_id", question.getId());
            intent.putExtra("author_name", question.getAuthorName());
            intent.putExtra("author_avatar", question.getAuthorProfileImage());
            intent.putExtra("title", question.getTitle());
            intent.putExtra("content", question.getContent());
            intent.putExtra("category", question.getCategory());
            intent.putExtra("image_path", question.getImagePath());
            intent.putExtra("created_at", question.getCreatedAt());
            intent.putExtra("author_user_id", question.getUserId());
            intent.putExtra("likes_count", question.getLikesCount());
            intent.putExtra("liked_by_current_user", question.isLikedByCurrentUser());
            startActivity(intent);
        });
        studyAdapter.updateData(studyQuestionList);
        rvStudyQuestions.setAdapter(studyAdapter);

        TabLayout tabLibrary = findViewById(R.id.tabLibrary);
        setupTabs(tabLibrary);
        setupSpinners();

        fabAskQuestion.setOnClickListener(v -> showPublishQuestionDialog());

        Button btnAddBookAdmin = findViewById(R.id.btnAddBookAdmin);
        int userId = sessionManager.getUserId();
        User currentUser = userRepository.getUserById(userId);
        if (currentUser != null && (currentUser.isAdmin() || userRepository.isSuperAdmin(userId))) {
            if (btnAddBookAdmin != null) {
                btnAddBookAdmin.setVisibility(View.VISIBLE);
                btnAddBookAdmin.setOnClickListener(v -> showAddBookDialog());
            }
        } else {
            if (btnAddBookAdmin != null) {
                btnAddBookAdmin.setVisibility(View.GONE);
            }
        }

        livreAdapter = new LivreAdapter(livreList, new LivreAdapter.OnBookClickListener() {
            @Override
            public void onBookClick(Livre livre) {
                if (!livre.isDownloadable()) {
                    Toasty.info(LibraryActivity.this, getString(R.string.toast_document_protected), Toasty.LENGTH_LONG).show();
                }
                Intent intent = new Intent(LibraryActivity.this, PdfViewerActivity.class);
                intent.putExtra("pdf_path", livre.getUrlPdf());
                intent.putExtra("pdf_title", livre.getTitre());
                intent.putExtra("livre_id", livre.getId());
                intent.putExtra("is_downloadable", livre.isDownloadable());
                startActivity(intent);
            }

            @Override
            public void onFavoriteClick(Livre livre) {
                LearningRepository learningRepo = new LearningRepository(LibraryActivity.this);
                learningRepo.toggleFavorite(livre.getId());
                livre.setFavorite(!livre.isFavorite());
                livreAdapter.notifyDataSetChanged();
            }

            @Override
            public void onBookLongClick(Livre livre) {
                int userId = sessionManager.getUserId();
                User currentUser = userRepository.getUserById(userId);
                if (currentUser != null && (currentUser.isAdmin() || userRepository.isSuperAdmin(userId))) {
                    showEditBookDialog(livre);
                } else {
                    Toasty.info(LibraryActivity.this, getString(R.string.toast_admin_only_edit), Toasty.LENGTH_SHORT).show();
                }
            }
        });
        rvLivres.setAdapter(livreAdapter);

        viewModel.getLivresLiveData().observe(this, livres -> {
            livreList.clear();
            if (livres != null) {
                livreList.addAll(livres);
            }
            if (livreAdapter != null) {
                livreAdapter.updateData(livreList);
            }
            View cardNotice = findViewById(R.id.cardNotice);
            if (cardNotice != null) {
                cardNotice.setVisibility(livreList.isEmpty() ? View.VISIBLE : View.GONE);
            }
        });

        viewModel.loadLivres("TOUT", "TOUT");

        EditText etSearchQuestions = findViewById(R.id.etSearchQuestions);
        if (etSearchQuestions != null) {
            etSearchQuestions.addTextChangedListener(new android.text.TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    filterQuestions(s.toString());
                }

                @Override
                public void afterTextChanged(android.text.Editable s) {}
            });
        }

        studyHelpRepository.syncQuestionsFromCloud(() -> {
            List<StudyQuestion> questions = studyHelpRepository.getAllQuestions();
            studyAdapter.updateData(questions);
        });
    }

    private void setupTabs(TabLayout tabLibrary) {
        if (tabLibrary == null) return;
        tabLibrary.addTab(tabLibrary.newTab().setText(R.string.tab_books_courses));
        tabLibrary.addTab(tabLibrary.newTab().setText(R.string.tab_study_qa));

        tabLibrary.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                if (tab.getPosition() == 0) {
                    layoutBooksTab.setVisibility(View.VISIBLE);
                    layoutStudyTab.setVisibility(View.GONE);
                    fabAskQuestion.setVisibility(View.GONE);
                } else {
                    layoutBooksTab.setVisibility(View.GONE);
                    layoutStudyTab.setVisibility(View.VISIBLE);
                    fabAskQuestion.setVisibility(View.VISIBLE);
                }
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {}

            @Override
            public void onTabReselected(TabLayout.Tab tab) {}
        });
    }

    private void setupSpinners() {
        String[] niveaux = getResources().getStringArray(R.array.library_niveaux);
        String[] matieres = getResources().getStringArray(R.array.library_matieres);

        spinnerNiveau.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, niveaux));
        spinnerMatiere.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, matieres));

        android.widget.AdapterView.OnItemSelectedListener spinnerListener = new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                String niveau = spinnerNiveau.getSelectedItem() != null ? spinnerNiveau.getSelectedItem().toString() : "TOUT";
                String matiere = spinnerMatiere.getSelectedItem() != null ? spinnerMatiere.getSelectedItem().toString() : "TOUT";
                viewModel.loadLivres(niveau, matiere);
            }

            @Override
            public void onNothingSelected(android.widget.AdapterView<?> parent) {}
        };

        spinnerNiveau.setOnItemSelectedListener(spinnerListener);
        spinnerMatiere.setOnItemSelectedListener(spinnerListener);
    }

    private void showPublishQuestionDialog() {
        savedFilePath = null;

        android.widget.LinearLayout layout = new android.widget.LinearLayout(this);
        layout.setOrientation(android.widget.LinearLayout.VERTICAL);
        layout.setPadding(32, 16, 32, 16);

        EditText etTitle = new EditText(this);
        etTitle.setHint(R.string.hint_question_title);

        android.widget.MultiAutoCompleteTextView etContent = new android.widget.MultiAutoCompleteTextView(this);
        etContent.setHint(R.string.hint_question_content);
        etContent.setMinLines(3);
        etContent.setTokenizer(new android.widget.MultiAutoCompleteTextView.Tokenizer() {
            @Override
            public int findTokenStart(CharSequence text, int cursor) {
                int i = cursor;
                while (i > 0 && text.charAt(i - 1) != '@') {
                    i--;
                }
                return i;
            }

            @Override
            public int findTokenEnd(CharSequence text, int cursor) {
                while (cursor < text.length()) {
                    if (text.charAt(cursor) == ' ') {
                        return cursor;
                    }
                    cursor++;
                }
                return text.length();
            }

            @Override
            public CharSequence terminateToken(CharSequence text) {
                return text + " ";
            }
        });

        etContent.addTextChangedListener(new android.text.TextWatcher() {
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                String text = s.toString();
                int atPosition = text.lastIndexOf("@");
                if (atPosition == -1) {
                    return;
                }
                String query = text.substring(atPosition + 1);
                if (query.contains(" ")) {
                    int spaceIdx = query.indexOf(" ");
                    query = query.substring(0, spaceIdx);
                }
                if (query.length() < 1) {
                    return;
                }
                List<User> users = userRepository.searchUsers(query);
                List<td.teladoum.baobab.models.MentionUser> suggestions = new ArrayList<>();
                for (User user : users) {
                    suggestions.add(new td.teladoum.baobab.models.MentionUser(user.getId(), user.getName(), user.getProfileImage()));
                }
                td.teladoum.baobab.adapters.MentionAdapter adapter = new td.teladoum.baobab.adapters.MentionAdapter(LibraryActivity.this, suggestions);
                etContent.setAdapter(adapter);
                adapter.notifyDataSetChanged();
            }

            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void afterTextChanged(android.text.Editable s) {}
        });

        Spinner spinnerCat = new Spinner(this);
        String[] categories = getResources().getStringArray(R.array.library_categories);
        ArrayAdapter<String> catAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, categories);
        spinnerCat.setAdapter(catAdapter);

        Button btnAttach = new Button(this);
        btnAttach.setText(R.string.btn_attach_media);
        btnAttach.setBackgroundTintList(android.content.res.ColorStateList.valueOf(androidx.core.content.ContextCompat.getColor(this, R.color.colorPrimary)));
        btnAttach.setTextColor(android.graphics.Color.WHITE);
        btnAttach.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_PICK);
            intent.setDataAndType(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/*");
            directGalleryLauncher.launch(intent);
        });

        Button btnAttachPdf = new Button(this);
        btnAttachPdf.setText("📄 Joindre un fichier PDF");
        btnAttachPdf.setBackgroundTintList(android.content.res.ColorStateList.valueOf(androidx.core.content.ContextCompat.getColor(this, R.color.colorPrimary)));
        btnAttachPdf.setTextColor(android.graphics.Color.WHITE);
        android.widget.LinearLayout.LayoutParams pdfParams = new android.widget.LinearLayout.LayoutParams(
                android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                android.widget.LinearLayout.LayoutParams.WRAP_CONTENT
        );
        pdfParams.setMargins(0, 12, 0, 0);
        btnAttachPdf.setLayoutParams(pdfParams);
        btnAttachPdf.setOnClickListener(v -> {
            pdfQuestionPickerLauncher.launch(new String[]{"application/pdf"});
        });

        tvAttachedFileName = new TextView(this);
        tvAttachedFileName.setText(R.string.no_file_attached);
        tvAttachedFileName.setTextColor(androidx.core.content.ContextCompat.getColor(this, R.color.grey));
        tvAttachedFileName.setVisibility(View.GONE);

        android.widget.ProgressBar progressBar = new android.widget.ProgressBar(this);
        progressBar.setIndeterminate(true);
        progressBar.setVisibility(View.GONE);

        layout.addView(etTitle);
        layout.addView(etContent);
        layout.addView(spinnerCat);
        layout.addView(btnAttach);
        layout.addView(btnAttachPdf);
        layout.addView(tvAttachedFileName);
        layout.addView(progressBar);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.dialog_title_ask_question)
                .setView(layout)
                .setPositiveButton(R.string.publish, null)
                .setNegativeButton(R.string.cancel, null)
                .create();

        dialog.show();

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String title = etTitle.getText().toString().trim();
            String content = etContent.getText().toString().trim();
            String category = spinnerCat.getSelectedItem() != null ? spinnerCat.getSelectedItem().toString() : "Mathématiques";

            if (title.isEmpty() || content.isEmpty()) {
                Toasty.warning(this, getString(R.string.toast_fill_title_and_description), Toasty.LENGTH_SHORT).show();
                return;
            }

            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setVisibility(View.GONE);
            if (progressBar != null) progressBar.setVisibility(View.VISIBLE);

            boolean isOnline = td.teladoum.baobab.utils.NetworkUtils.isNetworkAvailable(this);

            int userId = sessionManager.getUserId();
            User currentUser = userRepository.getUserById(userId);
            String name = (currentUser != null && currentUser.getName() != null) ? currentUser.getName() : sessionManager.getName();
            String avatar = (currentUser != null && currentUser.getProfileImage() != null) ? currentUser.getProfileImage() : sessionManager.getProfileImage();

            java.util.regex.Pattern pattern = java.util.regex.Pattern.compile("(?<!\\w)@([\\p{L}0-9_\\- .]+)");
            java.util.regex.Matcher matcher = pattern.matcher(content);
            List<Integer> mentionedUsers = new ArrayList<>();
            while (matcher.find()) {
                String username = matcher.group(1).trim();
                User mentionedUser = userRepository.getUserByUsername(username);
                if (mentionedUser != null && mentionedUser.getId() != userId) {
                    if (!mentionedUsers.contains(mentionedUser.getId())) {
                        mentionedUsers.add(mentionedUser.getId());
                    }
                }
            }

            studyHelpRepository.publishQuestion(userId, name, avatar, title, content, category, savedFilePath, () -> {
                td.teladoum.baobab.repositories.NotificationRepository notifRepo = new td.teladoum.baobab.repositories.NotificationRepository(LibraryActivity.this);
                for (Integer recipientId : mentionedUsers) {
                    notifRepo.addNotification(recipientId, userId, "COMMENT_MENTION", "STUDY", 0, name + " vous a mentionné dans une question");
                }

                if (isOnline) {
                    Toasty.success(LibraryActivity.this, getString(R.string.toast_question_published_success), Toasty.LENGTH_SHORT).show();
                } else {
                    Toasty.info(LibraryActivity.this, getString(R.string.toast_offline_question_saved), Toasty.LENGTH_LONG).show();
                }
                dialog.dismiss();
                studyHelpRepository.syncQuestionsFromCloud(() -> studyAdapter.updateData(studyHelpRepository.getAllQuestions()));
            }, () -> {
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setVisibility(View.VISIBLE);
                if (progressBar != null) progressBar.setVisibility(View.GONE);
                Toasty.error(LibraryActivity.this, getString(R.string.toast_publication_error), Toasty.LENGTH_SHORT).show();
            });
        });
    }

    @Override
    public boolean onCreateOptionsMenu(android.view.Menu menu) {
        menu.add(0, 1001, 0, R.string.menu_ai_exercise_assistant);
        menu.add(0, 1002, 1, R.string.menu_open_pdf);

        int userId = sessionManager.getUserId();
        User currentUser = userRepository.getUserById(userId);
        if (currentUser != null && (currentUser.isAdmin() || userRepository.isSuperAdmin(userId))) {
            menu.add(0, 1003, 2, R.string.menu_add_book_admin);
        }
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull android.view.MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        } else if (item.getItemId() == 1001) {
            td.teladoum.baobab.helpers.GeminiHelper.showExerciseSolverDialog(this);
            return true;
        } else if (item.getItemId() == 1002) {
            filePickerLauncherForPdf.launch(new String[]{"application/pdf"});
            return true;
        } else if (item.getItemId() == 1003) {
            showAddBookDialog();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void showAddBookDialog() {
        android.widget.LinearLayout layout = new android.widget.LinearLayout(this);
        layout.setOrientation(android.widget.LinearLayout.VERTICAL);
        layout.setPadding(32, 16, 32, 16);

        EditText etTitle = new EditText(this);
        etTitle.setHint(R.string.hint_book_title);

        EditText etAuthor = new EditText(this);
        etAuthor.setHint(R.string.hint_book_author);

        Spinner spinnerNiveauBook = new Spinner(this);
        String[] niveaux = getResources().getStringArray(R.array.library_book_niveaux);
        spinnerNiveauBook.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, niveaux));

        Spinner spinnerMatiereBook = new Spinner(this);
        String[] matieres = getResources().getStringArray(R.array.library_categories);
        spinnerMatiereBook.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, matieres));

        Spinner spinnerTypeBook = new Spinner(this);
        String[] types = getResources().getStringArray(R.array.library_book_types);
        spinnerTypeBook.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, types));

        EditText etUrlPdf = new EditText(this);
        etUrlPdf.setHint(R.string.hint_pdf_url);

        EditText etCouverture = new EditText(this);
        etCouverture.setHint(R.string.hint_cover_url);

        android.widget.CheckBox cbDownloadable = new android.widget.CheckBox(this);
        cbDownloadable.setText(R.string.label_document_downloadable);
        cbDownloadable.setChecked(true);

        layout.addView(etTitle);
        layout.addView(etAuthor);
        layout.addView(spinnerNiveauBook);
        layout.addView(spinnerMatiereBook);
        layout.addView(spinnerTypeBook);
        layout.addView(etUrlPdf);
        layout.addView(etCouverture);
        layout.addView(cbDownloadable);

        new AlertDialog.Builder(this)
                .setTitle(R.string.dialog_title_add_book)
                .setView(layout)
                .setPositiveButton(R.string.add, (dialog, which) -> {
                    String title = etTitle.getText().toString().trim();
                    String author = etAuthor.getText().toString().trim();
                    String niveau = spinnerNiveauBook.getSelectedItem() != null ? spinnerNiveauBook.getSelectedItem().toString() : "Lycée";
                    String matiere = spinnerMatiereBook.getSelectedItem() != null ? spinnerMatiereBook.getSelectedItem().toString() : "Mathématiques";
                    String type = spinnerTypeBook.getSelectedItem() != null ? spinnerTypeBook.getSelectedItem().toString() : "LIVRE";
                    String urlPdf = etUrlPdf.getText().toString().trim();
                    String couverture = etCouverture.getText().toString().trim();
                    boolean isDownloadable = cbDownloadable.isChecked();

                    if (title.isEmpty() || urlPdf.isEmpty()) {
                        Toasty.warning(this, getString(R.string.toast_fill_title_and_pdf_url), Toasty.LENGTH_SHORT).show();
                        return;
                    }

                    String bookId = "book_" + System.currentTimeMillis();
                    if (couverture.isEmpty()) {
                        couverture = "https://images.unsplash.com/photo-1543002588-bfa74002ed7e";
                    }

                    Livre newLivre = new Livre(bookId, title, author.isEmpty() ? "Administration" : author, niveau, matiere, type, urlPdf, couverture, "");
                    newLivre.setDownloadable(isDownloadable);
                    LearningRepository learningRepo = new LearningRepository(this);
                    learningRepo.addLivre(newLivre, new RepositoryCallback<Livre>() {
                        @Override
                        public void onSuccess(Livre result) {
                            Toasty.success(LibraryActivity.this, getString(R.string.toast_book_added_success), Toasty.LENGTH_SHORT).show();
                            viewModel.loadLivres("TOUT", "TOUT");
                        }

                        @Override
                        public void onError(String message, Exception exception) {
                            Toasty.error(LibraryActivity.this, message, Toasty.LENGTH_SHORT).show();
                        }
                    });
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void showEditBookDialog(Livre livre) {
        android.widget.LinearLayout layout = new android.widget.LinearLayout(this);
        layout.setOrientation(android.widget.LinearLayout.VERTICAL);
        layout.setPadding(32, 16, 32, 16);

        EditText etTitle = new EditText(this);
        etTitle.setHint(R.string.hint_book_title);
        etTitle.setText(livre.getTitre());

        EditText etAuthor = new EditText(this);
        etAuthor.setHint(R.string.hint_book_author);
        etAuthor.setText(livre.getAuteur());

        android.widget.CheckBox cbDownloadable = new android.widget.CheckBox(this);
        cbDownloadable.setText(R.string.label_document_downloadable);
        cbDownloadable.setChecked(livre.isDownloadable());

        layout.addView(etTitle);
        layout.addView(etAuthor);
        layout.addView(cbDownloadable);

        new AlertDialog.Builder(this)
                .setTitle(R.string.dialog_title_edit_document)
                .setView(layout)
                .setPositiveButton(R.string.btn_save, (dialog, which) -> {
                    String title = etTitle.getText().toString().trim();
                    String author = etAuthor.getText().toString().trim();
                    boolean isDownloadable = cbDownloadable.isChecked();

                    if (title.isEmpty()) {
                        Toasty.warning(this, getString(R.string.toast_title_cannot_be_empty), Toasty.LENGTH_SHORT).show();
                        return;
                    }

                    livre.setTitre(title);
                    if (!author.isEmpty()) {
                        livre.setAuteur(author);
                    }
                    livre.setDownloadable(isDownloadable);

                    LearningRepository learningRepo = new LearningRepository(this);
                    learningRepo.updateLivre(livre, new RepositoryCallback<Livre>() {
                        @Override
                        public void onSuccess(Livre result) {
                            Toasty.success(LibraryActivity.this, getString(R.string.toast_document_updated_format, isDownloadable ? getString(R.string.yes) : getString(R.string.no)), Toasty.LENGTH_SHORT).show();
                            viewModel.loadLivres("TOUT", "TOUT");
                        }

                        @Override
                        public void onError(String message, Exception exception) {
                            Toasty.error(LibraryActivity.this, message, Toasty.LENGTH_SHORT).show();
                        }
                    });
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void filterQuestions(String query) {
        List<StudyQuestion> all = studyHelpRepository.getAllQuestions();
        if (query == null || query.trim().isEmpty()) {
            studyAdapter.updateData(all);
            return;
        }
        String lower = query.toLowerCase().trim();
        List<StudyQuestion> filtered = new ArrayList<>();
        for (StudyQuestion q : all) {
            if ((q.getTitle() != null && q.getTitle().toLowerCase().contains(lower)) ||
                    (q.getContent() != null && q.getContent().toLowerCase().contains(lower)) ||
                    (q.getCategory() != null && q.getCategory().toLowerCase().contains(lower)) ||
                    (q.getAuthorName() != null && q.getAuthorName().toLowerCase().contains(lower))) {
                filtered.add(q);
            }
        }
        studyAdapter.updateData(filtered);
    }

    private void openPdfWithWhatsAppMethod(String path, String title) {
        if (path == null || path.trim().isEmpty()) {
            Toasty.warning(this, getString(R.string.toast_invalid_pdf_document), Toasty.LENGTH_SHORT).show();
            return;
        }
        try {
            Uri uri;
            if (path.startsWith("content://") || path.startsWith("file://") || path.startsWith("http://") || path.startsWith("https://")) {
                uri = Uri.parse(path);
            } else {
                File file = new File(path);
                if (file.exists()) {
                    uri = Uri.fromFile(file);
                } else {
                    uri = Uri.parse(path);
                }
            }

            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, "application/pdf");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            intent.setClipData(android.content.ClipData.newRawUri("PDF", uri));
            try {
                grantUriPermission(getPackageName(), uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (Exception ignored) {}

            startActivity(Intent.createChooser(intent, getString(R.string.chooser_open_pdf_with)));
        } catch (Exception e) {
            Toasty.error(this, getString(R.string.toast_no_external_pdf_app), Toasty.LENGTH_SHORT).show();
        }
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }
}
