package api.dto;

import java.math.BigDecimal;

public record CurvePointDto(BigDecimal tenorYears, BigDecimal zeroRate) { }
