package td.teladoum.baobab.models;

/**
 * Classe dédiée à la gestion et au résumé des informations d'un groupe :
 * - Nombre total de membres
 * - Règles du groupe
 * - États de verrouillage et de blocage des conversations (réservés aux administrateurs)
 * - Statut administrateur de l'utilisateur courant
 */
public class GroupInfo {

    private int groupId;
    private int totalMembers;
    private String groupRules;
    private boolean isLocked;
    private boolean isBlocked;
    private boolean isVoiceEnabled;
    private boolean isAdmin;

    public GroupInfo(int groupId, int totalMembers, String groupRules, boolean isLocked, boolean isBlocked, boolean isVoiceEnabled, boolean isAdmin) {
        this.groupId = groupId;
        this.totalMembers = totalMembers;
        this.groupRules = groupRules != null && !groupRules.trim().isEmpty() ? groupRules : "Aucune règle spécifique définie pour ce groupe. Respectez les autres membres.";
        this.isLocked = isLocked;
        this.isBlocked = isBlocked;
        this.isVoiceEnabled = isVoiceEnabled;
        this.isAdmin = isAdmin;
    }

    public int getGroupId() {
        return groupId;
    }

    public void setGroupId(int groupId) {
        this.groupId = groupId;
    }

    public int getTotalMembers() {
        return totalMembers;
    }

    public void setTotalMembers(int totalMembers) {
        this.totalMembers = totalMembers;
    }

    public String getGroupRules() {
        return groupRules;
    }

    public void setGroupRules(String groupRules) {
        this.groupRules = groupRules;
    }

    public boolean isLocked() {
        return isLocked;
    }

    public void setLocked(boolean locked) {
        isLocked = locked;
    }

    public boolean isBlocked() {
        return isBlocked;
    }

    public void setBlocked(boolean blocked) {
        isBlocked = blocked;
    }

    public boolean isVoiceEnabled() {
        return isVoiceEnabled;
    }

    public void setVoiceEnabled(boolean voiceEnabled) {
        isVoiceEnabled = voiceEnabled;
    }

    public boolean isAdmin() {
        return isAdmin;
    }

    public void setAdmin(boolean admin) {
        isAdmin = admin;
    }
}
