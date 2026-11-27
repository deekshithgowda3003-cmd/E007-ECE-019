package drone.rules;

/** BR-01: payload above the drone's max payload is OVERWEIGHT. Exactly max is allowed. */
public final class PayloadRule {
    private PayloadRule() { }

    public static boolean isOverweight(int payloadG, int maxPayloadG) {
        return payloadG > maxPayloadG;
    }
}
