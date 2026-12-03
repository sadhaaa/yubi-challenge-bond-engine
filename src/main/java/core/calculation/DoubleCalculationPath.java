package core.calculation;
import core.calendar.BusinessCalendar;
import core.calendar.CalendarRegistry;
import core.cashflow.CashFlow;
import core.cashflow.CashFlowGenerator;
import core.daycount.DayCountConvention;
import core.daycount.DayCountRegistry;
import core.instrument.Bond;
import core.instrument.AmortizingBond;
import core.instrument.InvalidBondException;
import core.instrument.ZeroCouponBond;
import core.pricing.AccruedInterestCalculator;
import core.schedule.CouponPeriod;
import core.schedule.CouponSchedule;
import core.schedule.ScheduleGenerator;
import java.util.List;
/**
 * IEEE-754 fast calculation path for prices, accrued interest and risk measures.
 * It follows the same cash flows and exponents as the BigDecimal reference path; agreement
 * is defined as absolute error at most {@link CalculationPathAgreement#ABSOLUTE_TOLERANCE}
 * for finite outputs on ordinary market inputs. It does not change the reference path.
 */
public final class DoubleCalculationPath implements BondCalculationPath {
    private record Values(double price,double macaulay,double modified,double convexity,double dv01) {}
    /** Prices by summing cash-flow present values using Math.pow and double arithmetic. */
    public double dirtyPrice(Bond b,double y){return values(b,y).price;}
    /** Computes accrued interest using convention day counts and the current period coupon. */
    public double accruedInterest(Bond b){
        if(b==null)throw new InvalidBondException("bond is required.");
        if(b instanceof ZeroCouponBond)return 0.0;
        DayCountConvention dc=DayCountRegistry.resolve(b.dayCountConvention()); BusinessCalendar cal=CalendarRegistry.resolve(b.calendarReference());
        CouponSchedule sc=ScheduleGenerator.generate(b.issueDate(),b.maturityDate(),b.frequency(),b.businessDayConvention(),cal,b.endOfMonth(),b.stubConvention());
        CouponPeriod p=sc.currentPeriod(b.settlementDate()).orElseThrow(()->new InvalidBondException("Settlement outside coupon period."));
        long whole=dc.dayCount(p.accrualStartDate(),p.accrualEndDate()), elapsed=dc.dayCount(p.accrualStartDate(),b.settlementDate());
        if(whole==0)throw new InvalidBondException("Coupon period has zero day count.");
        double outstanding=b.faceValue().doubleValue();
        if(b instanceof AmortizingBond amortizing) for(var repayment:amortizing.principalRepayments()) if(repayment.paymentDate().isBefore(p.paymentDate())) outstanding-=repayment.principalAmount().doubleValue();
        double coupon=outstanding*b.couponRate().doubleValue()*dc.yearFraction(p.accrualStartDate(),p.accrualEndDate()).doubleValue();
        return coupon*((double)elapsed/(double)whole);
    }
    /** Converts dirty to clean with double arithmetic. */
    public double cleanPrice(Bond b,double p){return p-accruedInterest(b);}
    /** Converts clean to dirty with double arithmetic. */
    public double dirtyPriceFromClean(Bond b,double p){return p+accruedInterest(b);}
    /** Returns Macaulay duration in years. */
    public double macaulayDuration(Bond b,double y){return values(b,y).macaulay;}
    /** Returns modified duration in years. */
    public double modifiedDuration(Bond b,double y){return values(b,y).modified;}
    /** Returns periodic-compounding convexity. */
    public double convexity(Bond b,double y){return values(b,y).convexity;}
    /** Returns DV01. */
    public double dv01(Bond b,double y){return values(b,y).dv01;}
    private Values values(Bond b,double y){
        if(b==null||!Double.isFinite(y))throw new InvalidBondException("bond and finite yield are required.");
        int f=b.frequency().periodsPerYear(); double base=1.0+y/f;
        if(base<=0)throw new InvalidBondException("Invalid yield: 1 + y/f must be positive.");
        DayCountConvention dc=DayCountRegistry.resolve(b.dayCountConvention()); BusinessCalendar cal=CalendarRegistry.resolve(b.calendarReference());
        List<CashFlow> all=CashFlowGenerator.generate(b,dc,cal), flows=all.stream().filter(cf->cf.paymentDate().isAfter(b.settlementDate())).toList();
        if(flows.isEmpty())throw new InvalidBondException("No future cash flows remain.");
        double w;
        if(b instanceof ZeroCouponBond){w=f*dc.yearFraction(b.settlementDate(),flows.getFirst().paymentDate()).doubleValue();}
        else {CouponSchedule sc=ScheduleGenerator.generate(b.issueDate(),b.maturityDate(),b.frequency(),b.businessDayConvention(),cal,b.endOfMonth(),b.stubConvention());
            CouponPeriod p=sc.currentPeriod(b.settlementDate()).orElseThrow(()->new InvalidBondException("Settlement outside coupon period."));
            w=dc.yearFraction(b.settlementDate(),p.accrualEndDate()).doubleValue()/dc.yearFraction(p.accrualStartDate(),p.accrualEndDate()).doubleValue();}
        double price=0, wt=0, cn=0;
        for(int i=0;i<flows.size();i++){double n=w+i,pv=flows.get(i).totalAmount().doubleValue()/Math.pow(base,n);price+=pv;wt+=pv*n/f;cn+=pv*n*(n+1)/(f*f*base*base);}
        double mac=wt/price, mod=mac/base, conv=cn/price;
        return new Values(price,mac,mod,conv,mod*price*0.0001);
    }
}



