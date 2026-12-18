package td.teladoum.baobab.data.repository;

import android.content.Context;
import android.util.Log;

import androidx.annotation.NonNull;

import com.google.firebase.database.ChildEventListener;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import td.teladoum.baobab.R;
import td.teladoum.baobab.data.model.ArchivedBook;
import td.teladoum.baobab.data.model.Livre;
import td.teladoum.baobab.data.model.QuizQuestion;
import td.teladoum.baobab.data.model.StudentProgress;
import td.teladoum.baobab.firebase.FirebaseHelper;
import td.teladoum.baobab.models.User;
import td.teladoum.baobab.repositories.UserRepository;
import td.teladoum.baobab.utils.FirebaseKeyUtils;
import td.teladoum.baobab.utils.SessionManager;

/**
 * Repository pour "Baobab Learning" (Bibliothèque numérique, Annales, Favoris, Quiz, Progression).
 * Architecture Source de Vérité Firebase + ChildEventListener + Corbeille / Archive.
 */
public class LearningRepository {

    private static final String TAG = "LearningRepository";
    private static final Map<String, Livre> livreCache = new ConcurrentHashMap<>();
    private static boolean initialized = false;
    private final Context context;

    private DatabaseReference livresRef;
    private ChildEventListener livresListener;
    private boolean syncStarted = false;

    public interface OnLivreSyncListener {
        void onBookAdded(Livre livre);
        void onBookUpdated(Livre livre);
        void onBookDeleted(String livreId);
    }

    public interface SyncCallback {
        void onSuccess(List<Livre> livres);
        void onFailure(Exception e);
    }

    public interface OnFavoriteToggleListener {
        void onResult(boolean success, boolean newFavoriteState);
    }

    public static class DeleteBookResult {
        private final String bookId;
        private final int operationsCount;

        public DeleteBookResult(String bookId, int operationsCount) {
            this.bookId = bookId;
            this.operationsCount = operationsCount;
        }

        public String getBookId() {
            return bookId;
        }

        public int getOperationsCount() {
            return operationsCount;
        }
    }

    public LearningRepository(Context context) {
        this.context = context != null ? context.getApplicationContext() : null;
        if (!initialized) {
            preloadSampleData();
            initialized = true;
        }
    }

    private void preloadSampleData() {
        if (livreCache.isEmpty() && context != null) {
            String defaultPdf = "https://www.w3.org/WAI/ER/tests/xhtml/testfiles/resources/pdf/dummy.pdf";
            livreCache.put("livre_1", new Livre("livre_1", context.getString(R.string.learning_book_1_title), context.getString(R.string.learning_book_1_author), context.getString(R.string.learning_book_1_level), context.getString(R.string.learning_book_1_subject), context.getString(R.string.learning_book_1_type), defaultPdf, "https://images.unsplash.com/photo-1543002588-bfa74002ed7e", ""));
            livreCache.put("livre_2", new Livre("livre_2", context.getString(R.string.learning_book_2_title), context.getString(R.string.learning_book_2_author), context.getString(R.string.learning_book_2_level), context.getString(R.string.learning_book_2_subject), context.getString(R.string.learning_book_2_type), defaultPdf, "https://images.unsplash.com/photo-1497633762265-9d179a990aa6", ""));
            livreCache.put("livre_3", new Livre("livre_3", context.getString(R.string.learning_book_3_title), context.getString(R.string.learning_book_3_author), context.getString(R.string.learning_book_3_level), context.getString(R.string.learning_book_3_subject), context.getString(R.string.learning_book_3_type), defaultPdf, "https://images.unsplash.com/photo-1532012197267-da84d127e765", ""));
            livreCache.put("livre_4", new Livre("livre_4", context.getString(R.string.learning_book_4_title), context.getString(R.string.learning_book_4_author), context.getString(R.string.learning_book_4_level), context.getString(R.string.learning_book_4_subject), context.getString(R.string.learning_book_4_type), defaultPdf, "https://images.unsplash.com/photo-1507842217343-583bb7270b66", ""));
            livreCache.put("livre_5", new Livre("livre_5", context.getString(R.string.learning_book_5_title), context.getString(R.string.learning_book_5_author), context.getString(R.string.learning_book_5_level), context.getString(R.string.learning_book_5_subject), context.getString(R.string.learning_book_5_type), defaultPdf, "https://images.unsplash.com/photo-1457369804613-52c61a468e7d", ""));
        }
    }

