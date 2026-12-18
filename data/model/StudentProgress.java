package td.teladoum.baobab.data.model;

/**
 * Modèle pour le tableau de bord de l'étudiant / élève avec progression, niveau et XP.
 */
public class StudentProgress {

    private int userId;
    private int documentsReadCount;
    private int coursesDownloadedCount;
    private int studyTimeMinutes;
    private int quizzesPassedCount;
    private int userLevel;
    private int currentXp;
    private int maxXp;

    public StudentProgress() {
        this.userLevel = 7;
        this.currentXp = 1450;
        this.maxXp = 2000;
    }

    public StudentProgress(int userId, int documentsReadCount, int coursesDownloadedCount, int studyTimeMinutes, int quizzesPassedCount) {
        this.userId = userId;
        this.documentsReadCount = documentsReadCount;
        this.coursesDownloadedCount = coursesDownloadedCount;
        this.studyTimeMinutes = studyTimeMinutes;
        this.quizzesPassedCount = quizzesPassedCount;
        this.userLevel = 7;
        this.currentXp = 1450;
        this.maxXp = 2000;
    }

    public StudentProgress(int userId, int documentsReadCount, int coursesDownloadedCount, int studyTimeMinutes, int quizzesPassedCount, int userLevel, int currentXp, int maxXp) {
        this.userId = userId;
        this.documentsReadCount = documentsReadCount;
        this.coursesDownloadedCount = coursesDownloadedCount;
        this.studyTimeMinutes = studyTimeMinutes;
        this.quizzesPassedCount = quizzesPassedCount;
        this.userLevel = userLevel;
        this.currentXp = currentXp;
        this.maxXp = maxXp;
    }

    public int getUserId() {
        return userId;
    }

    public void setUserId(int userId) {
        this.userId = userId;
    }

    public int getDocumentsReadCount() {
        return documentsReadCount;
    }

    public void setDocumentsReadCount(int documentsReadCount) {
        this.documentsReadCount = documentsReadCount;
    }

    public int getCoursesDownloadedCount() {
        return coursesDownloadedCount;
    }

    public void setCoursesDownloadedCount(int coursesDownloadedCount) {
        this.coursesDownloadedCount = coursesDownloadedCount;
    }

    public int getStudyTimeMinutes() {
        return studyTimeMinutes;
    }

    public void setStudyTimeMinutes(int studyTimeMinutes) {
        this.studyTimeMinutes = studyTimeMinutes;
    }

    public int getQuizzesPassedCount() {
        return quizzesPassedCount;
    }

    public void setQuizzesPassedCount(int quizzesPassedCount) {
        this.quizzesPassedCount = quizzesPassedCount;
    }

    public int getUserLevel() {
        return userLevel;
    }

    public void setUserLevel(int userLevel) {
        this.userLevel = userLevel;
    }

    public int getCurrentXp() {
        return currentXp;
    }

    public void setCurrentXp(int currentXp) {
        this.currentXp = currentXp;
    }

    public int getMaxXp() {
        return maxXp;
    }

    public void setMaxXp(int maxXp) {
        this.maxXp = maxXp;
    }
}
