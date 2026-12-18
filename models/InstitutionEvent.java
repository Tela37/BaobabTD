package td.teladoum.baobab.models;

import java.io.Serializable;

public class InstitutionEvent implements Serializable {
    private String id;
    private String institutionId;
    private String title;
    private String description;
    private String date;
    private String location;
    private String imageUrl;
    private long timestamp;

    public InstitutionEvent() {}

    public InstitutionEvent(String id, String institutionId, String title, String description, String date, String location, String imageUrl, long timestamp) {
        this.id = id;
        this.institutionId = institutionId;
        this.title = title;
        this.description = description;
        this.date = date;
        this.location = location;
        this.imageUrl = imageUrl;
        this.timestamp = timestamp;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getInstitutionId() { return institutionId; }
    public void setInstitutionId(String institutionId) { this.institutionId = institutionId; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getDate() { return date; }
    public void setDate(String date) { this.date = date; }

    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }

    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }

    public long getTimestamp() { return timestamp; }
    public void setTimestamp(long timestamp) { this.timestamp = timestamp; }
}
