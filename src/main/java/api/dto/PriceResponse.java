package api.dto;

import java.math.BigDecimal;

public record PriceResponse(String status, BigDecimal dirtyPrice, BigDecimal cleanPrice, BigDecimal accruedInterest) { }
