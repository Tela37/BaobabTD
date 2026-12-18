package td.teladoum.baobab.data.model;

import com.google.firebase.database.IgnoreExtraProperties;

/**
 * Modèle Utilisateur / Client dans data.model.
 */
@IgnoreExtraProperties
public class User {

    private int id;
    private String name;
    private String firstName;
    private String lastName;
    private String email;
    private String password;
    private String phone;
    private String dob;
    private String neighborhood;
    private String city;
    private String country;
    private String profileImage;
    private String profession;
    private String relationshipStatus;
    private String gender;
    private String bio;
    private boolean isAdmin;
    private boolean isSuperAdmin;
    private boolean isVerified;
    private boolean isFondateur;
    private boolean isOnline;
    private String lastSeen;
    private String fcmToken;

    public User() {
    }

    public User(int id, String name, String email, String phone, String profileImage) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.phone = phone;
        this.profileImage = profileImage;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = lastName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getDob() {
        return dob;
    }

    public void setDob(String dob) {
        this.dob = dob;
    }

    public String getNeighborhood() {
        return neighborhood;
    }

    public void setNeighborhood(String neighborhood) {
        this.neighborhood = neighborhood;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public String getCountry() {
        return country;
    }

    public void setCountry(String country) {
        this.country = country;
    }

    public String getProfileImage() {
        return profileImage;
    }

    public void setProfileImage(String profileImage) {
        this.profileImage = profileImage;
    }

    public String getProfession() {
        return profession;
    }

    public void setProfession(String profession) {
        this.profession = profession;
    }

    public String getRelationshipStatus() {
        return relationshipStatus;
    }

    public void setRelationshipStatus(String relationshipStatus) {
        this.relationshipStatus = relationshipStatus;
    }

    public String getGender() {
        return gender;
    }

    public void setGender(String gender) {
        this.gender = gender;
    }

    public String getBio() {
        return bio;
    }

    public void setBio(String bio) {
        this.bio = bio;
    }

    public boolean isAdmin() {
        if (isFondateur || isSuperAdmin || id == 1) return true;
        return isAdmin;
    }

    public void setAdmin(boolean admin) {
        isAdmin = admin;
        if (admin) {
            isVerified = true;
        }
    }

    public boolean isSuperAdmin() {
        if (isFondateur || id == 1) return true;
        return isSuperAdmin;
    }

    public void setSuperAdmin(boolean superAdmin) {
        isSuperAdmin = superAdmin;
        if (superAdmin) {
            isAdmin = true;
            isVerified = true;
        }
    }

    public boolean isVerified() {
        if (isFondateur || isSuperAdmin || isAdmin || id == 1) return true;
        return isVerified;
    }

    public void setVerified(boolean verified) {
        isVerified = verified;
    }

    public boolean isFondateur() {
        return isFondateur;
    }

    public void setFondateur(boolean fondateur) {
        isFondateur = fondateur;
        if (fondateur) {
            isSuperAdmin = true;
            isAdmin = true;
            isVerified = true;
        }
    }

    public boolean isOnline() {
        return isOnline;
    }

    public void setOnline(boolean online) {
        isOnline = online;
    }

    public String getLastSeen() {
        return lastSeen;
    }

    public void setLastSeen(String lastSeen) {
        this.lastSeen = lastSeen;
    }

    public String getFcmToken() {
        return fcmToken;
    }

    public void setFcmToken(String fcmToken) {
        this.fcmToken = fcmToken;
    }
}
