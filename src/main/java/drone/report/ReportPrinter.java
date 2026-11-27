package drone.report;

import java.util.Collection;
import java.util.List;

import drone.model.BatteryPack;
import drone.model.Decision;

public final class ReportPrinter {

    private ReportPrinter() { }

    public static String decisionLog(List<Decision> log) {
        StringBuilder sb = new StringBuilder();
        sb.append("=== MISSION DECISION LOG ===\n");
        sb.append(String.format("%-8s %-10s %-15s %-8s%n", "Mission", "Decision", "Reason", "Battery"));
        for (Decision d : log) {
            sb.append(String.format("%-8s %-10s %-15s %-8s%n",
                    d.missionId(),
                    d.approved() ? "APPROVED" : "REJECTED",
                    d.reason(),
                    d.batteryId() == null ? "-" : d.batteryId()));
        }
        return sb.toString();
    }

    public static String fleetStatus(Collection<BatteryPack> packs) {
        StringBuilder sb = new StringBuilder();
        sb.append("=== BATTERY FLEET STATUS ===\n");
        sb.append(String.format("%-8s %-8s %-7s %-8s %-6s %-8s%n",
                "Pack", "Drone", "Cycles", "Health%", "Today", "Status"));
        for (BatteryPack b : packs) {
            sb.append(String.format("%-8s %-8s %-7d %-8s %-6d %-8s%n",
                    b.getId(), b.getDroneType(), b.getCyclesUsed(), b.getHealthPct(),
                    b.getMissionsToday(), b.isRetired() ? "RETIRED" : "ACTIVE"));
        }
        return sb.toString();
    }
}
