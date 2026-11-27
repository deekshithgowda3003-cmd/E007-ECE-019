package drone;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

import drone.engine.ApprovalEngine;
import drone.model.Decision;
import drone.model.Reason;
import drone.parser.CommandParser;
import drone.report.ReportPrinter;

class ParserTest {

    private static final List<String> SETUP = List.of(
            "DRONE D1 2000 30.0",
            "BATTERY B1 D1 5000 10 95.0");

    private List<String> with(String... extra) {
        List<String> lines = new ArrayList<>(SETUP);
        lines.addAll(List.of(extra));
        return lines;
    }

    @Test
    void validMissionIsApprovedAtExactly80Percent() {
        ApprovalEngine e = new ApprovalEngine();
        List<String> errors = CommandParser.run(with("MISSION M1 D1 500 20.8 ZONE-B 12:00 10"), e);
        assertTrue(errors.isEmpty());
        Decision d = e.getLog().get(0);
        assertTrue(d.approved());
        assertEquals("B1", d.batteryId());
    }

    @Test
    void commentsAndBlankLinesAreIgnored() {
        ApprovalEngine e = new ApprovalEngine();
        List<String> errors = CommandParser.run(List.of("# comment", "", "   "), e);
        assertTrue(errors.isEmpty());
        assertTrue(e.getLog().isEmpty());
    }

    @Test
    void unknownCommandIsReportedWithLineNumber() {
        List<String> errors = CommandParser.run(List.of("FOO bar"), new ApprovalEngine());
        assertEquals(1, errors.size());
        assertTrue(errors.get(0).startsWith("Line 1"));
    }

    @Test
    void wrongFieldCountIsReported() {
        List<String> errors = CommandParser.run(List.of("DRONE D1 2000"), new ApprovalEngine());
        assertEquals(1, errors.size());
    }

    @Test
    void badNumberIsReportedAndMissionIsNotDecided() {
        ApprovalEngine e = new ApprovalEngine();
        List<String> errors = CommandParser.run(with("MISSION M1 D1 abc 5.0 Z 10:00 0"), e);
        assertEquals(1, errors.size());
        assertTrue(e.getLog().isEmpty());
    }

    @Test
    void badTimeIsReported() {
        List<String> errors = CommandParser.run(List.of("NOFLY Z 25:00 26:00"), new ApprovalEngine());
        assertEquals(1, errors.size());
    }

    @Test
    void badLineDoesNotStopLaterLines() {
        ApprovalEngine e = new ApprovalEngine();
        List<String> lines = new ArrayList<>();
        lines.add("FOO");
        lines.addAll(with("MISSION M1 D1 500 5.0 ZONE-B 12:00 0"));
        List<String> errors = CommandParser.run(lines, e);
        assertEquals(1, errors.size());
        assertEquals(Reason.OK, e.getLog().get(0).reason());
    }

    @Test
    void reportsContainExpectedRows() {
        ApprovalEngine e = new ApprovalEngine();
        CommandParser.run(with("MISSION M1 D1 500 5.0 ZONE-B 12:00 0"), e);
        String log = ReportPrinter.decisionLog(e.getLog());
        String fleet = ReportPrinter.fleetStatus(e.getBatteries());
        assertTrue(log.contains("M1") && log.contains("APPROVED"));
        assertTrue(fleet.contains("B1") && fleet.contains("ACTIVE"));
    }
        @Test
    void batteryForUnknownDroneIsRejected() {
        ApprovalEngine e = new ApprovalEngine();
        List<String> errors = CommandParser.run(List.of("BATTERY B1 D9 5000 10 95.0"), e);
        assertEquals(1, errors.size());
        assertTrue(errors.get(0).contains("unknown drone"));
        assertTrue(e.getBatteries().isEmpty());
    }

    @Test
    void duplicateDroneIsRejected() {
        List<String> errors = CommandParser.run(
                List.of("DRONE D1 2000 30.0", "DRONE D1 1000 10.0"), new ApprovalEngine());
        assertEquals(1, errors.size());
        assertTrue(errors.get(0).contains("Duplicate drone"));
    }

    @Test
    void duplicateBatteryIsRejected() {
        List<String> errors = CommandParser.run(
                with("BATTERY B1 D1 5000 10 95.0"), new ApprovalEngine());
        assertEquals(1, errors.size());
        assertTrue(errors.get(0).contains("Duplicate battery"));
    }

    @Test
    void duplicateMissionIsRejectedAndNotDecidedTwice() {
        ApprovalEngine e = new ApprovalEngine();
        List<String> errors = CommandParser.run(with(
                "MISSION M1 D1 500 5.0 ZONE-B 12:00 0",
                "MISSION M1 D1 500 5.0 ZONE-B 12:30 0"), e);
        assertEquals(1, errors.size());
        assertEquals(1, e.getLog().size());
    }

    @Test
    void noFlyEndBeforeStartIsRejected() {
        List<String> errors = CommandParser.run(List.of("NOFLY Z 11:00 09:00"), new ApprovalEngine());
        assertEquals(1, errors.size());
    }

    @Test
    void negativeValuesAreRejected() {
        ApprovalEngine e = new ApprovalEngine();
        List<String> errors = CommandParser.run(with(
                "MISSION M1 D1 -5 5.0 Z 10:00 0",
                "MISSION M2 D1 500 -5.0 Z 10:00 0",
                "MISSION M3 D1 500 5.0 Z 10:00 -3"), e);
        assertEquals(3, errors.size());
        assertTrue(e.getLog().isEmpty());
    }

    @Test
    void healthAbove100IsRejected() {
        List<String> errors = CommandParser.run(
                List.of("DRONE D1 2000 30.0", "BATTERY B1 D1 5000 10 150"), new ApprovalEngine());
        assertEquals(1, errors.size());
    }

    @Test
    void badNumberMessageNamesTheField() {
        List<String> errors = CommandParser.run(with("MISSION M1 D1 abc 5.0 Z 10:00 0"), new ApprovalEngine());
        assertTrue(errors.get(0).contains("payloadG must be a whole number"));
    }
}
