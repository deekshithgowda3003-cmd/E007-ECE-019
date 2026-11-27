package drone.model;

/** Result of evaluating one mission. batteryId is null when rejected. */
public record Decision(String missionId, boolean approved, Reason reason, String batteryId) {

    public static Decision approve(String missionId, String batteryId) {
        return new Decision(missionId, true, Reason.OK, batteryId);
    }

    public static Decision reject(String missionId, Reason reason) {
        return new Decision(missionId, false, reason, null);
    }
}
