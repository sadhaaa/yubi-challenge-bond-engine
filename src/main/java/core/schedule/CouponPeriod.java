package core.schedule;

import core.instrument.InvalidBondException;

import java.time.LocalDate;

/**
 * Immutable coupon accrual and payment period.
 *
 * @param accrualStartDate start date of the coupon accrual period (inclusive)
 * @param accrualEndDate end date of the coupon accrual period (exclusive)
 * @param paymentDate scheduled coupon payment date
 */
public record CouponPeriod(LocalDate accrualStartDate, LocalDate accrualEndDate, LocalDate paymentDate) {

    /**
     * Validates non-null dates and that {@code accrualEndDate} is strictly after {@code accrualStartDate}.
     *
     * @throws InvalidBondException if any date is null or {@code accrualEndDate <= accrualStartDate}
     */
    public CouponPeriod {
        if (accrualStartDate == null || accrualEndDate == null || paymentDate == null) {
            throw new InvalidBondException("CouponPeriod dates must not be null.");
        }
        if (!accrualEndDate.isAfter(accrualStartDate)) {
            throw new InvalidBondException(
                    "accrualEndDate (" + accrualEndDate + ") must be after accrualStartDate (" + accrualStartDate + ").");
        }
    }
}
