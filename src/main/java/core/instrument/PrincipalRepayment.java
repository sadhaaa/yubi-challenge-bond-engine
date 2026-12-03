package core.instrument;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Immutable principal repayment entry for an {@link AmortizingBond}, tying a scheduled
 * principal repayment amount to a coupon payment date.
 *
 * @param paymentDate scheduled coupon date on which principal is repaid (non-null)
 * @param principalAmount non-negative principal amount repaid on {@code paymentDate}
 */
public record PrincipalRepayment(LocalDate paymentDate, BigDecimal principalAmount) {

    /**
     * Validates that the payment date is non-null and the principal amount is non-null and non-negative.
     *
     * @param paymentDate scheduled payment date
     * @param principalAmount non-negative principal repayment amount
     * @throws InvalidBondException if any argument is null or {@code principalAmount < 0}
     */
    public PrincipalRepayment {
        BondValidation.requireNonNull(paymentDate, "paymentDate");
        BondValidation.requireNonNull(principalAmount, "principalAmount");
        if (principalAmount.compareTo(BigDecimal.ZERO) < 0) {
            throw new InvalidBondException("principalAmount must be non-negative, got: " + principalAmount);
        }
    }
}
