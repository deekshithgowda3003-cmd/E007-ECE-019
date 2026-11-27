package drone.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** A battery pack with wear tracking (BR-03, BR-07). Health is kept in BigDecimal to avoid 0.1 drift. */
public class BatteryPack {
    public static final int RETIRE_AT_CYCLES = 300;
    public static final BigDecimal RETIRE_BELOW_HEALTH = new BigDecimal("70");
    public static final int MAX_MISSIONS_PER_DAY = 6;
    public static final BigDecimal WEAR_PER_MISSION = new BigDecimal("0.1");

    private final String id;
    private final String droneType;
    private final int capacityMah;
    private int cyclesUsed;
    private BigDecimal healthPct;
    private int missionsToday;

    public BatteryPack(String id, String droneType, int capacityMah, int cyclesUsed, BigDecimal healthPct) {
        this.id = id;
        this.droneType = droneType;
        this.capacityMah = capacityMah;
        this.cyclesUsed = cyclesUsed;
        this.healthPct = healthPct.setScale(1, RoundingMode.HALF_UP);
        this.missionsToday = 0;
    }

    public String getId() { return id; }
    public String getDroneType() { return droneType; }
    public int getCapacityMah() { return capacityMah; }
    public int getCyclesUsed() { return cyclesUsed; }
    public BigDecimal getHealthPct() { return healthPct; }
    public int getMissionsToday() { return missionsToday; }

    /** BR-03: 300+ cycles or health below 70% means RETIRED. */
    public boolean isRetired() {
        return cyclesUsed >= RETIRE_AT_CYCLES || healthPct.compareTo(RETIRE_BELOW_HEALTH) < 0;
    }

    /** BR-07: a pack may fly at most 6 missions per day. */
    public boolean hasDailyCapacity() {
        return missionsToday < MAX_MISSIONS_PER_DAY;
    }

    /** BR-07: +1 cycle, -0.1% health (1 decimal), +1 mission today. */
    public void recordMission() {
        cyclesUsed++;
        healthPct = healthPct.subtract(WEAR_PER_MISSION).setScale(1, RoundingMode.HALF_UP);
        missionsToday++;
    }
}
