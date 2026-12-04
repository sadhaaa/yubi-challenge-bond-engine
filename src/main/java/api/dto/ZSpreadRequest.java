package api.dto;

import core.solver.PriceBasis;
import java.math.BigDecimal;
import java.util.List;

public record ZSpreadRequest(BondRequest bond, List<CurvePointDto> curve, BigDecimal price, PriceBasis basis) {

    public ZSpreadRequest {
        curve = curve == null ? null : List.copyOf(curve);
    }
}
