package drone;

import java.math.BigDecimal;
import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import drone.engine.ApprovalEngine;
import drone.model.BatteryPack;
import drone.model.Decision;
import drone.model.Drone;
import drone.model.MissionRequest;
import drone.model.NoFlyWindow;
import drone.model.Reason;

class EngineTest {
    private ApprovalEngine engine;

    private static BigDecimal bd(String s) { return new BigDecimal(s); }

    private static MissionRequest mission(String id, int payload, String dist, String zone, String time, String wind) {
        return new MissionRequest(id, "D1", payload, bd(dist), zone, LocalTime.parse(time), bd(wind));
    }

    @BeforeEach
    void setUp() {
        engine = new ApprovalEngine();
        engine.registerDrone(new Drone("D1", 2000, bd("30")));
        engine.registerNoFly(new NoFlyWindow("Z1", LocalTime.of(9, 0), LocalTime.of(11, 0)));
    }

    @Test void approvesNormalMissionWithFewestCyclesPack() {
        engine.registerBattery(new BatteryPack("B1", "D1", 5000, 100, bd("95")));
        engine.registerBattery(new BatteryPack("B2", "D1", 5000, 50, bd("95")));
        Decision d = engine.decide(mission("M1", 500, "10", "Z2", "12:00", "5"));
        assertTrue(d.approved());
        assertEquals("B2", d.batteryId());
    }

    @Test void overweightRejected() {
        engine.registerBattery(new BatteryPack("B1", "D1", 5000, 0, bd("95")));
        assertEquals(Reason.OVERWEIGHT, engine.decide(mission("M1", 2001, "5", "Z2", "12:00", "5")).reason());
    }

    @Test void windAbove25Rejected() {
        engine.registerBattery(new BatteryPack("B1", "D1", 5000, 0, bd("95")));
        assertEquals(Reason.WIND, engine.decide(mission("M1", 0, "5", "Z2", "12:00", "26")).reason());
    }

    @Test void noFlyRejectedAtStartAllowedAtEnd() {
        engine.registerBattery(new BatteryPack("B1", "D1", 5000, 0, bd("95")));
        assertEquals(Reason.NO_FLY, engine.decide(mission("M1", 0, "5", "Z1", "09:00", "5")).reason());
        assertTrue(engine.decide(mission("M2", 0, "5", "Z1", "11:00", "5")).approved());
    }

    @Test void outOfRangeWhenDistanceTooLong() {
        engine.registerBattery(new BatteryPack("B1", "D1", 5000, 0, bd("95")));
        // 30 km range, 80% = 24 km: 24 ok, 24.1 not
        assertTrue(engine.decide(mission("M1", 0, "24", "Z2", "12:00", "5")).approved());
        assertEquals(Reason.OUT_OF_RANGE, engine.decide(mission("M2", 0, "24.1", "Z2", "12:00", "5")).reason());
    }

    @Test void windBetween18And25ReducesRangeBeforeReserveCheck() {
        engine.registerBattery(new BatteryPack("B1", "D1", 5000, 0, bd("95")));
        // 30 * 0.9 = 27, 80% = 21.6
        assertTrue(engine.decide(mission("M1", 0, "21.6", "Z2", "12:00", "18")).approved());
        assertEquals(Reason.OUT_OF_RANGE, engine.decide(mission("M2", 0, "21.7", "Z2", "12:00", "25")).reason());
    }

    @Test void lowHealthPackScalesRange() {
        engine.registerBattery(new BatteryPack("B1", "D1", 5000, 0, bd("75.0")));
        // 30 * 0.75 = 22.5, 80% = 18
        assertTrue(engine.decide(mission("M1", 0, "18", "Z2", "12:00", "5")).approved());
        // pack is now 74.9% -> range 22.47, 80% = 17.976
        assertEquals(Reason.NO_BATTERY, engine.decide(mission("M2", 0, "18", "Z2", "12:00", "5")).reason());
    }

    @Test void packAtExactly300CyclesAfterMorningMissionsIsNeverAssigned() {
        engine.registerBattery(new BatteryPack("B1", "D1", 5000, 299, bd("95")));
        assertTrue(engine.decide(mission("M1", 0, "5", "Z2", "08:00", "5")).approved());
        assertEquals(300, engine.getBatteries().iterator().next().getCyclesUsed());
        assertEquals(Reason.NO_BATTERY, engine.decide(mission("M2", 0, "5", "Z2", "13:00", "5")).reason());
    }

    @Test void retiredAndWrongTypePacksAreSkipped() {
        engine.registerBattery(new BatteryPack("B1", "D1", 5000, 300, bd("95")));
        engine.registerBattery(new BatteryPack("B2", "D2", 5000, 0, bd("95")));
        assertEquals(Reason.NO_BATTERY, engine.decide(mission("M1", 0, "5", "Z2", "12:00", "5")).reason());
    }

    @Test void packLimitedToSixMissionsPerDay() {
        engine.registerBattery(new BatteryPack("B1", "D1", 5000, 0, bd("95")));
        for (int i = 1; i <= 6; i++) {
            assertTrue(engine.decide(mission("M" + i, 0, "5", "Z2", "12:00", "5")).approved());
        }
        assertEquals(Reason.NO_BATTERY, engine.decide(mission("M7", 0, "5", "Z2", "12:00", "5")).reason());
    }

    @Test void unknownDroneRejected() {
        MissionRequest m = new MissionRequest("M1", "DX", 0, bd("5"), "Z2", LocalTime.NOON, bd("5"));
        assertEquals(Reason.UNKNOWN_DRONE, engine.decide(m).reason());
    }

       @Test void checkOrderOverweightThenNoFlyThenWind() {
        engine.registerBattery(new BatteryPack("B1", "D1", 5000, 0, bd("95")));
        assertEquals(Reason.OVERWEIGHT, engine.decide(mission("M1", 3000, "5", "Z1", "10:00", "30")).reason());
        assertEquals(Reason.NO_FLY, engine.decide(mission("M2", 0, "5", "Z1", "10:00", "30")).reason());
        assertEquals(Reason.WIND, engine.decide(mission("M3", 0, "5", "Z2", "12:00", "30")).reason());
    }
}

