package td.teladoum.baobab.data.repository;

import androidx.annotation.NonNull;

import com.google.firebase.database.ChildEventListener;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;

public class FirebaseChildListener<T> implements ChildEventListener {

    private final Class<T> clazz;
    private final ChildRepositoryCallback<T> callback;

    public FirebaseChildListener(Class<T> clazz, ChildRepositoryCallback<T> callback) {
        this.clazz = clazz;
        this.callback = callback;
    }

    @Override
    public void onChildAdded(@NonNull DataSnapshot snapshot, String previousChildName) {
        T item = snapshot.getValue(clazz);
        if (item != null) {
            callback.onAdded(item);
        }
    }

    @Override
    public void onChildChanged(@NonNull DataSnapshot snapshot, String previousChildName) {
        T item = snapshot.getValue(clazz);
        if (item != null) {
            callback.onUpdated(item);
        }
    }

    @Override
    public void onChildRemoved(@NonNull DataSnapshot snapshot) {
        T item = snapshot.getValue(clazz);
        if (item != null) {
            callback.onDeleted(item);
        }
    }

    @Override
    public void onChildMoved(@NonNull DataSnapshot snapshot, String previousChildName) {}

    @Override
    public void onCancelled(@NonNull DatabaseError error) {
        callback.onError(error.getMessage(), error.toException());
    }
}
