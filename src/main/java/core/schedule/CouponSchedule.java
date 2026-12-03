package core.schedule;

import core.instrument.InvalidBondException;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Immutable coupon schedule containing all adjusted boundary dates and {@link CouponPeriod} entries.
 *
 * <p>Exposes the full immutable list of coupon payment dates as well as previous/next
 * coupon dates and the active coupon period relative to a settlement date.</p>
 *
 * @param dates immutable list of all adjusted schedule boundary dates {@code [start, c1, ..., maturity]}
 * @param periods immutable list of coupon periods derived from consecutive boundary dates
 */
public record CouponSchedule(List<LocalDate> dates, List<CouponPeriod> periods) {

    /**
     * Defensively copies {@code dates} and {@code periods} and enforces structural invariants.
     *
     * @throws InvalidBondException if lists are null, empty, or inconsistent
     */
    public CouponSchedule {
        if (dates == null || periods == null || dates.size() < 2 || periods.isEmpty()) {
            throw new InvalidBondException("CouponSchedule must contain at least 2 boundary dates and 1 period.");
        }
        dates = List.copyOf(dates);
        periods = List.copyOf(periods);
    }

    /**
     * Returns an immutable list of all coupon payment dates (excluding the issue boundary).
     *
     * @return immutable list of coupon payment dates in ascending order
     */
    public List<LocalDate> paymentDates() {
        return periods.stream().map(CouponPeriod::paymentDate).toList();
    }

    /**
     * Returns the previous coupon (or accrual-period start) date on or before {@code settlementDate}.
     *
     * <p>Specifically, returns the latest schedule boundary date {@code d <= settlementDate},
     * or {@link Optional#empty()} if {@code settlementDate} is before the first boundary date.</p>
     *
     * @param settlementDate valuation settlement date (non-null)
     * @return previous schedule date on or before settlement, if any
     */
    public Optional<LocalDate> previousCouponDate(LocalDate settlementDate) {
        if (settlementDate == null) {
            throw new InvalidBondException("settlementDate must not be null.");
        }
        LocalDate previous = null;
        for (LocalDate date : dates) {
            if (!date.isAfter(settlementDate)) {
                previous = date;
            } else {
                break;
            }
        }
        return Optional.ofNullable(previous);
    }

    /**
     * Returns the next coupon payment date strictly after {@code settlementDate}.
     *
     * @param settlementDate valuation settlement date (non-null)
     * @return next coupon payment date after settlement, or {@link Optional#empty()} if none remain
     */
    public Optional<LocalDate> nextCouponDate(LocalDate settlementDate) {
        if (settlementDate == null) {
            throw new InvalidBondException("settlementDate must not be null.");
        }
        for (CouponPeriod period : periods) {
            if (period.paymentDate().isAfter(settlementDate)) {
                return Optional.of(period.paymentDate());
            }
        }
        return Optional.empty();
    }

    /**
     * Returns the active {@link CouponPeriod} containing {@code settlementDate}, where
     * {@code accrualStartDate <= settlementDate < accrualEndDate}.
     *
     * @param settlementDate valuation settlement date (non-null)
     * @return active coupon period, or {@link Optional#empty()} if settlement is outside the schedule
     */
    public Optional<CouponPeriod> currentPeriod(LocalDate settlementDate) {
        if (settlementDate == null) {
            throw new InvalidBondException("settlementDate must not be null.");
        }
        for (CouponPeriod period : periods) {
            if (!settlementDate.isBefore(period.accrualStartDate())
                    && settlementDate.isBefore(period.accrualEndDate())) {
                return Optional.of(period);
            }
        }
        return Optional.empty();
    }
}
