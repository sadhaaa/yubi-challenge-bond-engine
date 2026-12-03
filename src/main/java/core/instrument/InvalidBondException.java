package core.instrument;

/**
 * Thrown when a bond definition or its input parameters fail domain validation.
 *
 * <p>Validation rules include positive face value, non-negative coupon rate,
 * supported coupon frequency, maturity strictly after settlement, non-null required
 * fields, and amortization repayments summing exactly to face value.</p>
 */
public class InvalidBondException extends BondEngineException {

    /**
     * Constructs an {@code InvalidBondException} with the given validation error message.
     *
     * @param message explanation of the validation failure
     */
    public InvalidBondException(String message) {
        super(message);
    }
}
