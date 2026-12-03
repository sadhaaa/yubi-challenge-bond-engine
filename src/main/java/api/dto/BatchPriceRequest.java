package api.dto;

import java.util.List;

public record BatchPriceRequest(List<PriceRequest> items) {
    public BatchPriceRequest {
        items = items == null ? null : List.copyOf(items);
    }
}
