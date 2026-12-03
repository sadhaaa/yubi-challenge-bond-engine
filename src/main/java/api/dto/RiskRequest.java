package api.dto;

import java.math.BigDecimal;

public record RiskRequest(BondRequest bond, BigDecimal yield) { }
