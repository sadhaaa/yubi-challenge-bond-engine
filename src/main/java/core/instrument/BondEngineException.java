package core.instrument;

/**
 * Base runtime exception for all domain and calculation errors in the bond pricing library.
 *
 * <p>All checked/unchecked domain failures in instrument construction, calendar loading,
 * schedule generation, cash flow generation, and pricing inherit from this class.</p>
 */
public class BondEngineException extends RuntimeException {

    /**
     * Constructs a new bond engine exception with the specified detail message.
     *
     * @param message descriptive error message
     */
    public BondEngineException(String message) {
        super(message);
    }

    /**
     * Constructs a new bond engine exception with the specified detail message and cause.
     *
     * @param message descriptive error message
     * @param cause underlying cause
     */
    public BondEngineException(String message, Throwable cause) {
        super(message, cause);
    }
}
