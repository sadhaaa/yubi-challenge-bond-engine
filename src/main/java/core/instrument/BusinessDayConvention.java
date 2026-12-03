package core.instrument;

/**
 * Business-day adjustment conventions applied when a scheduled date falls on a non-business day.
 */
public enum BusinessDayConvention {

    /** Do not adjust non-business days. */
    UNADJUSTED,
    /** Move to the next following business day. */
    FOLLOWING,
    /** Move to the next following business day unless it crosses into the next month, in which case move to the preceding business day. */
    MODIFIED_FOLLOWING,
    /** Move to the preceding business day. */
    PRECEDING
}
