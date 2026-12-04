package api.dto;

import java.math.BigDecimal;

public record CurvePriceResponse(String status, BigDecimal dirtyPrice, BigDecimal cleanPrice,
                                 BigDecimal accruedInterest, boolean extrapolated) { }
