package api;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import com.jayway.jsonpath.JsonPath;
import java.math.BigDecimal;
import java.math.BigInteger;
import org.springframework.test.web.servlet.ResultMatcher;

/** Test helpers for numeric assertions against MockMvc JSON responses. */
public final class JsonResponseAssertions {
    private JsonResponseAssertions() { }

    /**
     * Reads {@code path} from the JSON response body, accepts any {@link Number},
     * and asserts it is within {@code tolerance} of {@code expected}.
     */
    public static ResultMatcher jsonNumberCloseTo(String path, double expected, double tolerance) {
        return result -> {
            Object raw = JsonPath.read(result.getResponse().getContentAsString(), path);
            Number number = assertInstanceOf(Number.class, raw,
                    () -> "Expected numeric JSON value at " + path + " but was " + raw);
            BigDecimal actual = toBigDecimal(number, path);
            BigDecimal diff = actual.subtract(BigDecimal.valueOf(expected)).abs();
            BigDecimal tol = BigDecimal.valueOf(tolerance);
            assertTrue(diff.compareTo(tol) <= 0,
                    () -> "JSON path " + path + ": expected within " + tol
                            + " of " + expected + " but was " + actual);
        };
    }

    private static BigDecimal toBigDecimal(Number number, String path) {
        if (number instanceof BigDecimal bd) {
            return bd;
        }
        if (number instanceof BigInteger bi) {
            return new BigDecimal(bi);
        }
        if (number instanceof Long || number instanceof Integer || number instanceof Short || number instanceof Byte) {
            return BigDecimal.valueOf(number.longValue());
        }
        double value = number.doubleValue();
        if (!Double.isFinite(value)) {
            fail("Expected finite numeric JSON value at " + path + " but was " + number);
        }
        return BigDecimal.valueOf(value);
    }
}
