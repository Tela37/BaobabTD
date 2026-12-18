package td.teladoum.baobab.models;

/**
 * Modèle représentant une annonce dans la Marketplace (Acheter, Vendre, Services, Location, Emploi).
 * Adapté au marché tchadien avec prix en FCFA, villes tchadiennes et contact direct (Appel, WhatsApp, Chat).
 */
public class MarketplaceItem {

    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_SOLD = "SOLD";
    public static final String STATUS_DELETED = "DELETED";

    private int id;
    private int userId;
    private String sellerFirebaseUid;
    private String sellerName;
    private String sellerPhone;
    private String title;
    private String description;
    private double price;
    private String category; // ACHAT, SERVICES, LOCATION, EMPLOI
    private String city; // N'Djamena, Moundou, Abéché, Sarh, etc.
    private String imagePath;
    private String createdAt;
    private boolean isAvailable;
    private int viewsCount;
    private String status = STATUS_ACTIVE;

    public MarketplaceItem() {
        this.isAvailable = true;
    }

    public MarketplaceItem(int id,
                           int userId,
                           String sellerName,
                           String sellerPhone,
                           String title,
                           String description,
                           double price,
                           String category,
                           String city,
                           String imagePath,
                           String createdAt,
                           boolean isAvailable) {
        this.id = id;
        this.userId = userId;
        this.sellerName = sellerName;
        this.sellerPhone = sellerPhone;
        this.title = title;
        this.description = description;
        this.price = price;
        this.category = category;
        this.city = city;
        this.imagePath = imagePath;
        this.createdAt = createdAt;
        this.isAvailable = isAvailable;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public int getUserId() {
        return userId;
    }

    public void setUserId(int userId) {
        this.userId = userId;
    }

    public String getSellerName() {
        return sellerName != null ? sellerName : "Vendeur";
    }

    public void setSellerName(String sellerName) {
        this.sellerName = sellerName;
    }

    public String getSellerPhone() {
        return sellerPhone;
    }

    public void setSellerPhone(String sellerPhone) {
        this.sellerPhone = sellerPhone;
    }

    public String getTitle() {
        return title != null ? title : "";
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description != null ? description : "";
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public double getPrice() {
        return price;
    }

    public void setPrice(double price) {
        this.price = price;
    }

    public String getFormattedPrice() {
        if (price <= 0) {
            if ("EMPLOI".equalsIgnoreCase(category)) return "Gratuit / À discuter";
            return "Sur devis / Inconnu";
        }
        long priceLong = (long) price;
        return String.format(java.util.Locale.FRANCE, "%,d FCFA", priceLong).replace(',', ' ');
    }

    public String getCategory() {
        return category != null ? category : "ACHAT";
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getCity() {
        return city != null ? city : "N'Djamena";
    }

    public void setCity(String city) {
        this.city = city;
    }

    public String getImagePath() {
        return imagePath;
    }

    public void setImagePath(String imagePath) {
        this.imagePath = imagePath;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }

    public boolean isAvailable() {
        return isAvailable;
    }

    public void setAvailable(boolean available) {
        isAvailable = available;
    }

    public void setImage_path(String image_path) {
        if (this.imagePath == null) this.imagePath = image_path;
    }

    public void setSeller_name(String seller_name) {
        if (this.sellerName == null) this.sellerName = seller_name;
    }

    public void setSeller_phone(String seller_phone) {
        if (this.sellerPhone == null) this.sellerPhone = seller_phone;
    }

    public int getViewsCount() {
        return viewsCount;
    }

    public void setViewsCount(int viewsCount) {
        this.viewsCount = viewsCount;
    }

    public String getSellerFirebaseUid() {
        return sellerFirebaseUid;
    }

    public void setSellerFirebaseUid(String sellerFirebaseUid) {
        this.sellerFirebaseUid = sellerFirebaseUid;
    }

    @com.google.firebase.database.Exclude
    public java.util.List<String> getImageList() {
        java.util.List<String> list = new java.util.ArrayList<>();
        if (imagePath != null && !imagePath.trim().isEmpty()) {
            if (imagePath.contains("||")) {
                String[] parts = imagePath.split("\\|\\|");
                for (String p : parts) {
                    if (p != null && !p.trim().isEmpty() && !p.trim().equalsIgnoreCase("null")) {
                        list.add(p.trim());
                    }
                }
            } else if (imagePath.contains(",")) {
                String[] parts = imagePath.split(",");
                for (String p : parts) {
                    if (p != null && !p.trim().isEmpty() && !p.trim().equalsIgnoreCase("null")) {
                        list.add(p.trim());
                    }
                }
            } else {
                String trimmed = imagePath.trim();
                if (!trimmed.isEmpty() && !trimmed.equalsIgnoreCase("null")) {
                    list.add(trimmed);
                }
            }
        }
        return list;
    }

    public String getStatus() {
        return status != null ? status : STATUS_ACTIVE;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    @com.google.firebase.database.Exclude
    public boolean isActive() {
        return STATUS_ACTIVE.equalsIgnoreCase(status);
    }

    @com.google.firebase.database.Exclude
    public boolean isSold() {
        return STATUS_SOLD.equalsIgnoreCase(status);
    }

    @com.google.firebase.database.Exclude
    public boolean isDeleted() {
        return STATUS_DELETED.equalsIgnoreCase(status);
    }
}
