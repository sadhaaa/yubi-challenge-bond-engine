package api.service;

import api.exception.ApiRequestException;
import java.util.Locale;

/** Calculation mode for the price endpoints: the BigDecimal reference path or the double fast path. */
public enum CalcMode {
    REFERENCE("reference"),
    FAST("fast");

    private final String label;

    CalcMode(String label) { this.label = label; }

    /** Returns the lowercase label used in the X-Calc-Mode header. */
    public String label() { return label; }

    /**
     * Resolves a query-parameter value to a mode, case-insensitively.
     * Null or blank defaults to {@link #REFERENCE}; any other value is rejected.
     */
    public static CalcMode from(String value) {
        if (value == null || value.isBlank()) return REFERENCE;
        return switch (value.trim().toLowerCase(Locale.ROOT)) {
            case "reference" -> REFERENCE;
            case "fast" -> FAST;
            default -> throw new ApiRequestException("mode must be 'reference' or 'fast'");
        };
    }
}