    public synchronized void startRealtimeSync(OnLivreSyncListener listener) {
        if (syncStarted) {
            return;
        }
        syncStarted = true;

        try {
            livresRef = FirebaseHelper.getInstance()
                    .getRealtimeDb()
                    .getReference("livres");

            livresListener = new ChildEventListener() {
                @Override
                public void onChildAdded(@NonNull DataSnapshot snapshot, String previousChildName) {
                    Livre livre = snapshot.getValue(Livre.class);
                    if (livre != null && livre.getId() != null) {
                        Livre existing = livreCache.get(livre.getId());
                        if (existing != null) {
                            livre.setFavorite(existing.isFavorite());
                        }
                        livreCache.put(livre.getId(), livre);
                        if (listener != null) {
                            listener.onBookAdded(livre);
                        }
                    }
                }

                @Override
                public void onChildChanged(@NonNull DataSnapshot snapshot, String previousChildName) {
                    Livre livre = snapshot.getValue(Livre.class);
                    if (livre != null && livre.getId() != null) {
                        Livre existing = livreCache.get(livre.getId());
                        if (existing != null) {
                            livre.setFavorite(existing.isFavorite());
                        }
                        livreCache.put(livre.getId(), livre);
                        if (listener != null) {
                            listener.onBookUpdated(livre);
                        }
                    }
                }

                @Override
                public void onChildRemoved(@NonNull DataSnapshot snapshot) {
                    Livre livre = snapshot.getValue(Livre.class);
                    if (livre != null && livre.getId() != null) {
                        livreCache.remove(livre.getId());
                        if (listener != null) {
                            listener.onBookDeleted(livre.getId());
                        }
                    }
                }

                @Override
                public void onChildMoved(@NonNull DataSnapshot snapshot, String previousChildName) {}

                @Override
                public void onCancelled(@NonNull DatabaseError error) {
                    Log.e(TAG, "Firebase Sync Error: " + error.getMessage(), error.toException());
                }
            };

            livresRef.addChildEventListener(livresListener);
        } catch (Exception e) {
            Log.e(TAG, "Exception startRealtimeSync", e);
            syncStarted = false;
        }
    }

    public synchronized void stopRealtimeSync() {
        if (!syncStarted) {
            return;
        }

        if (livresRef != null && livresListener != null) {
            livresRef.removeEventListener(livresListener);
        }

        livresListener = null;
        livresRef = null;
        syncStarted = false;
    }

    public void syncLivres(SyncCallback callback) {
        try {
            FirebaseHelper.getInstance()
                    .getRealtimeDb()
                    .getReference("livres")
                    .get()
                    .addOnSuccessListener(snapshot -> {
                        livreCache.clear();
                        for (DataSnapshot child : snapshot.getChildren()) {
                            Livre livre = child.getValue(Livre.class);
                            if (livre != null && livre.getId() != null) {
                                livreCache.put(livre.getId(), livre);
                            }
                        }
                        if (callback != null) {
                            callback.onSuccess(getAllLivres());
                        }
                    })
                    .addOnFailureListener(e -> {
                        Log.e(TAG, "Erreur syncLivres", e);
                        if (callback != null) {
                            callback.onFailure(e);
                        }
                    });
        } catch (Exception e) {
            Log.e(TAG, "Exception syncLivres", e);
            if (callback != null) {
                callback.onFailure(e);
            }
        }
    }

    private boolean isCurrentUserAdmin() {
        if (context == null) return false;
        try {
            SessionManager sm = new SessionManager(context);
            UserRepository ur = new UserRepository(context);
            int userId = sm.getUserId();
            User user = ur.getUserById(userId);
            return user != null && (user.isAdmin() || ur.isSuperAdmin(userId));
        } catch (Exception e) {
            Log.e(TAG, "Erreur vérification admin", e);
            return false;
        }
    }

    public List<Livre> getAllLivres() {
        return new ArrayList<>(livreCache.values());
    }

    public List<Livre> getLivres(String niveau, String matiere) {
        List<Livre> result = new ArrayList<>();
        boolean isNiveauAll = (niveau == null || niveau.equalsIgnoreCase("TOUT"));
        boolean isMatiereAll = (matiere == null || matiere.equalsIgnoreCase("TOUT"));

        for (Livre l : livreCache.values()) {
            boolean matchNiveau = isNiveauAll || niveau.equalsIgnoreCase(l.getNiveau());
            boolean matchMatiere = isMatiereAll || matiere.equalsIgnoreCase(l.getMatiere());
            if (matchNiveau && matchMatiere) {
                result.add(l);
            }
        }
        return result;
    }

