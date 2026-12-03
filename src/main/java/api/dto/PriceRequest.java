package api.dto;

import java.math.BigDecimal;

public record PriceRequest(BondRequest bond, BigDecimal yield) { }
