package core.pricing;

import core.calendar.BusinessCalendar;
import core.calendar.CalendarRegistry;
import core.cashflow.CashFlow;
import core.cashflow.CashFlowGenerator;
import core.daycount.DayCountConvention;
import core.daycount.DayCountRegistry;
import core.instrument.Bond;
import core.instrument.InvalidBondException;
import core.instrument.ZeroCouponBond;
import core.schedule.CouponPeriod;
import core.schedule.CouponSchedule;
import core.schedule.ScheduleGenerator;

import java.math.BigDecimal;
import java.math.MathContext;
import java.time.LocalDate;
import java.util.List;

/**
 * Stateless bond pricing engine computing dirty present value using {@link BigDecimal}
 * arithmetic as the single calculation path.
 *
 * <p><strong>Pricing Formula &amp; Compounding Assumption:</strong></p>
 * <p>Assumes periodic discrete compounding at frequency {@code f} ({@code 1, 2, 4, or 12}
 * periods per year) with annual nominal yield {@code y} such that {@code 1 + y / f > 0}.</p>
 * <p>For coupon-bearing bonds ({@code FixedRateBond} and {@code AmortizingBond}), cash flows with
 * {@code paymentDate <= settlementDate} are excluded and each remaining payment time is accumulated
 * period by period using the bond's {@link DayCountConvention}:</p>
 * <pre>
 * T_1 = yearFraction(settlementDate, couponDate_1)
 * T_k = T_(k-1) + yearFraction(couponDate_(k-1), couponDate_k)
 * dirtyPrice = sum_{k=1..N} CF_k / (1 + y / f)^(f * T_k)
 * </pre>
 * <p>This date-based time convention applies the selected day count to every payment interval and compounds
 * at frequency {@code f}. It replaces the earlier {@code w + k - 1} shortcut, which assumed each full
 * coupon period was exactly {@code 1/f} years; that assumption fails for actual-day conventions and
 * irregular leap-year or end-of-month periods. The reported {@code periodFractionRemaining} remains the
 * fraction of the current coupon period used for settlement reporting.</p>
 * <p>For {@link ZeroCouponBond}, the existing redemption discount remains
 * {@code (1 + y / f)^(-f * yearFraction(settlementDate, redemptionDate))}.</p>
 */
public final class BondPricer {

    private static final MathContext MC = MathContext.DECIMAL128;

    private BondPricer() {
    }

    /**
     * Prices {@code bond} at the given annual nominal {@code yield}, resolving the bond's
     * day-count convention and calendar via {@link DayCountRegistry} and {@link CalendarRegistry}.
     *
     * @param bond immutable bond instrument (non-null)
     * @param yield annual nominal yield as a decimal (e.g. {@code 0.08} for 8%)
     * @return immutable {@link BondPriceResult}
     * @throws InvalidBondException if {@code bond} or {@code yield} is null or {@code 1 + yield / f <= 0}
     */
    public static BondPriceResult price(Bond bond, BigDecimal yield) {
        if (bond == null) {
            throw new InvalidBondException("bond must not be null.");
        }
        DayCountConvention dayCount = DayCountRegistry.resolve(bond.dayCountConvention());
        BusinessCalendar calendar = CalendarRegistry.resolve(bond.calendarReference());
        return price(bond, yield, dayCount, calendar);
    }

    /**
     * Prices {@code bond} at the given annual nominal {@code yield} using explicit
     * {@link DayCountConvention} and {@link BusinessCalendar} strategies.
     *
     * @param bond immutable bond instrument (non-null)
     * @param yield annual nominal yield as a decimal
     * @param dayCount day-count convention strategy (non-null)
     * @param calendar business calendar (non-null)
     * @return immutable {@link BondPriceResult}
     * @throws InvalidBondException if any argument is null, {@code 1 + yield / f <= 0}, or no future cash flows remain
     */
    public static BondPriceResult price(
            Bond bond,
            BigDecimal yield,
            DayCountConvention dayCount,
            BusinessCalendar calendar) {

        if (bond == null || yield == null || dayCount == null || calendar == null) {
            throw new InvalidBondException("bond, yield, dayCount, and calendar must not be null.");
        }

        BigDecimal frequency = BigDecimal.valueOf(bond.frequency().periodsPerYear());
        BigDecimal compoundingBase = BigDecimal.ONE.add(yield.divide(frequency, MC), MC);
        if (compoundingBase.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidBondException(
                    "Invalid yield (" + yield + "): 1 + y/f must be strictly positive.");
        }

        LocalDate settlement = bond.settlementDate();
        List<CashFlow> remainingFlows = CashFlowGenerator.generate(bond, dayCount, calendar).stream()
                .filter(cf -> cf.paymentDate().isAfter(settlement))
                .toList();

        if (remainingFlows.isEmpty()) {
            throw new InvalidBondException("No future cash flows remain after settlementDate " + settlement);
        }

        BigDecimal w = computeRemainingPeriodFraction(bond, settlement, remainingFlows.getFirst(), dayCount, calendar, frequency);

        List<DiscountedCashFlow> discounted;
        if (bond instanceof ZeroCouponBond) {
            discounted = discountFlows(remainingFlows, w, frequency, compoundingBase);
        } else {
            discounted = discountCouponFlowsByDayCount(
                    remainingFlows, settlement, dayCount, frequency, compoundingBase);
        }
        BigDecimal dirtyPrice = discounted.stream().map(DiscountedCashFlow::presentValue)
                .reduce(BigDecimal.ZERO, (a, b) -> a.add(b, MC));
        return new BondPriceResult(dirtyPrice, yield, settlement, w, remainingFlows.size());
    }

