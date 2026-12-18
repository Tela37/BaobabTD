package td.teladoum.baobab.data.model;

/**
 * Modèle représentant un livre archivé dans la corbeille Baobab Learning.
 */
public class ArchivedBook {

    private Livre livre;
    private long deletedAt;
    private int deletedBy;
    private String deletedByName;

    public ArchivedBook() {
    }

    public ArchivedBook(Livre livre, long deletedAt, int deletedBy, String deletedByName) {
        this.livre = livre;
        this.deletedAt = deletedAt;
        this.deletedBy = deletedBy;
        this.deletedByName = deletedByName;
    }

    public Livre getLivre() {
        return livre;
    }

    public void setLivre(Livre livre) {
        this.livre = livre;
    }

    public long getDeletedAt() {
        return deletedAt;
    }

    public void setDeletedAt(long deletedAt) {
        this.deletedAt = deletedAt;
    }

    public int getDeletedBy() {
        return deletedBy;
    }

    public void setDeletedBy(int deletedBy) {
        this.deletedBy = deletedBy;
    }

    public String getDeletedByName() {
        return deletedByName;
    }

    public void setDeletedByName(String deletedByName) {
        this.deletedByName = deletedByName;
    }
}
