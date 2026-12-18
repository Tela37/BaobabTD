package td.teladoum.baobab.models;

import java.io.Serializable;

public class InstitutionResult implements Serializable {
    private String id;
    private String institutionId;
    private String title;
    private String details;
    private String documentUrl;
    private long timestamp;

    public InstitutionResult() {}

    public InstitutionResult(String id, String institutionId, String title, String details, String documentUrl, long timestamp) {
        this.id = id;
        this.institutionId = institutionId;
        this.title = title;
        this.details = details;
        this.documentUrl = documentUrl;
        this.timestamp = timestamp;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getInstitutionId() { return institutionId; }
    public void setInstitutionId(String institutionId) { this.institutionId = institutionId; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getDetails() { return details; }
    public void setDetails(String details) { this.details = details; }

    public String getDocumentUrl() { return documentUrl; }
    public void setDocumentUrl(String documentUrl) { this.documentUrl = documentUrl; }

    public long getTimestamp() { return timestamp; }
    public void setTimestamp(long timestamp) { this.timestamp = timestamp; }
}
