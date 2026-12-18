package td.teladoum.baobab.models;

/**
 * Modèle représentant une relation de conversation entre deux utilisateurs dans SQLite.
 */
public class Conversation {

    private int id;
    private int user1Id;
    private int user2Id;
    private String createdAt;
    private String participant1FirebaseUid;
    private String participant2FirebaseUid;
    private java.util.List<String> participants;

    public Conversation(int id,
                        int user1Id,
                        int user2Id,
                        String createdAt) {

        this.id = id;
        this.user1Id = user1Id;
        this.user2Id = user2Id;
        this.createdAt = createdAt;
    }

    public int getId() {
        return id;
    }

    public int getUser1Id() {
        return user1Id;
    }

    public int getUser2Id() {
        return user2Id;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public void setId(int id) {
        this.id = id;
    }

    public void setUser1Id(int user1Id) {
        this.user1Id = user1Id;
    }

    public void setUser2Id(int user2Id) {
        this.user2Id = user2Id;
    }

    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }

    public String getParticipant1FirebaseUid() {
        return participant1FirebaseUid;
    }

    public void setParticipant1FirebaseUid(String participant1FirebaseUid) {
        this.participant1FirebaseUid = participant1FirebaseUid;
    }

    public String getParticipant2FirebaseUid() {
        return participant2FirebaseUid;
    }

    public void setParticipant2FirebaseUid(String participant2FirebaseUid) {
        this.participant2FirebaseUid = participant2FirebaseUid;
    }

    public java.util.List<String> getParticipants() {
        return participants;
    }

    public void setParticipants(java.util.List<String> participants) {
        this.participants = participants;
    }
}
