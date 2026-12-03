package core.daycount;

import core.instrument.InvalidBondException;

import java.util.Locale;
import java.util.Map;
import java.util.ServiceLoader;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Extensible registry resolving day-count convention names to {@link DayCountConvention}
 * implementations discovered via {@link ServiceLoader}.
 *
 * <p>Adding a new convention requires creating a new {@link DayCountConvention} class
 * and registering it as a service provider without modifying existing registry logic.</p>
 */
public final class DayCountRegistry {

    private static final Map<String, DayCountConvention> CONVENTIONS = new ConcurrentHashMap<>();

    static {
        ServiceLoader<DayCountConvention> loader = ServiceLoader.load(DayCountConvention.class);
        for (DayCountConvention convention : loader) {
            CONVENTIONS.put(normalize(convention.name()), convention);
        }
    }

    private DayCountRegistry() {
    }

    /**
     * Resolves a day-count convention by its identifier (case-insensitive).
     *
     * @param name convention identifier (e.g. {@code "30/360US"}, {@code "30E/360"}, {@code "ACT/360"}, {@code "ACT/365F"}, {@code "ACT/ACT-ISDA"})
     * @return matching {@link DayCountConvention} instance
     * @throws InvalidBondException if {@code name} is null, blank, or unknown
     */
    public static DayCountConvention resolve(String name) {
        if (name == null || name.isBlank()) {
            throw new InvalidBondException("Day-count convention name must not be null or blank.");
        }
        DayCountConvention convention = CONVENTIONS.get(normalize(name));
        if (convention == null) {
            throw new InvalidBondException("Unknown day-count convention: " + name);
        }
        return convention;
    }

    /**
     * Registers a custom {@link DayCountConvention} instance for lookup by {@link DayCountConvention#name()}.
     *
     * @param convention convention instance to register
     */
    public static void register(DayCountConvention convention) {
        if (convention == null || convention.name() == null || convention.name().isBlank()) {
            throw new InvalidBondException("Day-count convention and its name must not be null or blank.");
        }
        CONVENTIONS.put(normalize(convention.name()), convention);
    }

    private static String normalize(String name) {
        return name.trim().toUpperCase(Locale.ROOT);
    }
}
