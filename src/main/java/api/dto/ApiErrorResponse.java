package api.dto;

import java.util.List;

public record ApiErrorResponse(String status, String code, String message, List<String> details) {
    public ApiErrorResponse { details = details == null ? List.of() : List.copyOf(details); }
}