    /**
     * Returns the present value, period exponent, and time in years for each future cash flow.
     * This is the common discounting path used by price and risk calculations; it assumes
     * the same periodic compounding and settlement conventions as {@link #price(Bond, BigDecimal)}.
     * @param bond immutable bond instrument
     * @param yield annual nominal yield
     * @return immutable discounted cash-flow list in chronological order
     */
    public static List<DiscountedCashFlow> discountedCashFlows(Bond bond, BigDecimal yield) {
        if (bond == null || yield == null) throw new InvalidBondException("bond and yield must not be null.");
        DayCountConvention dc = DayCountRegistry.resolve(bond.dayCountConvention());
        BusinessCalendar cal = CalendarRegistry.resolve(bond.calendarReference());
        BigDecimal frequency = BigDecimal.valueOf(bond.frequency().periodsPerYear());
        BigDecimal base = BigDecimal.ONE.add(yield.divide(frequency, MC), MC);
        if (base.signum() <= 0) throw new InvalidBondException("Invalid yield: 1 + y/f must be positive.");
        List<CashFlow> future = CashFlowGenerator.generate(bond, dc, cal).stream()
                .filter(cf -> cf.paymentDate().isAfter(bond.settlementDate())).toList();
        if (future.isEmpty()) throw new InvalidBondException("No future cash flows remain.");
        BigDecimal w = computeRemainingPeriodFraction(bond, bond.settlementDate(), future.getFirst(), dc, cal, frequency);
        if (bond instanceof ZeroCouponBond) {
            return discountFlows(future, w, frequency, base);
        }
        return discountCouponFlowsByDayCount(
                future, bond.settlementDate(), dc, frequency, base);
    }

    private static List<DiscountedCashFlow> discountFlows(List<CashFlow> flows, BigDecimal w,
                                                            BigDecimal frequency, BigDecimal base) {
        java.util.ArrayList<DiscountedCashFlow> result = new java.util.ArrayList<>(flows.size());
        for (int i = 0; i < flows.size(); i++) {
            BigDecimal exponent = w.add(BigDecimal.valueOf(i), MC);
            BigDecimal pv = flows.get(i).totalAmount()
                    .divide(BigDecimalMath.pow(base, exponent, MC), MC);
            result.add(new DiscountedCashFlow(flows.get(i), exponent,
                    exponent.divide(frequency, MC), pv));
        }
        return List.copyOf(result);
    }

    private static List<DiscountedCashFlow> discountCouponFlowsByDayCount(
            List<CashFlow> flows,
            LocalDate settlement,
            DayCountConvention dayCount,
            BigDecimal frequency,
            BigDecimal base) {
        java.util.ArrayList<DiscountedCashFlow> result = new java.util.ArrayList<>(flows.size());
        LocalDate previousPaymentDate = settlement;
        BigDecimal cumulativeTimeYears = BigDecimal.ZERO;

        for (CashFlow flow : flows) {
            BigDecimal intervalYears = dayCount.yearFraction(previousPaymentDate, flow.paymentDate());
            cumulativeTimeYears = cumulativeTimeYears.add(intervalYears, MC);
            BigDecimal exponent = cumulativeTimeYears.multiply(frequency, MC);
            BigDecimal presentValue = flow.totalAmount()
                    .divide(BigDecimalMath.pow(base, exponent, MC), MC);

            result.add(new DiscountedCashFlow(flow, exponent, cumulativeTimeYears, presentValue));
            previousPaymentDate = flow.paymentDate();
        }

        return List.copyOf(result);
    }

    private static BigDecimal computeRemainingPeriodFraction(
            Bond bond,
            LocalDate settlement,
            CashFlow nextCashFlow,
            DayCountConvention dayCount,
            BusinessCalendar calendar,
            BigDecimal frequency) {

        if (bond instanceof ZeroCouponBond) {
            BigDecimal yearsRemaining = dayCount.yearFraction(settlement, nextCashFlow.paymentDate());
            return yearsRemaining.multiply(frequency, MC);
        }

        CouponSchedule schedule = ScheduleGenerator.generate(
                bond.issueDate(),
                bond.maturityDate(),
                bond.frequency(),
                bond.businessDayConvention(),
                calendar,
                bond.endOfMonth(),
                bond.stubConvention());

        CouponPeriod currentPeriod = schedule.currentPeriod(settlement)
                .orElseThrow(() -> new InvalidBondException(
                        "Settlement date " + settlement + " does not fall within any coupon period."));

        BigDecimal fullPeriodFraction = dayCount.yearFraction(
                currentPeriod.accrualStartDate(), currentPeriod.accrualEndDate());
        BigDecimal remainingFraction = dayCount.yearFraction(
                settlement, currentPeriod.accrualEndDate());

        return remainingFraction.divide(fullPeriodFraction, MC);
    }
}

