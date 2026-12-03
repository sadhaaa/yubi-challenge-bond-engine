package api.dto;

import java.math.BigDecimal;

public record RiskResponse(String status, BigDecimal macaulayDuration, BigDecimal modifiedDuration,
                           BigDecimal convexity, BigDecimal dv01) { }
