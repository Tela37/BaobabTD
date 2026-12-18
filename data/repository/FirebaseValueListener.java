package td.teladoum.baobab.data.repository;

import androidx.annotation.NonNull;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.ValueEventListener;

public class FirebaseValueListener<T> implements ValueEventListener {

    private final Class<T> clazz;
    private final RepositoryCallback<T> callback;

    public FirebaseValueListener(Class<T> clazz, RepositoryCallback<T> callback) {
        this.clazz = clazz;
        this.callback = callback;
    }

    @Override
    public void onDataChange(@NonNull DataSnapshot snapshot) {
        try {
            T data = snapshot.getValue(clazz);
            if (callback != null) {
                callback.onSuccess(data);
            }
        } catch (Exception e) {
            if (callback != null) {
                callback.onError("Erreur lecture Firebase", e);
            }
        }
    }

    @Override
    public void onCancelled(@NonNull DatabaseError error) {
        if (callback != null) {
            callback.onError(error.getMessage(), error.toException());
        }
    }
}
