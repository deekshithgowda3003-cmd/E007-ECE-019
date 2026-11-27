package drone.engine;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import drone.model.BatteryPack;
import drone.model.Decision;
import drone.model.Drone;
import drone.model.MissionRequest;
import drone.model.NoFlyWindow;
import drone.model.Reason;
import drone.rules.NoFlyRule;
import drone.rules.PayloadRule;
import drone.rules.RangeRule;
import drone.rules.WeatherRule;

/**
 * Check order (from the pack README):
 *   DUPLICATE_ID, UNKNOWN_DRONE -> OVERWEIGHT -> NO_FLY -> WIND -> OUT_OF_RANGE -> NO_BATTERY
 * OUT_OF_RANGE uses the payload+wind range with no health scaling.
 * NO_BATTERY means no eligible pack passes the check after its own health scaling.
 */
public class ApprovalEngine {

    /** effective = range after payload and wind; maxAllowed = 80% of it (health-scaled for the assigned pack). */
    public record RangeInfo(BigDecimal effectiveKm, BigDecimal maxAllowedKm) { }

    private final Map<String, Drone> drones = new LinkedHashMap<>();
    private final Map<String, BatteryPack> batteries = new LinkedHashMap<>();
    private final List<NoFlyWindow> noFlyWindows = new ArrayList<>();
    private final Set<String> seenMissionIds = new HashSet<>();
    private final List<Decision> log = new ArrayList<>();
    private final List<RangeInfo> rangeLog = new ArrayList<>();
    private RangeInfo lastRange;

    public void registerDrone(Drone d) { drones.put(d.id(), d); }
    public void registerBattery(BatteryPack b) { batteries.put(b.getId(), b); }
    public void registerNoFly(NoFlyWindow w) { noFlyWindows.add(w); }

    public Collection<BatteryPack> getBatteries() { return Collections.unmodifiableCollection(batteries.values()); }
    public List<Decision> getLog() { return Collections.unmodifiableList(log); }
    /** Same order as getLog(). An entry is null when the mission was rejected before the range check. */
    public List<RangeInfo> getRangeLog() { return Collections.unmodifiableList(rangeLog); }

    public Decision decide(MissionRequest m) {
        lastRange = null;
        Decision d = evaluate(m);
        log.add(d);
        rangeLog.add(lastRange);
        return d;
    }

    private static boolean within(BigDecimal distanceKm, BigDecimal limitKm) {
        return distanceKm.compareTo(limitKm.setScale(3, RoundingMode.HALF_UP)) <= 0;
    }

    private Decision evaluate(MissionRequest m) {
        if (!seenMissionIds.add(m.id())) {
            return Decision.reject(m.id(), Reason.DUPLICATE_ID);
        }
        Drone drone = drones.get(m.droneId());
        if (drone == null) {
            return Decision.reject(m.id(), Reason.UNKNOWN_DRONE);
        }
        if (PayloadRule.isOverweight(m.payloadG(), drone.maxPayloadG())) {
            return Decision.reject(m.id(), Reason.OVERWEIGHT);
        }
        if (NoFlyRule.isBlocked(m.zone(), m.departure(), noFlyWindows)) {
            return Decision.reject(m.id(), Reason.NO_FLY);
        }
        if (WeatherRule.isTooWindy(m.windKmh())) {
            return Decision.reject(m.id(), Reason.WIND);
        }

        BigDecimal effective = RangeRule.applyWind(
                RangeRule.payloadAdjusted(drone.baseRangeKm(), m.payloadG()), m.windKmh());
        BigDecimal maxAllowed = effective.multiply(RangeRule.RESERVE_FACTOR);

        if (!within(m.distanceKm(), maxAllowed)) {
            lastRange = new RangeInfo(effective, maxAllowed);
            return Decision.reject(m.id(), Reason.OUT_OF_RANGE);
        }

        List<BatteryPack> inRange = batteries.values().stream()
                .filter(b -> b.getDroneType().equals(drone.droneType()))
                .filter(b -> !b.isRetired())
                .filter(BatteryPack::hasDailyCapacity)
                .filter(b -> within(m.distanceKm(),
                        RangeRule.applyHealth(effective, b.getHealthPct()).multiply(RangeRule.RESERVE_FACTOR)))
                .collect(Collectors.toList());

        if (inRange.isEmpty()) {
            lastRange = new RangeInfo(effective, maxAllowed);
            return Decision.reject(m.id(), Reason.NO_BATTERY);
        }

        BatteryPack chosen = BatterySelector.choose(inRange).orElseThrow();
        lastRange = new RangeInfo(effective,
                RangeRule.applyHealth(effective, chosen.getHealthPct()).multiply(RangeRule.RESERVE_FACTOR));
        chosen.recordMission();
        return Decision.approve(m.id(), chosen.getId());
    }
}
