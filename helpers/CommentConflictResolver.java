package td.teladoum.baobab.helpers;

import td.teladoum.baobab.models.Comment;

/**
 * Résolveur de conflits pour les commentaires synchronisés entre local et Firebase.
 * Compare les versions et les horodatages (lastModifiedAt / version).
 */
public class CommentConflictResolver {

    /**
     * Résout le conflit entre un commentaire local et un commentaire distant.
     * Règle : La version la plus élevée l'emporte. En cas d'égalité, le plus récent (lastModifiedAt) gagne.
     *
     * @param localComment  Le commentaire stocké localement / en cours de modification
     * @param remoteComment Le commentaire provenant de Firebase
     * @return Le commentaire gagnant après résolution
     */
    public static Comment resolve(Comment localComment, Comment remoteComment) {
        if (localComment == null) return remoteComment;
        if (remoteComment == null) return localComment;

        if (localComment.getVersion() > remoteComment.getVersion()) {
            return localComment;
        } else if (remoteComment.getVersion() > localComment.getVersion()) {
            return remoteComment;
        } else {
            // Versions égales, comparer lastModifiedAt
            if (localComment.getLastModifiedAt() >= remoteComment.getLastModifiedAt()) {
                return localComment;
            } else {
                return remoteComment;
            }
        }
    }
}
