package td.teladoum.baobab.data.repository;

public interface RepositoryCallback<T> {
    default void onSuccess(T result) {}
    default void onError(String message, Exception exception) {}
    default void onLoading() {}
}
