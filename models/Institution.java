package td.teladoum.baobab.models;

import java.io.Serializable;

public class Institution implements Serializable {
    private String id;
    private String name;
    private String type; // e.g. "École", "Lycée", "Université", "Institut"
    private String city;
    private String description;
    private String logoUrl;
    private String coverUrl;
    private String address;
    private String phone;
    private String email;
    private String adminUserId;
    private long createdAt;

    public Institution() {}

    public Institution(String id, String name, String type, String city, String description, String logoUrl, String coverUrl, String address, String phone, String email, String adminUserId, long createdAt) {
        this.id = id;
        this.name = name;
        this.type = type;
        this.city = city;
        this.description = description;
        this.logoUrl = logoUrl;
        this.coverUrl = coverUrl;
        this.address = address;
        this.phone = phone;
        this.email = email;
        this.adminUserId = adminUserId;
        this.createdAt = createdAt;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getLogoUrl() { return logoUrl; }
    public void setLogoUrl(String logoUrl) { this.logoUrl = logoUrl; }

    public String getCoverUrl() { return coverUrl; }
    public void setCoverUrl(String coverUrl) { this.coverUrl = coverUrl; }

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getAdminUserId() { return adminUserId; }
    public void setAdminUserId(String adminUserId) { this.adminUserId = adminUserId; }

    public long getCreatedAt() { return createdAt; }
    public void setCreatedAt(long createdAt) { this.createdAt = createdAt; }
}
