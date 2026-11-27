package drone.report;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;

import drone.engine.ApprovalEngine.RangeInfo;
import drone.model.BatteryPack;
import drone.model.Decision;

/** The two CSV outputs required at evaluation. Column order matters. */
public final class CsvReport {

    private CsvReport() { }

    private static String km(BigDecimal v) {
        return v.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    /** meta rows are {mission_id, drone_id, departure_time as written in the input}. */
    public static String decisions(List<String[]> meta, List<Decision> log, List<RangeInfo> ranges) {
        StringBuilder sb = new StringBuilder(
                "mission_id,drone_id,departure_time,decision,reason,battery_id,effective_range_km,max_allowed_km\n");
        for (int i = 0; i < log.size(); i++) {
            Decision d = log.get(i);
            RangeInfo r = ranges.get(i);
            String[] m = meta.get(i);
            sb.append(String.join(",",
                    m[0], m[1], m[2],
                    d.approved() ? "APPROVED" : "REJECTED",
                    d.reason().name(),
                    d.batteryId() == null ? "NONE" : d.batteryId(),
                    r == null ? "NONE" : km(r.effectiveKm()),
                    r == null ? "NONE" : km(r.maxAllowedKm()))).append("\n");
        }
        return sb.toString();
    }

    public static String batteryReport(Collection<BatteryPack> packs) {
        List<BatteryPack> sorted = new ArrayList<>(packs);
        sorted.sort(Comparator.comparing(BatteryPack::getId));
        StringBuilder sb = new StringBuilder("pack_id,drone_type,cycles_used,health_pct,missions_today,status\n");
        for (BatteryPack b : sorted) {
            sb.append(String.join(",",
                    b.getId(), b.getDroneType(), String.valueOf(b.getCyclesUsed()),
                    b.getHealthPct().toPlainString(), String.valueOf(b.getMissionsToday()),
                    b.isRetired() ? "RETIRED" : "ACTIVE")).append("\n");
        }
        return sb.toString();
    }
}
