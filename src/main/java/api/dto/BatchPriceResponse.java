package api.dto;

import java.math.BigDecimal;
import java.util.List;

public record BatchPriceResponse(String status, List<Item> items) {
    public BatchPriceResponse { items = List.copyOf(items); }
    public record Item(int index, String status, BigDecimal dirtyPrice, BigDecimal cleanPrice,
                       BigDecimal accruedInterest, String error) { }
}
