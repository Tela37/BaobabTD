package td.teladoum.baobab.data.repository;

import com.google.firebase.database.DatabaseError;

public interface FirebaseRepositoryCallback<T> extends RepositoryCallback<T> {
    default void onCancelled(DatabaseError error) {
        onError(error.getMessage(), error.toException());
    }
}
