package core.calendar;

import core.instrument.BondEngineException;

/**
 * Thrown when a holiday calendar data file cannot be read or contains invalid date records.
 */
public class CalendarDataException extends BondEngineException {

    /**
     * Constructs a {@code CalendarDataException} with a detail message.
     *
     * @param message error description
     */
    public CalendarDataException(String message) {
        super(message);
    }

    /**
     * Constructs a {@code CalendarDataException} with a detail message and cause.
     *
     * @param message error description
     * @param cause underlying I/O or parse exception
     */
    public CalendarDataException(String message, Throwable cause) {
        super(message, cause);
    }
}
