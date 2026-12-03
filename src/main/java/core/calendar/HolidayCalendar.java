package core.calendar;

import core.instrument.InvalidBondException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Immutable {@link BusinessCalendar} that treats weekends and an external set of
 * holiday dates loaded from a data file under {@code data/} as non-business days.
 *
 * <p>Data file format: UTF-8 lines containing ISO-8601 dates ({@code YYYY-MM-DD}),
 * optionally followed by a comma and description. Blank lines and lines starting
 * with {@code #} are ignored.</p>
 */
public final class HolidayCalendar implements BusinessCalendar {

    private final String name;
    private final Set<LocalDate> holidays;

    /**
     * Creates an immutable {@code HolidayCalendar} from an explicit set of holiday dates.
     *
     * @param name calendar identifier (non-null, non-blank)
     * @param holidays holiday dates (defensively copied; non-null)
     * @throws InvalidBondException if {@code name} is blank or {@code holidays} is null
     */
    public HolidayCalendar(String name, Set<LocalDate> holidays) {
        if (name == null || name.isBlank()) {
            throw new InvalidBondException("Calendar name must not be null or blank.");
        }
        if (holidays == null) {
            throw new InvalidBondException("holidays set must not be null.");
        }
        this.name = name.trim();
        this.holidays = Set.copyOf(holidays);
    }

    /**
     * Loads holiday dates from a UTF-8 file and constructs an immutable {@code HolidayCalendar}.
     *
     * @param name calendar identifier
     * @param filePath path to the holiday data file
     * @return loaded {@link HolidayCalendar}
     * @throws CalendarDataException if the file cannot be read or contains an invalid date line
     */
    public static HolidayCalendar fromFile(String name, Path filePath) {
        if (filePath == null) {
            throw new CalendarDataException("Holiday file path must not be null.");
        }
        if (!Files.exists(filePath)) {
            throw new CalendarDataException("Holiday file not found: " + filePath);
        }
        try {
            List<String> lines = Files.readAllLines(filePath, StandardCharsets.UTF_8);
            Set<LocalDate> parsed = new HashSet<>();
            for (int i = 0; i < lines.size(); i++) {
                String trimmed = lines.get(i).trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                    continue;
                }
                int commaIdx = trimmed.indexOf(',');
                String dateToken = commaIdx >= 0 ? trimmed.substring(0, commaIdx).trim() : trimmed;
                try {
                    parsed.add(LocalDate.parse(dateToken));
                } catch (DateTimeParseException ex) {
                    throw new CalendarDataException(
                            "Invalid ISO date '" + dateToken + "' at line " + (i + 1) + " in " + filePath, ex);
                }
            }
            return new HolidayCalendar(name, parsed);
        } catch (IOException ex) {
            throw new CalendarDataException("Failed to read holiday file: " + filePath, ex);
        }
    }

    @Override
    public String name() {
        return name;
    }

    /**
     * Returns an unmodifiable view of the loaded holiday dates.
     *
     * @return immutable set of holiday dates
     */
    public Set<LocalDate> holidays() {
        return holidays;
    }

    @Override
    public boolean isBusinessDay(LocalDate date) {
        if (date == null) {
            throw new InvalidBondException("date must not be null.");
        }
        return WeekendOnlyCalendar.INSTANCE.isBusinessDay(date) && !holidays.contains(date);
    }
}
