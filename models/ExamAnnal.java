package td.teladoum.baobab.models;

import java.io.Serializable;

/**
 * Modèle représentant un sujet d'examen ou d'annale (BEPC, BAC, ENA, IUSTA, etc.).
 */
public class ExamAnnal implements Serializable {
    private String id;
    private String title;
    private String category; // BEPC, BAC, ENA, IUSTA, Concours, Universités
    private String subject;  // Mathématiques, Physique, Français, etc.
    private String year;     // ex: 2024
    private String duration; // ex: 3h
    private String level;    // ex: Terminale C, 3ème, etc.
    private String pdfUrl;
    private String correctionPdfUrl;

    public ExamAnnal() {
    }

    public ExamAnnal(String id, String title, String category, String subject, String year, String duration, String level, String pdfUrl, String correctionPdfUrl) {
        this.id = id;
        this.title = title;
        this.category = category;
        this.subject = subject;
        this.year = year;
        this.duration = duration;
        this.level = level;
        this.pdfUrl = pdfUrl;
        this.correctionPdfUrl = correctionPdfUrl;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getSubject() {
        return subject;
    }

    public void setSubject(String subject) {
        this.subject = subject;
    }

    public String getYear() {
        return year;
    }

    public void setYear(String year) {
        this.year = year;
    }

    public String getDuration() {
        return duration;
    }

    public void setDuration(String duration) {
        this.duration = duration;
    }

    public String getLevel() {
        return level;
    }

    public void setLevel(String level) {
        this.level = level;
    }

    public String getPdfUrl() {
        return pdfUrl;
    }

    public void setPdfUrl(String pdfUrl) {
        this.pdfUrl = pdfUrl;
    }

    public String getCorrectionPdfUrl() {
        return correctionPdfUrl;
    }

    public void setCorrectionPdfUrl(String correctionPdfUrl) {
        this.correctionPdfUrl = correctionPdfUrl;
    }
}
