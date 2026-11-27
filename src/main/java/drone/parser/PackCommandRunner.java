package drone.parser;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import drone.engine.ApprovalEngine;
import drone.model.BatteryPack;
import drone.model.Drone;
import drone.model.MissionRequest;
import drone.model.NoFlyWindow;
import drone.report.CsvReport;

/** Runs a pack's commands.txt: COMMAND|arg|arg, in file order. */
public final class PackCommandRunner {

    private final ApprovalEngine engine = new ApprovalEngine();
    private final Set<String> zones = new HashSet<>();
    private final List<String[]> missionMeta = new ArrayList<>();
    private final List<String> errors = new ArrayList<>();
    private final Path outDir;
    private Path baseDir;

    public PackCommandRunner(Path outDir) {
        this.outDir = outDir;
    }

    public List<String> errors() { return errors; }

    public void run(Path commandFile) throws IOException {
        baseDir = commandFile.toAbsolutePath().getParent();
        List<String> lines = Files.readAllLines(commandFile);
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i).strip();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            String[] t = line.split("\\|", -1);
            try {
                switch (t[0].strip().toUpperCase()) {
                    case "LOAD_DRONES" -> loadDrones(arg(t, 1));
                    case "LOAD_BATTERIES" -> loadBatteries(arg(t, 1));
                    case "LOAD_ZONES" -> loadZones(arg(t, 1));
                    case "LOAD_NO_FLY" -> loadNoFly(arg(t, 1));
                    case "PROCESS_MISSIONS" -> processMissions(arg(t, 1));
                    case "PRINT_DECISIONS" -> write("decisions.csv",
                            CsvReport.decisions(missionMeta, engine.getLog(), engine.getRangeLog()));
                    case "BATTERY_REPORT" -> write("battery_report.csv",
                            CsvReport.batteryReport(engine.getBatteries()));
                    default -> throw new IllegalArgumentException("Unknown command '" + t[0] + "'");
                }
            } catch (Exception e) {
                errors.add("commands line " + (i + 1) + ": " + e.getMessage() + "  -> " + line);
            }
        }
    }

    // ---- loaders ----

    private void loadDrones(String file) throws IOException {
        List<Map<String, String>> rows = csv(file);
        for (int i = 0; i < rows.size(); i++) {
            Map<String, String> r = rows.get(i);
            try {
                engine.registerDrone(new Drone(get(r, "drone_id"), get(r, "drone_type"),
                        Integer.parseInt(get(r, "max_payload_g")), new BigDecimal(get(r, "base_range_km"))));
            } catch (RuntimeException e) {
                rowError(file, i, e);
            }
        }
    }

    private void loadBatteries(String file) throws IOException {
        List<Map<String, String>> rows = csv(file);
        for (int i = 0; i < rows.size(); i++) {
            Map<String, String> r = rows.get(i);
            try {
                engine.registerBattery(new BatteryPack(get(r, "pack_id"), get(r, "drone_type"),
                        Integer.parseInt(get(r, "capacity_mah")), Integer.parseInt(get(r, "cycles_used")),
                        new BigDecimal(get(r, "health_pct"))));
            } catch (RuntimeException e) {
                rowError(file, i, e);
            }
        }
    }

    private void loadZones(String file) throws IOException {
        List<Map<String, String>> rows = csv(file);
        for (int i = 0; i < rows.size(); i++) {
            try {
                zones.add(get(rows.get(i), "zone_id"));
            } catch (RuntimeException e) {
                rowError(file, i, e);
            }
        }
    }

    private void loadNoFly(String file) throws IOException {
        List<Map<String, String>> rows = csv(file);
        for (int i = 0; i < rows.size(); i++) {
            Map<String, String> r = rows.get(i);
            try {
                String zone = get(r, "zone_id");
                if (!zones.isEmpty() && !zones.contains(zone)) {
                    errors.add("Warning " + file + " row " + (i + 2) + ": zone '" + zone + "' not in zones.csv (window kept)");
                }
                engine.registerNoFly(new NoFlyWindow(zone,
                        timestamp(get(r, "start_time")).toLocalTime(),
                        timestamp(get(r, "end_time")).toLocalTime()));
            } catch (RuntimeException e) {
                rowError(file, i, e);
            }
        }
    }

    private void processMissions(String file) throws IOException {
        List<Map<String, String>> rows = csv(file);
        for (int i = 0; i < rows.size(); i++) {
            Map<String, String> r = rows.get(i);
            try {
                String id = get(r, "mission_id");
                String droneId = get(r, "drone_id");
                String zone = get(r, "zone_id");
                String depRaw = get(r, "departure_time");
                MissionRequest m = new MissionRequest(id, droneId,
                        Integer.parseInt(get(r, "payload_g")), new BigDecimal(get(r, "round_trip_km")),
                        zone, timestamp(depRaw).toLocalTime(), new BigDecimal(get(r, "wind_kmph")));
                if (!zones.isEmpty() && !zones.contains(zone)) {
                    errors.add("Warning " + file + " row " + (i + 2) + ": zone '" + zone + "' not in zones.csv (still decided)");
                }
                engine.decide(m);
                missionMeta.add(new String[] {id, droneId, depRaw});
            } catch (RuntimeException e) {
                rowError(file, i, e);
            }
        }
    }

    // ---- helpers ----

    private void write(String name, String content) throws IOException {
        Files.createDirectories(outDir);
        Files.writeString(outDir.resolve(name), content);
        System.out.print(content);
        System.out.println();
    }

    private void rowError(String file, int index, RuntimeException e) {
        errors.add(file + " row " + (index + 2) + ": " + e.getMessage());
    }

    private static String arg(String[] t, int n) {
        if (t.length <= n || t[n].isBlank()) {
            throw new IllegalArgumentException(t[0].strip() + " needs an argument");
        }
        return t[n].strip();
    }

    private static String get(Map<String, String> row, String col) {
        String v = row.get(col);
        if (v == null || v.isBlank()) {
            throw new IllegalArgumentException("missing value for '" + col + "'");
        }
        return v;
    }

    private static LocalDateTime timestamp(String s) {
        return LocalDateTime.parse(s.strip().replace(' ', 'T'));
    }

    private List<Map<String, String>> csv(String file) throws IOException {
        Path p = baseDir.resolve(file);
        if (!Files.exists(p)) {
            p = Path.of(file);
        }
        List<String> lines = Files.readAllLines(p);
        List<Map<String, String>> rows = new ArrayList<>();
        List<String> header = null;
        for (String line : lines) {
            if (line.isBlank()) {
                continue;
            }
            List<String> cells = split(line.replace("\uFEFF", ""));
            if (header == null) {
                header = new ArrayList<>();
                for (String c : cells) {
                    header.add(c.toLowerCase());
                }
                continue;
            }
            Map<String, String> row = new HashMap<>();
            for (int i = 0; i < header.size() && i < cells.size(); i++) {
                row.put(header.get(i), cells.get(i));
            }
            rows.add(row);
        }
        return rows;
    }

    private static List<String> split(String line) {
        List<String> out = new ArrayList<>();
        StringBuilder sb = new StringBuilder();
        boolean quoted = false;
        for (char c : line.toCharArray()) {
            if (c == '"') {
                quoted = !quoted;
            } else if (c == ',' && !quoted) {
                out.add(sb.toString().strip());
                sb.setLength(0);
            } else {
                sb.append(c);
            }
        }
        out.add(sb.toString().strip());
        return out;
    }
}

