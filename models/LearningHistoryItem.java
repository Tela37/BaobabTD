package td.teladoum.baobab.models;

import java.io.Serializable;

/**
 * Modèle représentant un élément de l'historique d'apprentissage de l'étudiant.
 */
public class LearningHistoryItem implements Serializable {
    private String id;
    private int userId;
    private String resourceId;
    private String action; // Lecture PDF, Téléchargement, Quiz terminé, Question publiée, Réponse publiée
    private String title;
    private long timestamp;
    private String duration; // optionnel

    public LearningHistoryItem() {
    }

    public LearningHistoryItem(String id, int userId, String resourceId, String action, String title, long timestamp, String duration) {
        this.id = id;
        this.userId = userId;
        this.resourceId = resourceId;
        this.action = action;
        this.title = title;
        this.timestamp = timestamp;
        this.duration = duration;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public int getUserId() {
        return userId;
    }

    public void setUserId(int userId) {
        this.userId = userId;
    }

    public String getResourceId() {
        return resourceId;
    }

    public void setResourceId(String resourceId) {
        this.resourceId = resourceId;
    }

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(long timestamp) {
        this.timestamp = timestamp;
    }

    public String getDuration() {
        return duration;
    }

    public void setDuration(String duration) {
        this.duration = duration;
    }
}
