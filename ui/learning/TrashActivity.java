package td.teladoum.baobab.ui.learning;

import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

import es.dmoral.toasty.Toasty;
import td.teladoum.baobab.R;
import td.teladoum.baobab.adapters.ArchivedBookAdapter;
import td.teladoum.baobab.data.model.ArchivedBook;
import td.teladoum.baobab.data.model.Livre;
import td.teladoum.baobab.data.repository.LearningRepository;
import td.teladoum.baobab.data.repository.RepositoryCallback;

public class TrashActivity extends AppCompatActivity {

    private RecyclerView recyclerView;
    private LearningRepository repository;
    private ArchivedBookAdapter adapter;
    private final List<ArchivedBook> archivedBooks = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_trash);

        Toolbar toolbar = findViewById(R.id.toolbarTrash);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(getString(R.string.title_trash_books));
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        repository = new LearningRepository(this);
        recyclerView = findViewById(R.id.rvTrashBooks);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));

        adapter = new ArchivedBookAdapter(
                archivedBooks,
                new ArchivedBookAdapter.Listener() {
                    @Override
                    public void onRestore(ArchivedBook book) {
                        restoreBook(book);
                    }

                    @Override
                    public void onDeleteForever(ArchivedBook book) {
                        purgeBook(book);
                    }
                }
        );

        recyclerView.setAdapter(adapter);
        loadTrash();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_trash, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        } else if (item.getItemId() == R.id.action_empty_trash) {
            confirmEmptyTrash();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void loadTrash() {
        repository.getArchivedBooks(new RepositoryCallback<List<ArchivedBook>>() {
            @Override
            public void onSuccess(List<ArchivedBook> result) {
                archivedBooks.clear();
                if (result != null) {
                    archivedBooks.addAll(result);
                }
                adapter.notifyDataSetChanged();
            }

            @Override
            public void onError(String message, Exception e) {
                Toasty.error(TrashActivity.this, message != null ? message : "Erreur de chargement", Toasty.LENGTH_SHORT).show();
            }
        });
    }

    private void restoreBook(ArchivedBook archive) {
        repository.restoreBook(archive, new RepositoryCallback<Livre>() {
            @Override
            public void onSuccess(Livre livre) {
                Toasty.success(TrashActivity.this, "Livre restauré avec succès", Toasty.LENGTH_SHORT).show();
                loadTrash();
            }

            @Override
            public void onError(String message, Exception exception) {
                Toasty.error(TrashActivity.this, message != null ? message : "Erreur de restauration", Toasty.LENGTH_SHORT).show();
            }
        });
    }

    private void purgeBook(ArchivedBook archive) {
        if (archive.getLivre() == null || archive.getLivre().getId() == null) {
            Toasty.error(this, "Identifiant invalide", Toasty.LENGTH_SHORT).show();
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.dialog_title_delete_permanent))
                .setMessage(getString(R.string.msg_confirm_delete_book_permanent))
                .setPositiveButton(getString(R.string.delete), (d, w) -> {
                    repository.purgeBook(archive.getLivre().getId(), new RepositoryCallback<String>() {
                        @Override
                        public void onSuccess(String value) {
                            Toasty.success(TrashActivity.this, "Livre supprimé définitivement", Toasty.LENGTH_SHORT).show();
                            loadTrash();
                        }

                        @Override
                        public void onError(String message, Exception exception) {
                            Toasty.error(TrashActivity.this, message != null ? message : "Erreur de suppression", Toasty.LENGTH_SHORT).show();
                        }
                    });
                })
                .setNegativeButton(getString(R.string.cancel), null)
                .show();
    }

    private void confirmEmptyTrash() {
        if (archivedBooks.isEmpty()) {
            Toasty.info(this, "La corbeille est déjà vide", Toasty.LENGTH_SHORT).show();
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.dialog_title_empty_trash))
                .setMessage(getString(R.string.msg_confirm_empty_trash))
                .setPositiveButton(getString(R.string.btn_empty), (d, w) -> {
                    repository.purgeAllArchivedBooks(new RepositoryCallback<Void>() {
                        @Override
                        public void onSuccess(Void result) {
                            Toasty.success(TrashActivity.this, "Corbeille vidée", Toasty.LENGTH_SHORT).show();
                            loadTrash();
                        }

                        @Override
                        public void onError(String message, Exception exception) {
                            Toasty.error(TrashActivity.this, message != null ? message : "Erreur", Toasty.LENGTH_SHORT).show();
                        }
                    });
                })
                .setNegativeButton(getString(R.string.cancel), null)
                .show();
    }
}
