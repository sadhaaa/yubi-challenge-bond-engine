package core.cashflow;

import core.calendar.BusinessCalendar;
import core.calendar.CalendarRegistry;
import core.daycount.DayCountConvention;
import core.daycount.DayCountRegistry;
import core.instrument.AmortizingBond;
import core.instrument.Bond;
import core.instrument.FixedRateBond;
import core.instrument.InvalidBondException;
import core.instrument.PrincipalRepayment;
import core.instrument.ZeroCouponBond;
import core.schedule.CouponPeriod;
import core.schedule.CouponSchedule;
import core.schedule.ScheduleGenerator;

import java.math.BigDecimal;
import java.math.MathContext;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Stateless generator of immutable {@link CashFlow} schedules for {@link FixedRateBond},
 * {@link ZeroCouponBond}, and {@link AmortizingBond} instruments.
 *
 * <p>Formulas:</p>
 * <ul>
 *   <li>Coupon cash flow for period {@code [start, end]}:
 *       {@code outstandingPrincipal * couponRate * yearFraction(start, end)}.</li>
 *   <li>Fixed-rate bullet bond: repays full {@code faceValue} on the final coupon date.</li>
 *   <li>Amortizing bond: repays scheduled {@link PrincipalRepayment} amounts tied to coupon dates,
 *       reducing {@code outstandingPrincipal} after each repayment.</li>
 *   <li>Zero-coupon bond: single redemption of {@code faceValue} at adjusted maturity with zero coupon.</li>
 * </ul>
 */
public final class CashFlowGenerator {

    private static final MathContext MC = MathContext.DECIMAL128;

    private CashFlowGenerator() {
    }

    /**
     * Generates the immutable list of cash flows for {@code bond}, resolving its
     * day-count convention and calendar from {@link DayCountRegistry} and {@link CalendarRegistry}.
     *
     * @param bond bond instrument (non-null)
     * @return immutable list of {@link CashFlow} entries in chronological order
     */
    public static List<CashFlow> generate(Bond bond) {
        if (bond == null) {
            throw new InvalidBondException("bond must not be null.");
        }
        DayCountConvention dayCount = DayCountRegistry.resolve(bond.dayCountConvention());
        BusinessCalendar calendar = CalendarRegistry.resolve(bond.calendarReference());
        return generate(bond, dayCount, calendar);
    }

    /**
     * Generates the immutable list of cash flows for {@code bond} using explicit
     * {@link DayCountConvention} and {@link BusinessCalendar} strategies.
     *
     * @param bond bond instrument (non-null)
     * @param dayCount day-count convention strategy (non-null)
     * @param calendar business calendar (non-null)
     * @return immutable list of {@link CashFlow} entries in chronological order
     * @throws InvalidBondException if any input is null or amortization dates do not align with coupon dates
     */
    public static List<CashFlow> generate(Bond bond, DayCountConvention dayCount, BusinessCalendar calendar) {
        if (bond == null || dayCount == null || calendar == null) {
            throw new InvalidBondException("bond, dayCount, and calendar must not be null.");
        }

        return switch (bond) {
            case ZeroCouponBond zero -> {
                LocalDate redemptionDate = calendar.adjust(zero.maturityDate(), zero.businessDayConvention());
                yield List.of(CashFlow.of(redemptionDate, BigDecimal.ZERO, zero.faceValue()));
            }
            case FixedRateBond fixed -> {
                CouponSchedule schedule = buildSchedule(fixed, calendar);
                LocalDate finalDate = schedule.periods().getLast().paymentDate();
                Map<LocalDate, BigDecimal> principalMap = Map.of(finalDate, fixed.faceValue());
                yield buildCouponFlows(schedule, fixed.faceValue(), fixed.couponRate(), dayCount, principalMap);
            }
            case AmortizingBond amortizing -> {
                CouponSchedule schedule = buildSchedule(amortizing, calendar);
                Map<LocalDate, BigDecimal> principalMap = mapAmortizingPrincipal(schedule, amortizing);
                yield buildCouponFlows(
                        schedule, amortizing.faceValue(), amortizing.couponRate(), dayCount, principalMap);
            }
        };
    }

    private static CouponSchedule buildSchedule(Bond bond, BusinessCalendar calendar) {
        return ScheduleGenerator.generate(
                bond.issueDate(),
                bond.maturityDate(),
                bond.frequency(),
                bond.businessDayConvention(),
                calendar,
                bond.endOfMonth(),
                bond.stubConvention());
    }

    private static Map<LocalDate, BigDecimal> mapAmortizingPrincipal(
            CouponSchedule schedule, AmortizingBond amortizing) {
        Set<LocalDate> couponDates = new HashSet<>(schedule.paymentDates());
        Map<LocalDate, BigDecimal> principalMap = new HashMap<>();
        for (PrincipalRepayment repayment : amortizing.principalRepayments()) {
            if (!couponDates.contains(repayment.paymentDate())) {
                throw new InvalidBondException(
                        "Amortization paymentDate (" + repayment.paymentDate()
                                + ") is not a scheduled coupon payment date.");
            }
            principalMap.put(repayment.paymentDate(), repayment.principalAmount());
        }
        return principalMap;
    }

    private static List<CashFlow> buildCouponFlows(
            CouponSchedule schedule,
            BigDecimal initialFace,
            BigDecimal couponRate,
            DayCountConvention dayCount,
            Map<LocalDate, BigDecimal> principalByDate) {

        List<CashFlow> flows = new ArrayList<>(schedule.periods().size());
        BigDecimal outstanding = initialFace;
        for (CouponPeriod period : schedule.periods()) {
            BigDecimal fraction = dayCount.yearFraction(period.accrualStartDate(), period.accrualEndDate());
            BigDecimal coupon = outstanding.multiply(couponRate, MC).multiply(fraction, MC);
            BigDecimal principal = principalByDate.getOrDefault(period.paymentDate(), BigDecimal.ZERO);
            flows.add(CashFlow.of(period.paymentDate(), coupon, principal));
            outstanding = outstanding.subtract(principal);
        }
        return List.copyOf(flows);
    }
}
