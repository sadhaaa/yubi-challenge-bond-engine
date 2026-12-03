package core.calendar;

import core.instrument.InvalidBondException;

import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Resolves calendar references (such as {@code "WEEKEND_ONLY"} or {@code "SAMPLE_HOLIDAYS"})
 * to {@link BusinessCalendar} instances.
 */
public final class CalendarRegistry {

    private static final Path DEFAULT_DATA_DIR = Path.of("data");
    private static final Map<String, BusinessCalendar> REGISTERED = new ConcurrentHashMap<>();

    static {
        REGISTERED.put(WeekendOnlyCalendar.NAME, WeekendOnlyCalendar.INSTANCE);
    }

    private CalendarRegistry() {
    }

    /**
     * Resolves a calendar reference string to a {@link BusinessCalendar}.
     *
     * <p>Supports {@code "WEEKEND_ONLY"}, {@code "SAMPLE_HOLIDAYS"} (loaded from
     * {@code data/sample_holidays.csv}), registered custom calendars, or a relative
     * file path inside {@code data/}.</p>
     *
     * @param calendarReference calendar identifier or data file name/path
     * @return resolved {@link BusinessCalendar}
     * @throws InvalidBondException if {@code calendarReference} is null or blank
     * @throws CalendarDataException if the referenced holiday file does not exist or is invalid
     */
    public static BusinessCalendar resolve(String calendarReference) {
        if (calendarReference == null || calendarReference.isBlank()) {
            throw new InvalidBondException("calendarReference must not be null or blank.");
        }
        String trimmed = calendarReference.trim();
        String key = trimmed.toUpperCase(Locale.ROOT);
        BusinessCalendar cached = REGISTERED.get(key);
        if (cached != null) {
            return cached;
        }
        if ("SAMPLE_HOLIDAYS".equals(key)) {
            return HolidayCalendar.fromFile("SAMPLE_HOLIDAYS", DEFAULT_DATA_DIR.resolve("sample_holidays.csv"));
        }
        Path directPath = Path.of(trimmed);
        if (directPath.toFile().exists()) {
            return HolidayCalendar.fromFile(trimmed, directPath);
        }
        Path dataPath = DEFAULT_DATA_DIR.resolve(trimmed);
        return HolidayCalendar.fromFile(trimmed, dataPath);
    }

    /**
     * Registers a {@link BusinessCalendar} under its {@link BusinessCalendar#name()}.
     *
     * @param calendar calendar instance to register
     */
    public static void register(BusinessCalendar calendar) {
        if (calendar == null || calendar.name() == null || calendar.name().isBlank()) {
            throw new InvalidBondException("calendar and calendar.name() must not be null or blank.");
        }
        REGISTERED.put(calendar.name().trim().toUpperCase(Locale.ROOT), calendar);
    }
}