    public List<Livre> getLivresByNiveau(String niveau) {
        return getLivres(niveau, "TOUT");
    }

    public List<Livre> getLivresByMatiere(String matiere) {
        return getLivres("TOUT", matiere);
    }

    public List<Livre> getFavoriteLivres() {
        List<Livre> result = new ArrayList<>();
        for (Livre l : livreCache.values()) {
            if (l.isFavorite()) result.add(l);
        }
        return result;
    }

    public void toggleFavorite(String livreId) {
        toggleFavorite(livreId, null);
    }

    public void toggleFavorite(String livreId, OnFavoriteToggleListener listener) {
        Livre l = livreCache.get(livreId);
        if (l != null) {
            boolean newState = !l.isFavorite();
            l.setFavorite(newState);

            if (context != null) {
                try {
                    SessionManager sm = new SessionManager(context);
                    int userId = sm.getUserId();
                    if (userId > 0) {
                        FirebaseHelper.getInstance()
                                .getRealtimeDb()
                                .getReference("favorites")
                                .child(String.valueOf(userId))
                                .child(livreId)
                                .setValue(newState);
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Erreur persistance favori Firebase", e);
                }
            }

            if (listener != null) {
                listener.onResult(true, newState);
            }
        } else {
            if (listener != null) {
                listener.onResult(false, false);
            }
        }
    }

    private void notifyError(RepositoryCallback<?> callback, String message, Exception e) {
        if (e != null) {
            Log.e(TAG, message, e);
        } else {
            Log.e(TAG, message);
        }

        if (callback != null) {
            callback.onError(message, e);
        }
    }

    public void addLivre(Livre livre, RepositoryCallback<Livre> callback) {
        if (livre == null) {
            notifyError(callback, "Livre null", null);
            return;
        }

        if (!isCurrentUserAdmin()) {
            notifyError(callback, "Accès refusé", null);
            return;
        }

        try {
            String safeId = FirebaseKeyUtils.encodeKey(livre.getId());
            FirebaseHelper.getInstance()
                    .getRealtimeDb()
                    .getReference("livres")
                    .child(safeId)
                    .setValue(livre)
                    .addOnSuccessListener(unused -> {
                        if (callback != null) {
                            callback.onSuccess(livre);
                        }
                    })
                    .addOnFailureListener(e -> {
                        Log.e(TAG, "Erreur ajout livre", e);
                        if (callback != null) {
                            callback.onError(e.getMessage(), e);
                        }
                    });
        } catch (Exception e) {
            notifyError(callback, "Erreur interne", e);
        }
    }

    public void updateLivre(Livre livre, RepositoryCallback<Livre> callback) {
        if (livre == null) {
            notifyError(callback, "Livre introuvable", null);
            return;
        }

        if (!isCurrentUserAdmin()) {
            notifyError(callback, "Accès refusé", null);
            return;
        }

        try {
            String safeId = FirebaseKeyUtils.encodeKey(livre.getId());
            FirebaseHelper.getInstance()
                    .getRealtimeDb()
                    .getReference("livres")
                    .child(safeId)
                    .setValue(livre)
                    .addOnSuccessListener(unused -> {
                        if (callback != null) {
                            callback.onSuccess(livre);
                        }
                    })
                    .addOnFailureListener(e -> {
                        Log.e(TAG, "Erreur update", e);
                        if (callback != null) {
                            callback.onError(e.getMessage(), e);
                        }
                    });
        } catch (Exception e) {
            notifyError(callback, "Erreur interne", e);
        }
    }

    public void deleteLivre(String livreId, RepositoryCallback<DeleteBookResult> callback) {
        if (livreId == null || livreId.trim().isEmpty()) {
            notifyError(callback, "Identifiant invalide", null);
            return;
        }

        if (!isCurrentUserAdmin()) {
            notifyError(callback, "Accès refusé", null);
            return;
        }

        deleteBookFavorites(livreId)
                .addOnSuccessListener(unused -> deleteBookAtomic(livreId, callback))
                .addOnFailureListener(e -> notifyError(callback, "Impossible de nettoyer les favoris", e));
    }

    private com.google.android.gms.tasks.Task<Void> deleteBookFavorites(String livreId) {
        DatabaseReference favoritesRef = FirebaseHelper.getInstance()
                .getRealtimeDb()
                .getReference("favorites");

        com.google.android.gms.tasks.TaskCompletionSource<Void> tcs = new com.google.android.gms.tasks.TaskCompletionSource<>();
        String safeBookId = FirebaseKeyUtils.encodeKey(livreId);

        favoritesRef.get()
                .addOnSuccessListener(snapshot -> {
                    Map<String, Object> updates = new HashMap<>();
                    for (DataSnapshot user : snapshot.getChildren()) {
                        if (user.hasChild(safeBookId)) {
                            updates.put("/favorites/" + user.getKey() + "/" + safeBookId, null);
                        }
                    }

                    if (updates.isEmpty()) {
                        tcs.setResult(null);
                        return;
                    }

                    favoritesRef.getRoot()
                            .updateChildren(updates)
                            .addOnSuccessListener(unused -> tcs.setResult(null))
                            .addOnFailureListener(tcs::setException);
                })
                .addOnFailureListener(tcs::setException);

        return tcs.getTask();
    }

    private void deleteBookAtomic(String livreId, RepositoryCallback<DeleteBookResult> callback) {
        DatabaseReference root = FirebaseHelper.getInstance()
                .getRealtimeDb()
                .getReference();

        String safeBookId = FirebaseKeyUtils.encodeKey(livreId);
        Map<String, Object> updates = new HashMap<>();
        updates.put("/livres/" + safeBookId, null);
        updates.put("/book_metadata/" + safeBookId, null);
        updates.put("/search_index/" + safeBookId, null);

        root.updateChildren(updates)
                .addOnSuccessListener(unused -> {
                    livreCache.remove(livreId);
                    if (callback != null) {
                        callback.onSuccess(new DeleteBookResult(livreId, updates.size()));
                    }
                })
                .addOnFailureListener(e -> notifyError(callback, "Suppression atomique impossible", e));
    }

    // Gestion de la Corbeille / Archive
    public void moveToTrash(Livre livre, RepositoryCallback<ArchivedBook> callback) {
        if (livre == null) {
            notifyError(callback, "Livre introuvable", null);
            return;
        }

        if (!isCurrentUserAdmin()) {
            notifyError(callback, "Accès refusé", null);
            return;
        }

        String safeBookId = FirebaseKeyUtils.encodeKey(livre.getId());
        SessionManager sm = new SessionManager(context);
        ArchivedBook archivedBook = new ArchivedBook(
                livre,
                System.currentTimeMillis(),
                sm.getUserId(),
                sm.getName()
        );

        DatabaseReference root = FirebaseHelper.getInstance()
                .getRealtimeDb()
                .getReference();

        Map<String, Object> updates = new HashMap<>();
        updates.put("livres_archive/" + safeBookId, archivedBook);
        updates.put("livres/" + safeBookId, null);

        root.updateChildren(updates)
                .addOnSuccessListener(unused -> {
                    livreCache.remove(livre.getId());
                    if (callback != null) {
                        callback.onSuccess(archivedBook);
                    }
                })
                .addOnFailureListener(e -> notifyError(callback, "Impossible de déplacer vers la corbeille", e));
    }

    public void restoreBook(ArchivedBook archive, RepositoryCallback<Livre> callback) {
        if (archive == null || archive.getLivre() == null) {
            notifyError(callback, "Archive invalide", null);
            return;
        }

        if (!isCurrentUserAdmin()) {
            notifyError(callback, "Accès refusé", null);
            return;
        }

        Livre livre = archive.getLivre();
        String safeBookId = FirebaseKeyUtils.encodeKey(livre.getId());

        DatabaseReference root = FirebaseHelper.getInstance()
                .getRealtimeDb()
                .getReference();

        Map<String, Object> updates = new HashMap<>();
        updates.put("livres/" + safeBookId, livre);
        updates.put("livres_archive/" + safeBookId, null);

        root.updateChildren(updates)
                .addOnSuccessListener(unused -> {
                    livreCache.put(livre.getId(), livre);
                    if (callback != null) {
                        callback.onSuccess(livre);
                    }
                })
                .addOnFailureListener(e -> notifyError(callback, "Impossible de restaurer le livre", e));
    }

    public void purgeBook(String livreId, RepositoryCallback<String> callback) {
        if (livreId == null || livreId.trim().isEmpty()) {
            notifyError(callback, "Identifiant invalide", null);
            return;
        }

        if (!isCurrentUserAdmin()) {
            notifyError(callback, "Accès refusé", null);
            return;
        }

        String safeBookId = FirebaseKeyUtils.encodeKey(livreId);

        DatabaseReference root = FirebaseHelper.getInstance()
                .getRealtimeDb()
                .getReference();

        Map<String, Object> updates = new HashMap<>();
        updates.put("livres_archive/" + safeBookId, null);
        updates.put("book_metadata/" + safeBookId, null);
        updates.put("book_favorites/" + safeBookId, null);
        updates.put("book_downloads/" + safeBookId, null);
        updates.put("search_index/" + safeBookId, null);

        root.updateChildren(updates)
                .addOnSuccessListener(unused -> {
                    if (callback != null) {
                        callback.onSuccess(livreId);
                    }
                })
                .addOnFailureListener(e -> notifyError(callback, "Purge impossible", e));
    }

    public void getArchivedBooks(RepositoryCallback<List<ArchivedBook>> callback) {
        try {
            FirebaseHelper.getInstance()
                    .getRealtimeDb()
                    .getReference("livres_archive")
                    .get()
                    .addOnSuccessListener(snapshot -> {
                        List<ArchivedBook> list = new ArrayList<>();
                        for (DataSnapshot child : snapshot.getChildren()) {
                            ArchivedBook archive = child.getValue(ArchivedBook.class);
                            if (archive != null) {
                                if (archive.getLivre() != null && (archive.getLivre().getId() == null || archive.getLivre().getId().isEmpty())) {
                                    archive.getLivre().setId(FirebaseKeyUtils.decodeKey(child.getKey()));
                                }
                                list.add(archive);
                            }
                        }
                        if (callback != null) {
                            callback.onSuccess(list);
                        }
                    })
                    .addOnFailureListener(e -> notifyError(callback, "Erreur lecture corbeille", e));
        } catch (Exception e) {
            notifyError(callback, "Erreur interne", e);
        }
    }

    public void purgeAllArchivedBooks(RepositoryCallback<Void> callback) {
        if (!isCurrentUserAdmin()) {
            notifyError(callback, "Accès refusé", null);
            return;
        }

        try {
            FirebaseHelper.getInstance()
                    .getRealtimeDb()
                    .getReference("livres_archive")
                    .removeValue()
                    .addOnSuccessListener(unused -> {
                        if (callback != null) {
                            callback.onSuccess(null);
                        }
                    })
                    .addOnFailureListener(e -> notifyError(callback, "Vidage de la corbeille impossible", e));
        } catch (Exception e) {
            notifyError(callback, "Erreur interne", e);
        }
    }

    public List<QuizQuestion> getSampleQuizzes(String matiere) {
        List<QuizQuestion> questions = new ArrayList<>();
        if (context == null) return questions;
        questions.add(new QuizQuestion("q1", context.getString(R.string.quiz_q1_text), List.of(context.getString(R.string.quiz_q1_opt1), context.getString(R.string.quiz_q1_opt2), context.getString(R.string.quiz_q1_opt3), context.getString(R.string.quiz_q1_opt4)), 0, context.getString(R.string.quiz_q1_explanation), context.getString(R.string.subject_math), context.getString(R.string.level_lycee)));
        questions.add(new QuizQuestion("q2", context.getString(R.string.quiz_q2_text), List.of(context.getString(R.string.quiz_q2_opt1), context.getString(R.string.quiz_q2_opt2), context.getString(R.string.quiz_q2_opt3), context.getString(R.string.quiz_q2_opt4)), 1, context.getString(R.string.quiz_q2_explanation), context.getString(R.string.subject_history), context.getString(R.string.level_college)));
        questions.add(new QuizQuestion("q3", context.getString(R.string.quiz_q3_text), List.of(context.getString(R.string.quiz_q3_opt1), context.getString(R.string.quiz_q3_opt2), context.getString(R.string.quiz_q3_opt3), context.getString(R.string.quiz_q3_opt4)), 1, context.getString(R.string.quiz_q3_explanation), context.getString(R.string.subject_physics), context.getString(R.string.level_lycee)));
        questions.add(new QuizQuestion("q3", context.getString(R.string.quiz_q3_text), List.of(context.getString(R.string.quiz_q3_opt1), context.getString(R.string.quiz_q3_opt2), context.getString(R.string.quiz_q3_opt3), context.getString(R.string.quiz_q3_opt4)), 1, context.getString(R.string.quiz_q3_explanation), context.getString(R.string.subject_physics), context.getString(R.string.level_lycee)));
        return questions;
    }

    public StudentProgress getStudentProgress(int userId) {
        return new StudentProgress(userId, 25, 12, 1080, 35);
    }
}
