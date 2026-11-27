package drone.rules;

import java.math.BigDecimal;

/** BR-06: wind > 25 rejects; 18 to 25 inclusive reduces range by a further 10%. */
public final class WeatherRule {
    public static final BigDecimal REJECT_ABOVE = new BigDecimal("25");
    public static final BigDecimal REDUCE_FROM = new BigDecimal("18");
    public static final BigDecimal REDUCTION_FACTOR = new BigDecimal("0.9");

    private WeatherRule() { }

    public static boolean isTooWindy(BigDecimal windKmh) {
        return windKmh.compareTo(REJECT_ABOVE) > 0;
    }

    public static boolean reducesRange(BigDecimal windKmh) {
        return windKmh.compareTo(REDUCE_FROM) >= 0 && windKmh.compareTo(REJECT_ABOVE) <= 0;
    }
}
