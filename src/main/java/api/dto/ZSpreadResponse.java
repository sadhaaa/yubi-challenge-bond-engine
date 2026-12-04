package api.dto;

import java.math.BigDecimal;

public record ZSpreadResponse(String status, BigDecimal zSpread, String method, int iterations) { }
