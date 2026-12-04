package core.curve;

import core.instrument.BondEngineException;

/**
 * Reports a curve pricing request that cannot be discounted because an effective discount
 * rate {@code z(t) + s} violates the periodic domain {@code z(t) + s > -m} for some cash flow.
 */
public final class CurvePricingException extends BondEngineException {

    /**
     * Builds the exception with a descriptive message.
     *
     * @param message failure description
     */
    public CurvePricingException(String message) {
        super(message);
    }
}
