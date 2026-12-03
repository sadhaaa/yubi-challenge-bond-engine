package core.solver;
/** Identifies the quotation basis supplied to {@link YieldSolver}. */
public enum PriceBasis {
    /** Price includes accrued coupon interest. */ DIRTY,
    /** Price excludes accrued coupon interest. */ CLEAN
}
