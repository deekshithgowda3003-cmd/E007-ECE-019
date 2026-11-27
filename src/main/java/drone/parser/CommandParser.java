package drone.parser;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import drone.engine.ApprovalEngine;
import drone.model.BatteryPack;
import drone.model.Drone;
import drone.model.MissionRequest;
import drone.model.NoFlyWindow;

/**
 * Reads command lines and applies them to the engine in file order.
 * Blank lines and lines starting with # are ignored. Bad lines are reported, not fatal.
 *
 *   DRONE   id maxPayloadG baseRangeKm
 *   BATTERY id droneId capacityMah cycles healthPct
 *   NOFLY   zone start end                (HH:mm)
 *   MISSION id droneId payloadG distanceKm zone departure windKmh
 */
public final class CommandParser {

    private CommandParser() { }

    /** Returns a list of error messages (empty when every line was valid). */
    public static List<String> run(List<String> lines, ApprovalEngine engine) {
        List<String> errors = new ArrayList<>();
        Set<String> droneIds = new HashSet<>();
        Set<String> batteryIds = new HashSet<>();
        Set<String> missionIds = new HashSet<>();

        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i).strip();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            String[] t = line.split("\\s+");
            try {
                switch (t[0].toUpperCase()) {
                    case "DRONE" -> {
                        expect(t, 4);
                        int payload = parseInt(t[2], "maxPayloadG");
                        BigDecimal range = parseDecimal(t[3], "baseRangeKm");
                        if (payload <= 0) fail("maxPayloadG must be positive");
                        if (range.signum() <= 0) fail("baseRangeKm must be positive");
                        if (!droneIds.add(t[1])) fail("Duplicate drone id '" + t[1] + "'");
                        engine.registerDrone(new Drone(t[1], payload, range));
                    }
                    case "BATTERY" -> {
                        expect(t, 6);
                        int capacity = parseInt(t[3], "capacityMah");
                        int cycles = parseInt(t[4], "cycles");
                        BigDecimal health = parseDecimal(t[5], "healthPct");
                        if (capacity <= 0) fail("capacityMah must be positive");
                        if (cycles < 0) fail("cycles cannot be negative");
                        if (health.signum() < 0 || health.compareTo(new BigDecimal("100")) > 0) {
                            fail("healthPct must be between 0 and 100");
                        }
                        if (!droneIds.contains(t[2])) fail("Battery refers to unknown drone '" + t[2] + "'");
                        if (!batteryIds.add(t[1])) fail("Duplicate battery id '" + t[1] + "'");
                        engine.registerBattery(new BatteryPack(t[1], t[2], capacity, cycles, health));
                    }
                    case "NOFLY" -> {
                        expect(t, 4);
                        LocalTime start = parseTime(t[2], "start");
                        LocalTime end = parseTime(t[3], "end");
                        if (!end.isAfter(start)) fail("end must be after start (windows cannot cross midnight)");
                        engine.registerNoFly(new NoFlyWindow(t[1], start, end));
                    }
                    case "MISSION" -> {
                        expect(t, 8);
                        int payload = parseInt(t[3], "payloadG");
                        BigDecimal distance = parseDecimal(t[4], "distanceKm");
                        LocalTime departure = parseTime(t[6], "departure");
                        BigDecimal wind = parseDecimal(t[7], "windKmh");
                        if (payload < 0) fail("payloadG cannot be negative");
                        if (distance.signum() <= 0) fail("distanceKm must be positive");
                        if (wind.signum() < 0) fail("windKmh cannot be negative");
                        if (!missionIds.add(t[1])) fail("Duplicate mission id '" + t[1] + "'");
                        engine.decide(new MissionRequest(t[1], t[2], payload, distance, t[5], departure, wind));
                    }
                    default -> fail("Unknown command '" + t[0] + "'");
                }
            } catch (RuntimeException e) {
                errors.add("Line " + (i + 1) + ": " + e.getMessage() + "  -> " + line);
            }
        }
        return errors;
    }

    private static void fail(String message) {
        throw new IllegalArgumentException(message);
    }

    private static void expect(String[] t, int count) {
        if (t.length != count) {
            fail(t[0].toUpperCase() + " needs " + (count - 1) + " values but has " + (t.length - 1));
        }
    }

    private static int parseInt(String s, String field) {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(field + " must be a whole number, got '" + s + "'");
        }
    }

    private static BigDecimal parseDecimal(String s, String field) {
        try {
            return new BigDecimal(s);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(field + " must be a number, got '" + s + "'");
        }
    }

    private static LocalTime parseTime(String s, String field) {
        try {
            return LocalTime.parse(s);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException(field + " must be a time like 09:30, got '" + s + "'");
        }
    }
}
