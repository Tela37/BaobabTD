package td.teladoum.baobab.data.model;

public class StudentReadingHistory {

    private String livreId;
    private int userId;
    private int lastPage;
    private long lastReadingDate;

    public StudentReadingHistory() {
    }

    public StudentReadingHistory(
            String livreId,
            int userId,
            int lastPage,
            long lastReadingDate) {

        this.livreId = livreId;
        this.userId = userId;
        this.lastPage = lastPage;
        this.lastReadingDate = lastReadingDate;
    }

    public String getLivreId() {
        return livreId;
    }

    public void setLivreId(String livreId) {
        this.livreId = livreId;
    }

    public int getUserId() {
        return userId;
    }

    public void setUserId(int userId) {
        this.userId = userId;
    }

    public int getLastPage() {
        return lastPage;
    }

    public void setLastPage(int lastPage) {
        this.lastPage = lastPage;
    }

    public long getLastReadingDate() {
        return lastReadingDate;
    }

    public void setLastReadingDate(long lastReadingDate) {
        this.lastReadingDate = lastReadingDate;
    }
}
