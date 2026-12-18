package td.teladoum.baobab.models;

import java.io.Serializable;

public class InstitutionNews implements Serializable {
    private String id;
    private String institutionId;
    private String title;
    private String content;
    private String imageUrl;
    private long timestamp;

    public InstitutionNews() {}

    public InstitutionNews(String id, String institutionId, String title, String content, String imageUrl, long timestamp) {
        this.id = id;
        this.institutionId = institutionId;
        this.title = title;
        this.content = content;
        this.imageUrl = imageUrl;
        this.timestamp = timestamp;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getInstitutionId() { return institutionId; }
    public void setInstitutionId(String institutionId) { this.institutionId = institutionId; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }

    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }

    public long getTimestamp() { return timestamp; }
    public void setTimestamp(long timestamp) { this.timestamp = timestamp; }
}
