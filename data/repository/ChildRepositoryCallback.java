package td.teladoum.baobab.data.repository;

public interface ChildRepositoryCallback<T> {
    default void onAdded(T item) {}
    default void onUpdated(T item) {}
    default void onDeleted(T item) {}
    default void onError(String message, Exception e) {}
}
