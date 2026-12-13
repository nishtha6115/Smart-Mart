/**
 * Custom Unchecked Exception: DataAccessException
 *
 * Wraps JDBC SQLExceptions so repository implementations of GenericRepository<T, ID>
 * can report database errors cleanly without breaking the interface contract.
 */
public class DataAccessException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public DataAccessException(String message) {
        super(message);
    }

    public DataAccessException(String message, Throwable cause) {
        super(message, cause);
    }
}
