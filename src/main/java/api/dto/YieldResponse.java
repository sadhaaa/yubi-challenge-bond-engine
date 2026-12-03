package api.dto;

import java.math.BigDecimal;

public record YieldResponse(String status, BigDecimal yield, String method, int iterations) { }
