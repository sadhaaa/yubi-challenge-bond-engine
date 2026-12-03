package core.instrument;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Shared validation helpers for immutable bond instrument constructors.
 */
final class BondValidation {

    private BondValidation() {
    }

    static String requireNonBlank(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new InvalidBondException(fieldName + " must not be null or blank.");
        }
        return value.trim();
    }

    static <T> T requireNonNull(T value, String fieldName) {
        if (value == null) {
            throw new InvalidBondException(fieldName + " must not be null.");
        }
        return value;
    }

    static void validateCommon(
            BigDecimal faceValue,
            BigDecimal couponRate,
            CouponFrequency frequency,
            LocalDate issueDate,
            LocalDate maturityDate,
            LocalDate settlementDate,
            String dayCountConvention,
            BusinessDayConvention businessDayConvention,
            String calendarReference,
            StubConvention stubConvention) {

        requireNonNull(faceValue, "faceValue");
        requireNonNull(couponRate, "couponRate");
        requireNonNull(frequency, "frequency");
        requireNonNull(issueDate, "issueDate");
        requireNonNull(maturityDate, "maturityDate");
        requireNonNull(settlementDate, "settlementDate");
        requireNonBlank(dayCountConvention, "dayCountConvention");
        requireNonNull(businessDayConvention, "businessDayConvention");
        requireNonBlank(calendarReference, "calendarReference");
        requireNonNull(stubConvention, "stubConvention");

        if (faceValue.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidBondException("faceValue must be strictly positive, got: " + faceValue);
        }
        if (couponRate.compareTo(BigDecimal.ZERO) < 0) {
            throw new InvalidBondException("couponRate must be non-negative, got: " + couponRate);
        }
        if (settlementDate.isBefore(issueDate)) {
            throw new InvalidBondException(
                    "settlementDate (" + settlementDate + ") must not be before issueDate (" + issueDate + ").");
        }
        if (!maturityDate.isAfter(settlementDate)) {
            throw new InvalidBondException(
                    "maturityDate (" + maturityDate + ") must be strictly after settlementDate (" + settlementDate + ").");
        }
    }

    static List<PrincipalRepayment> validateAmortization(
            BigDecimal faceValue,
            LocalDate issueDate,
            LocalDate maturityDate,
            List<PrincipalRepayment> repayments) {

        requireNonNull(repayments, "principalRepayments");
        if (repayments.isEmpty()) {
            throw new InvalidBondException("principalRepayments must not be empty for an amortizing bond.");
        }

        List<PrincipalRepayment> copy = List.copyOf(repayments);
        BigDecimal sum = BigDecimal.ZERO;
        LocalDate previousDate = null;
        Set<LocalDate> seenDates = new HashSet<>();

        for (PrincipalRepayment repayment : copy) {
            requireNonNull(repayment, "principalRepayment element");
            LocalDate date = repayment.paymentDate();
            if (!date.isAfter(issueDate) || date.isAfter(maturityDate)) {
                throw new InvalidBondException(
                        "Amortization paymentDate (" + date + ") must be within (issueDate, maturityDate].");
            }
            if (!seenDates.add(date)) {
                throw new InvalidBondException("Duplicate amortization paymentDate: " + date);
            }
            if (previousDate != null && !date.isAfter(previousDate)) {
                throw new InvalidBondException("principalRepayments must be ordered strictly ascending by paymentDate.");
            }
            previousDate = date;
            sum = sum.add(repayment.principalAmount());
        }

        if (sum.compareTo(faceValue) != 0) {
            throw new InvalidBondException(
                    "Amortization principal repayments sum (" + sum + ") must equal faceValue (" + faceValue + ").");
        }
        return copy;
    }
}
