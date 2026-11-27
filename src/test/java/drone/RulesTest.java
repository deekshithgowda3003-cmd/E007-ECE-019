package drone;

import drone.engine.BatterySelector;
import drone.model.BatteryPack;
import drone.model.NoFlyWindow;
import drone.rules.*;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RulesTest {
    private static BigDecimal bd(String s) { return new BigDecimal(s); }

    // ---- BR-01 payload ----
    @Test void payloadAtMaxIsAllowed()      { assertFalse(PayloadRule.isOverweight(2000, 2000)); }
    @Test void payloadAboveMaxIsOverweight() { assertTrue(PayloadRule.isOverweight(2001, 2000)); }

    // ---- BR-02 payload steps (edge: 500 g and 999 g) ----
    @Test void payloadStepsEdgeCases() {
        assertEquals(0, RangeRule.payloadSteps(499));
        assertEquals(1, RangeRule.payloadSteps(500));
        assertEquals(1, RangeRule.payloadSteps(999));
        assertEquals(2, RangeRule.payloadSteps(1000));
    }
    @Test void exactly500gAnd999gBothCostOneStep() {
        assertEquals(0, bd("26").compareTo(RangeRule.payloadAdjusted(bd("30"), 500)));
        assertEquals(0, bd("26").compareTo(RangeRule.payloadAdjusted(bd("30"), 999)));
    }

    // ---- BR-02 reserve (edge: exactly 80%) ----
    @Test void distanceExactly80PercentIsAllowed() { assertTrue(RangeRule.passesReserve(bd("20"), bd("25"))); }
    @Test void distanceJustOver80PercentIsRejected() { assertFalse(RangeRule.passesReserve(bd("20.1"), bd("25"))); }
    @Test void nonPositiveRangeNeverPasses() { assertFalse(RangeRule.passesReserve(bd("1"), bd("0"))); }

    // ---- BR-03 health ----
    @Test void healthAt80IsNotScaled()  { assertEquals(0, bd("30").compareTo(RangeRule.applyHealth(bd("30"), bd("80.0")))); }
    @Test void healthBelow80IsScaled()  { assertEquals(0, bd("22.5").compareTo(RangeRule.applyHealth(bd("30"), bd("75.0")))); }

    @Test void retirementBoundaries() {
        assertFalse(new BatteryPack("B", "D1", 5000, 299, bd("90")).isRetired());
        assertTrue(new BatteryPack("B", "D1", 5000, 300, bd("90")).isRetired());   // exactly 300
        assertFalse(new BatteryPack("B", "D1", 5000, 10, bd("70.0")).isRetired()); // exactly 70
        assertTrue(new BatteryPack("B", "D1", 5000, 10, bd("69.9")).isRetired());
    }

    // ---- BR-04 selection ----
    @Test void selectsFewestCyclesThenId() {
        BatteryPack a = new BatteryPack("B2", "D1", 5000, 50, bd("95"));
        BatteryPack b = new BatteryPack("B1", "D1", 5000, 50, bd("95"));
        BatteryPack c = new BatteryPack("B3", "D1", 5000, 80, bd("95"));
        assertEquals("B1", BatterySelector.choose(List.of(a, b, c)).orElseThrow().getId());
        assertEquals("B2", BatterySelector.choose(List.of(a, c)).orElseThrow().getId());
        assertTrue(BatterySelector.choose(List.of()).isEmpty());
    }

    // ---- BR-05 no-fly (edge: exactly at start / end) ----
    @Test void noFlyStartBlockedEndAllowed() {
        NoFlyWindow w = new NoFlyWindow("Z1", LocalTime.of(9, 0), LocalTime.of(11, 0));
        assertFalse(NoFlyRule.isInside(LocalTime.of(8, 59), w));
        assertTrue(NoFlyRule.isInside(LocalTime.of(9, 0), w));
        assertTrue(NoFlyRule.isInside(LocalTime.of(10, 59), w));
        assertFalse(NoFlyRule.isInside(LocalTime.of(11, 0), w));
    }
    @Test void noFlyOnlyAppliesToSameZone() {
        NoFlyWindow w = new NoFlyWindow("Z1", LocalTime.of(9, 0), LocalTime.of(11, 0));
        assertTrue(NoFlyRule.isBlocked("Z1", LocalTime.of(10, 0), List.of(w)));
        assertFalse(NoFlyRule.isBlocked("Z2", LocalTime.of(10, 0), List.of(w)));
    }

    // ---- BR-06 wind (edge: exactly 18 and 25) ----
    @Test void windBoundaries() {
        assertFalse(WeatherRule.reducesRange(bd("17.9")));
        assertTrue(WeatherRule.reducesRange(bd("18")));
        assertTrue(WeatherRule.reducesRange(bd("25")));
        assertFalse(WeatherRule.isTooWindy(bd("25")));
        assertTrue(WeatherRule.isTooWindy(bd("25.1")));
    }
    @Test void windReducesRangeByTenPercent() {
        assertEquals(0, bd("27").compareTo(RangeRule.applyWind(bd("30"), bd("18"))));
        assertEquals(0, bd("30").compareTo(RangeRule.applyWind(bd("30"), bd("10"))));
    }

    // ---- BR-07 wear ----
    @Test void wearAddsCycleAndReducesHealth() {
        BatteryPack p = new BatteryPack("B1", "D1", 5000, 10, bd("95.0"));
        p.recordMission();
        assertEquals(11, p.getCyclesUsed());
        assertEquals(bd("94.9"), p.getHealthPct());
        assertEquals(1, p.getMissionsToday());
    }
    @Test void healthDoesNotDriftAfterManyMissions() {
        BatteryPack p = new BatteryPack("B1", "D1", 5000, 0, bd("95.0"));
        for (int i = 0; i < 6; i++) p.recordMission();
        assertEquals(bd("94.4"), p.getHealthPct());
        assertFalse(p.hasDailyCapacity());
    }
}
