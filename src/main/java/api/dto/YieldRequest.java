package api.dto;

import core.solver.PriceBasis;
import java.math.BigDecimal;

public record YieldRequest(BondRequest bond, BigDecimal price, PriceBasis basis) { }
