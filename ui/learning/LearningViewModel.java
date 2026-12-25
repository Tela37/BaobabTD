package td.teladoum.baobab.ui.learning;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.util.ArrayList;
import java.util.List;

import td.teladoum.baobab.data.model.Livre;
import td.teladoum.baobab.data.model.QuizQuestion;
import td.teladoum.baobab.data.model.StudentProgress;
import td.teladoum.baobab.data.repository.LearningRepository;

/**
 * ViewModel pour Baobab Learning (Bibliothèque, Annales, Quiz, Tableau de bord).
 */
public class LearningViewModel extends AndroidViewModel {

    private final LearningRepository learningRepository;
    private String niveauActuel = "TOUT";
    private String matiereActuelle = "TOUT";

    private final MutableLiveData<List<Livre>> livresLiveData = new MutableLiveData<>();
    private final MutableLiveData<List<QuizQuestion>> quizLiveData = new MutableLiveData<>();
    private final MutableLiveData<StudentProgress> progressLiveData = new MutableLiveData<>();

    public LearningViewModel(@NonNull Application application) {
        super(application);
        this.learningRepository = new LearningRepository(application);

        // Démarrer la synchronisation temps réel avec ChildEventListener (Source de vérité Firebase)
        this.learningRepository.startRealtimeSync(new LearningRepository.OnLivreSyncListener() {
            @Override
            public void onBookAdded(Livre livre) {
                livresLiveData.postValue(learningRepository.getLivres(niveauActuel, matiereActuelle));
            }

            @Override
            public void onBookUpdated(Livre livre) {
                livresLiveData.postValue(learningRepository.getLivres(niveauActuel, matiereActuelle));
            }

            @Override
            public void onBookDeleted(String livreId) {
                livresLiveData.postValue(learningRepository.getLivres(niveauActuel, matiereActuelle));
            }
        });
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        learningRepository.stopRealtimeSync();
    }

    public LiveData<List<Livre>> getLivresLiveData() {
        return livresLiveData;
    }

    public LiveData<List<QuizQuestion>> getQuizLiveData() {
        return quizLiveData;
    }

    public LiveData<StudentProgress> getProgressLiveData() {
        return progressLiveData;
    }

    public void loadLivres(String niveau, String matiere) {
        niveauActuel = niveau == null ? "TOUT" : niveau;
        matiereActuelle = matiere == null ? "TOUT" : matiere;
        List<Livre> list = learningRepository.getLivres(niveauActuel, matiereActuelle);
        livresLiveData.setValue(list != null ? list : new ArrayList<>());
    }

    public void loadFavorites() {
        List<Livre> favs = learningRepository.getFavoriteLivres();
        livresLiveData.setValue(favs != null ? favs : new ArrayList<>());
    }

    public void toggleFavorite(String livreId, String currentNiveau, String currentMatiere) {
        learningRepository.toggleFavorite(livreId, (success, newState) -> {
            if (success) {
                loadLivres(currentNiveau, currentMatiere);
            }
        });
    }

    public void loadQuizzes(String matiere) {
        List<QuizQuestion> quizzes = learningRepository.getSampleQuizzes(matiere);
        quizLiveData.setValue(quizzes != null ? quizzes : new ArrayList<>());
    }

    public void loadStudentProgress(int userId) {
        StudentProgress progress = learningRepository.getStudentProgress(userId);
        progressLiveData.setValue(progress);
    }
}
