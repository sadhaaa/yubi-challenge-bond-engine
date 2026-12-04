package api.service;

import api.dto.BondRequest;
import api.dto.CurvePointDto;
import api.exception.ApiRequestException;
import core.calendar.CalendarRegistry;
import core.curve.ZeroCurve;
import core.daycount.DayCountRegistry;
import core.instrument.AmortizingBond;
import core.instrument.Bond;
import core.instrument.BusinessDayConvention;
import core.instrument.CouponFrequency;
import core.instrument.FixedRateBond;
import core.instrument.PrincipalRepayment;
import core.instrument.StubConvention;
import core.instrument.ZeroCouponBond;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Component;

@Component
public class BondRequestMapper {
    private static final String DAY_COUNTS = "[30/360US, 30E/360, ACT/360, ACT/365F, ACT/ACT-ISDA]";
    private static final String BUSINESS_DAYS = "[UNADJUSTED, FOLLOWING, MODIFIED_FOLLOWING, PRECEDING]";

    public Bond toBond(BondRequest request) {
        if (request == null) throw new ApiRequestException("bond is required");
        required(request.bondType(), "bondType");
        required(request.faceValue(), "faceValue");
        required(request.couponRate(), "couponRate");
        required(request.couponFrequency(), "couponFrequency");
        required(request.issueDate(), "issueDate");
        required(request.settlementDate(), "settlementDate");
        required(request.maturityDate(), "maturityDate");
        required(request.dayCountConvention(), "dayCountConvention");
        required(request.businessDayConvention(), "businessDayConvention");
        required(request.calendar(), "calendar");
        if (request.faceValue().signum() <= 0) throw new ApiRequestException("faceValue must be positive");
        if (request.couponRate().signum() < 0) throw new ApiRequestException("couponRate must be non-negative");
        if (!request.maturityDate().isAfter(request.settlementDate())) {
            throw new ApiRequestException("maturityDate must be after settlementDate");
        }
        CouponFrequency frequency;
        try {
            frequency = CouponFrequency.fromPeriodsPerYear(request.couponFrequency());
        } catch (RuntimeException exception) {
            throw new ApiRequestException("couponFrequency must be one of [1, 2, 4, 12]");
        }
        String dayCount = request.dayCountConvention().trim();
        try {
            DayCountRegistry.resolve(dayCount);
        } catch (RuntimeException exception) {
            throw new ApiRequestException("dayCountConvention is invalid; allowed values: " + DAY_COUNTS);
        }
        BusinessDayConvention businessDayConvention;
        try {
            businessDayConvention = BusinessDayConvention.valueOf(request.businessDayConvention().trim().toUpperCase(Locale.ROOT));
        } catch (RuntimeException exception) {
            throw new ApiRequestException("businessDayConvention is invalid; allowed values: " + BUSINESS_DAYS);
        }
        StubConvention stub = parseStub(request.stubConvention());
        boolean endOfMonth = Boolean.TRUE.equals(request.endOfMonth());
        String calendar = request.calendar().trim();
        try {
            CalendarRegistry.resolve(calendar);
        } catch (RuntimeException exception) {
            throw new ApiRequestException("calendar could not be resolved: " + calendar);
        }
        BigDecimal faceValue = request.faceValue();
        BigDecimal couponRate = request.couponRate();
        return switch (request.bondType().trim().toUpperCase(Locale.ROOT)) {
            case "FIXED_RATE" -> new FixedRateBond(faceValue, couponRate, frequency, request.issueDate(),
                    request.maturityDate(), request.settlementDate(), dayCount, businessDayConvention,
                    calendar, endOfMonth, stub);
            case "ZERO_COUPON" -> {
                if (couponRate.compareTo(BigDecimal.ZERO) != 0) {
                    throw new ApiRequestException("couponRate must be 0 for ZERO_COUPON bonds");
                }
                yield new ZeroCouponBond(faceValue, frequency, request.issueDate(), request.maturityDate(),
                        request.settlementDate(), dayCount, businessDayConvention, calendar);
            }
            case "AMORTIZING" -> new AmortizingBond(faceValue, couponRate, frequency, request.issueDate(),
                    request.maturityDate(), request.settlementDate(), dayCount, businessDayConvention,
                    calendar, endOfMonth, stub, repayments(request.principalRepayments()));
            default -> throw new ApiRequestException("bondType must be one of [FIXED_RATE, ZERO_COUPON, AMORTIZING]");
        };
    }

    private static List<PrincipalRepayment> repayments(List<BondRequest.RepaymentRequest> entries) {
        if (entries == null) throw new ApiRequestException("principalRepayments is required for AMORTIZING bonds");
        return entries.stream().map(entry -> {
            if (entry == null || entry.paymentDate() == null || entry.principalAmount() == null) {
                throw new ApiRequestException("principalRepayments requires paymentDate and principalAmount");
            }
            return new PrincipalRepayment(entry.paymentDate(), entry.principalAmount());
        }).toList();
    }

    private static StubConvention parseStub(String value) {
        if (value == null || value.isBlank()) return StubConvention.SHORT_FIRST;
        try {
            return StubConvention.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new ApiRequestException("stubConvention must be one of [SHORT_FIRST, LONG_FIRST]");
        }
    }

    private static void required(Object value, String field) {
        if (value == null || value instanceof String string && string.isBlank()) {
            throw new ApiRequestException(field + " is required");
        }
    }

    public ZeroCurve toCurve(List<CurvePointDto> points) {
        if (points == null || points.isEmpty()) {
            throw new ApiRequestException("curve is required");
        }
        List<ZeroCurve.Point> curvePoints = points.stream().map(point -> {
            if (point == null || point.tenorYears() == null || point.zeroRate() == null) {
                throw new ApiRequestException("curve points require tenorYears and zeroRate");
            }
            return new ZeroCurve.Point(point.tenorYears(), point.zeroRate());
        }).toList();
        try {
            return new ZeroCurve(curvePoints);
        } catch (IllegalArgumentException exception) {
            throw new ApiRequestException("curve is invalid: " + exception.getMessage());
        }
    }
}
