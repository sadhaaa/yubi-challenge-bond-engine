package api.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record BondRequest(
        String bondType,
        BigDecimal faceValue,
        BigDecimal couponRate,
        Integer couponFrequency,
        LocalDate issueDate,
        LocalDate settlementDate,
        LocalDate maturityDate,
        String dayCountConvention,
        String businessDayConvention,
        String calendar,
        Boolean endOfMonth,
        String stubConvention,
        List<RepaymentRequest> principalRepayments) {

    public BondRequest {
        principalRepayments = principalRepayments == null ? null : List.copyOf(principalRepayments);
    }

    public record RepaymentRequest(LocalDate paymentDate, BigDecimal principalAmount) { }
}
