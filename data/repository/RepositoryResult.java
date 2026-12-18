package td.teladoum.baobab.data.repository;

public abstract class RepositoryResult<T> {

    public static final class Success<T> extends RepositoryResult<T> {
        private final T data;

        public Success(T data) {
            this.data = data;
        }

        public T getData() {
            return data;
        }
    }

    public static final class Error<T> extends RepositoryResult<T> {
        private final String message;
        private final Exception exception;

        public Error(String message, Exception exception) {
            this.message = message;
            this.exception = exception;
        }

        public String getMessage() {
            return message;
        }

        public Exception getException() {
            return exception;
        }
    }

    public static final class Loading<T> extends RepositoryResult<T> {
    }
}
