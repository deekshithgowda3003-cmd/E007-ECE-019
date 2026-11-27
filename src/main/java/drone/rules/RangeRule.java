package drone.rules;

import java.math.BigDecimal;

/**
 * BR-02 and BR-03 range maths. All BigDecimal so "exactly 80%" is exact.
 * Order of adjustments: payload -> wind -> health, THEN the 80% reserve check.
 */
public final class RangeRule {
    public static final int STEP_G = 500;
    public static final BigDecimal STEP_KM = new BigDecimal("4");
    public static final BigDecimal RESERVE_FACTOR = new BigDecimal("0.8");
    public static final BigDecimal HEALTH_SCALING_BELOW = new BigDecimal("80");
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private RangeRule() { }

    /** Full 500 g steps (integer division): 499 -> 0, 500 -> 1, 999 -> 1, 1000 -> 2. */
    public static int payloadSteps(int payloadG) {
        return payloadG / STEP_G;
    }

    /** BR-02: base range minus 4 km per full 500 g. */
    public static BigDecimal payloadAdjusted(BigDecimal baseRangeKm, int payloadG) {
        return baseRangeKm.subtract(STEP_KM.multiply(BigDecimal.valueOf(payloadSteps(payloadG))));
    }

    /** BR-06: extra 10% reduction when wind is 18 to 25. */
    public static BigDecimal applyWind(BigDecimal rangeKm, BigDecimal windKmh) {
        return WeatherRule.reducesRange(windKmh) ? rangeKm.multiply(WeatherRule.REDUCTION_FACTOR) : rangeKm;
    }

    /** BR-03: packs below 80% health have range scaled by health / 100. */
    public static BigDecimal applyHealth(BigDecimal rangeKm, BigDecimal healthPct) {
        if (healthPct.compareTo(HEALTH_SCALING_BELOW) < 0) {
            return rangeKm.multiply(healthPct).divide(HUNDRED);
        }
        return rangeKm;
    }

    /** Usable range for one pack, after payload, wind and health adjustments. */
    public static BigDecimal usableRange(BigDecimal baseRangeKm, int payloadG, BigDecimal windKmh, BigDecimal healthPct) {
        BigDecimal r = payloadAdjusted(baseRangeKm, payloadG);
        r = applyWind(r, windKmh);
        r = applyHealth(r, healthPct);
        return r;
    }

    /** BR-02: round trip must be <= 80% of usable range (exactly 80% is allowed). */
    public static boolean passesReserve(BigDecimal distanceKm, BigDecimal usableRangeKm) {
        if (usableRangeKm.signum() <= 0) {
            return false;
        }
        return distanceKm.compareTo(usableRangeKm.multiply(RESERVE_FACTOR)) <= 0;
    }
}
