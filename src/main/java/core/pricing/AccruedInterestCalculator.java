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

/** Stateless accrued-interest calculation using the bond coupon schedule and day-count convention. */
public final class AccruedInterestCalculator {
    private static final MathContext MC = MathContext.DECIMAL128;
    private AccruedInterestCalculator() {}

    /**
     * Computes coupon accrued since the previous coupon date as current coupon times
     * convention dayCount(previous, settlement) / dayCount(previous, next). Assumes
     * coupon accrual is linear within the current coupon period; on a coupon date it is zero.
     * @param bond bond instrument and settlement definition
     * @return accrued interest in currency units
     */
    public static BigDecimal accruedInterest(Bond bond) {
        if (bond == null) throw new InvalidBondException("bond must not be null.");
        if (bond instanceof ZeroCouponBond) return BigDecimal.ZERO;
        DayCountConvention dc = DayCountRegistry.resolve(bond.dayCountConvention());
        BusinessCalendar cal = CalendarRegistry.resolve(bond.calendarReference());
        CouponSchedule schedule = ScheduleGenerator.generate(bond.issueDate(), bond.maturityDate(),
                bond.frequency(), bond.businessDayConvention(), cal, bond.endOfMonth(), bond.stubConvention());
        LocalDate settlement = bond.settlementDate();
        CouponPeriod period = schedule.currentPeriod(settlement).orElseThrow(() ->
                new InvalidBondException("Settlement date is outside a coupon period: " + settlement));
        long whole = dc.dayCount(period.accrualStartDate(), period.accrualEndDate());
        if (whole == 0) throw new InvalidBondException("Coupon period has zero day count.");
        long elapsed = dc.dayCount(period.accrualStartDate(), settlement);
        List<CashFlow> flows = CashFlowGenerator.generate(bond, dc, cal);
        BigDecimal coupon = flows.stream().filter(cf -> cf.paymentDate().equals(period.paymentDate()))
                .map(CashFlow::couponAmount).findFirst()
                .orElseThrow(() -> new InvalidBondException("Current coupon cash flow is missing."));
        BigDecimal accrued = coupon.multiply(BigDecimal.valueOf(elapsed), MC)
                .divide(BigDecimal.valueOf(whole), MC);
        return accrued.signum() == 0 ? BigDecimal.ZERO : accrued;
    }
}
