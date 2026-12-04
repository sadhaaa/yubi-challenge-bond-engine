package api.dto;

import java.math.BigDecimal;
import java.util.List;

public record CurvePriceRequest(BondRequest bond, List<CurvePointDto> curve, BigDecimal spread) {

    public CurvePriceRequest {
        curve = curve == null ? null : List.copyOf(curve);
    }
}
