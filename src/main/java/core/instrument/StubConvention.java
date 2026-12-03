package core.instrument;

/**
 * Convention for handling an irregular (stub) first coupon period when generating schedules
 * backward from maturity.
 */
public enum StubConvention {

    /** Keep a short irregular first period between issue date and the earliest backward-stepped regular date. */
    SHORT_FIRST,
    /** Merge the short stub with the adjacent regular period to form a long first coupon period. */
    LONG_FIRST
}
