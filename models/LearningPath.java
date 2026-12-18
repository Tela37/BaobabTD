package td.teladoum.baobab.models;

import java.io.Serializable;

/**
 * Modèle représentant un parcours d'apprentissage complet (ex: Mathématiques Terminale).
 */
public class LearningPath implements Serializable {
    private String id;
    private String title;
    private String description;
    private String subject;
    private String level;
    private int progressPercent;
    private int coursesCount;
    private int exercisesCount;
    private int quizzesCount;
    private int annalesCount;

    public LearningPath() {
    }

    public LearningPath(String id, String title, String description, String subject, String level, int progressPercent, int coursesCount, int exercisesCount, int quizzesCount, int annalesCount) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.subject = subject;
        this.level = level;
        this.progressPercent = progressPercent;
        this.coursesCount = coursesCount;
        this.exercisesCount = exercisesCount;
        this.quizzesCount = quizzesCount;
        this.annalesCount = annalesCount;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getSubject() { return subject; }
    public void setSubject(String subject) { this.subject = subject; }

    public String getLevel() { return level; }
    public void setLevel(String level) { this.level = level; }

    public int getProgressPercent() { return progressPercent; }
    public void setProgressPercent(int progressPercent) { this.progressPercent = progressPercent; }

    public int getCoursesCount() { return coursesCount; }
    public void setCoursesCount(int coursesCount) { this.coursesCount = coursesCount; }

    public int getExercisesCount() { return exercisesCount; }
    public void setExercisesCount(int exercisesCount) { this.exercisesCount = exercisesCount; }

    public int getQuizzesCount() { return quizzesCount; }
    public void setQuizzesCount(int quizzesCount) { this.quizzesCount = quizzesCount; }

    public int getAnnalesCount() { return annalesCount; }
    public void setAnnalesCount(int annalesCount) { this.annalesCount = annalesCount; }
}
