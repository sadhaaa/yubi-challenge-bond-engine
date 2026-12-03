package core.cashflow;

import core.instrument.InvalidBondException;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Immutable bond cash flow entry for a single payment date.
 *
 * <p>{@code totalAmount} is always equal to {@code couponAmount + principalAmount}.</p>
 *
 * @param paymentDate scheduled cash flow payment date
 * @param couponAmount coupon interest component ({@code >= 0})
 * @param principalAmount principal redemption component ({@code >= 0})
 * @param totalAmount sum of {@code couponAmount} and {@code principalAmount}
 */
public record CashFlow(
        LocalDate paymentDate,
        BigDecimal couponAmount,
        BigDecimal principalAmount,
        BigDecimal totalAmount) {

    /**
     * Validates non-null components, non-negative amounts, and {@code totalAmount == couponAmount + principalAmount}.
     *
     * @throws InvalidBondException if any invariant is violated
     */
    public CashFlow {
        if (paymentDate == null || couponAmount == null || principalAmount == null || totalAmount == null) {
            throw new InvalidBondException("CashFlow fields must not be null.");
        }
        if (couponAmount.compareTo(BigDecimal.ZERO) < 0 || principalAmount.compareTo(BigDecimal.ZERO) < 0) {
            throw new InvalidBondException("CashFlow couponAmount and principalAmount must be non-negative.");
        }
        if (couponAmount.add(principalAmount).compareTo(totalAmount) != 0) {
            throw new InvalidBondException("CashFlow totalAmount must equal couponAmount + principalAmount.");
        }
    }

    /**
     * Creates a {@link CashFlow} computing {@code totalAmount = couponAmount + principalAmount}.
     *
     * @param paymentDate payment date
     * @param couponAmount coupon interest amount
     * @param principalAmount principal repayment amount
     * @return immutable {@link CashFlow}
     */
    public static CashFlow of(LocalDate paymentDate, BigDecimal couponAmount, BigDecimal principalAmount) {
        if (couponAmount == null || principalAmount == null) {
            throw new InvalidBondException("couponAmount and principalAmount must not be null.");
        }
        return new CashFlow(paymentDate, couponAmount, principalAmount, couponAmount.add(principalAmount));
    }
}
