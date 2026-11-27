# ECE-019 – Drone Delivery Mission Approval and Battery Planning Engine — Sample Data Pack
Prepared by 10 SECONDS for Team E007.

This pack is the input for a drone-delivery pre-flight approval engine: 5 drones of 3 types, 14 battery packs, 3 no-fly windows and one day (2026-10-20) of mission requests. Your engine reads `commands.txt`, decides every mission in file order (= departure order, except one re-sent duplicate), assigns a battery pack, applies wear, and prints the decision log and the end-of-day battery report.

Pack conventions where the brief is silent: checks run in this order — DUPLICATE_ID / UNKNOWN_DRONE → OVERWEIGHT → NO_FLY → WIND → OUT_OF_RANGE → NO_BATTERY. Effective range (km) = base_range_km − 4 × floor(payload_g / 500), then × 0.9 if 18.0 ≤ wind ≤ 25.0. OUT_OF_RANGE means the distance exceeds 80% of that range even before any battery-health scaling; NO_BATTERY means the drone could fly it but no eligible pack can (each pack's range is further × health/100 when its health is below 80.0). A pack is eligible when it matches the drone_type, is not RETIRED (cycles ≥ 300 or health < 70.0) and has flown fewer than 6 missions today. A no-fly window covers start ≤ departure < end. Compare distances after rounding the limit to 3 decimals (or work in integer metres) to avoid floating-point surprises.

## Files
| File | What it holds | Rows |
|---|---|---|
| drones.csv | Drones with type, max payload and base range | 5 |
| batteries.csv | Battery packs at the start of the day | 14 |
| zones.csv | Delivery zones | 6 |
| no_fly_windows.csv | No-fly windows for the day | 3 |
| missions.csv | The day's mission requests | 60 |
| commands.txt | Load commands, mission processing and print commands | 7 |

## Column reference
Conventions: dates `YYYY-MM-DD`; timestamps `YYYY-MM-DD HH:MM:SS` (24h, IST, no timezone suffix); money in Rs as plain decimals (no commas, no symbol); percentages as plain numbers (12.5 = 12.5%); booleans `true`/`false`; IDs uppercase with a fixed prefix.

### drones.csv
| Column | Type | Units / format | Allowed values | Notes |
|---|---|---|---|---|
| drone_id | string | DRN-nn | DRN-01 … DRN-05 | Primary key |
| model | string | - |  |  |
| drone_type | string | - | QX-4, HX-6, FW-2 | Batteries must match this |
| max_payload_g | integer | grams |  | Payload above this → OVERWEIGHT |
| base_range_km | decimal | km, 1 dp |  | Range at zero payload |

### batteries.csv
| Column | Type | Units / format | Allowed values | Notes |
|---|---|---|---|---|
| pack_id | string | BAT-Xnn | 14 packs | Primary key; ties in the choice go to the lower pack_id |
| drone_type | string | - | QX-4, HX-6, FW-2 |  |
| capacity_mah | integer | mAh |  | Not used by any rule |
| cycles_used | integer | count | 0–300 | ≥ 300 → RETIRED |
| health_pct | decimal | %, 1 dp | 0–100 | < 70.0 → RETIRED; < 80.0 → range scaled by health/100 |

### zones.csv
| Column | Type | Units / format | Allowed values | Notes |
|---|---|---|---|---|
| zone_id | string | ZN-xxx | 6 zones | Primary key |
| zone_name | string | - |  |  |

### no_fly_windows.csv
| Column | Type | Units / format | Allowed values | Notes |
|---|---|---|---|---|
| window_id | string | NFW-nn |  | Primary key |
| zone_id | string | ZN-xxx | must exist in zones.csv |  |
| start_time | timestamp | YYYY-MM-DD HH:MM:SS |  | Inclusive |
| end_time | timestamp | YYYY-MM-DD HH:MM:SS |  | Exclusive: departing exactly at end_time is allowed |
| reason | string | - |  | Not used by any rule |

### missions.csv
| Column | Type | Units / format | Allowed values | Notes |
|---|---|---|---|---|
| mission_id | string | MSN-nnn | unique (one planted duplicate) |  |
| drone_id | string | DRN-nn | should exist in drones.csv | One planted unknown drone |
| payload_g | integer | grams |  | Includes packaging |
| round_trip_km | decimal | km, 1 dp |  |  |
| zone_id | string | ZN-xxx | must exist in zones.csv |  |
| departure_time | timestamp | YYYY-MM-DD HH:MM:SS | 2026-10-20 |  |
| wind_kmph | decimal | km/h, 1 dp |  | > 25.0 → WIND; 18.0–25.0 → range × 0.9 |
| customer_ref | string | ORD-nnnnn |  | Not used by any rule |

## Command file format
`commands.txt` holds one command per line as `COMMAND_NAME|arg1|arg2|...`. Commands must be processed in file order, top to bottom. Lines starting with `#` are comments and blank lines are ignored.

| Command | Arguments (in order) | Meaning |
|---|---|---|
| LOAD_DRONES / LOAD_BATTERIES / LOAD_ZONES / LOAD_NO_FLY | file | Load the master files |
| PROCESS_MISSIONS | file | Decide every mission in file order and apply battery wear |
| PRINT_DECISIONS | (none) | Print the mission decision log |
| BATTERY_REPORT | YYYY-MM-DD | Print the end-of-day battery fleet status |

`decision` is APPROVED or REJECTED; `reason` is OK for approved missions, otherwise one of DUPLICATE_ID, UNKNOWN_DRONE, OVERWEIGHT, NO_FLY, WIND, OUT_OF_RANGE, NO_BATTERY. `battery_id` is `NONE` when rejected. `effective_range_km` is the range after payload steps and wind (before the 80% reserve and before health scaling) and `max_allowed_km` is 80% of it, after health scaling of the assigned pack when approved; both 2 decimals, `NONE` when the mission was rejected before the range check. `status` is ACTIVE or RETIRED; `health_pct` 1 decimal.

## Planted scenarios
Line numbers count the header row as line 1, so the first data row of a CSV is line 2. For commands.txt the line number is the physical line in the file (comment lines included).

- **Payload of exactly 500 g and 999 g (both one 4 km step)** — missions.csv line 12 (MSN-010, DRN-01, 500 g, 15.0 km, wind 8.0, 08:53:00) and missions.csv line 14 (MSN-012, DRN-02, 999 g, 15.0 km, wind 6.0, 09:00:00): one full 500 g step each → effective range 24 − 4 = 20 km, 80% = 16.0 km → approved. Compare missions.csv line 16 (MSN-014, DRN-01, 1000 g, 15.0 km, wind 7.0, 09:12:00): two steps → 16 km, 80% = 12.8 km → OUT_OF_RANGE.
- **Distance exactly 80% of effective range (allowed)** — missions.csv line 25 (MSN-023, DRN-02, 700 g, 16.0 km, wind 9.0, 11:40:00): 700 g → 20 km effective, 80% = 16.0 km, distance exactly 16.0 → allowed. missions.csv line 26 (MSN-024, DRN-01, 700 g, 16.1 km, wind 9.0, 11:51:00): same load, 16.1 km → OUT_OF_RANGE.
- **Pack at exactly 300 cycles after the morning's missions** — FW-2 long legs (30+ km at 800 g) can only be flown by BAT-F01 (297 cycles, 85.0%, no health scaling); BAT-F02 (72.0%) is scaled down and fails, BAT-F03 (68.5%) is RETIRED from the start. missions.csv line 6 (MSN-004, DRN-05, 800 g, 30.0 km, wind 6.0, 07:40:00), missions.csv line 13 (MSN-011, DRN-05, 800 g, 30.6 km, wind 7.0, 08:55:00) and missions.csv line 22 (MSN-020, DRN-05, 800 g, 31.2 km, wind 8.0, 10:50:00) take BAT-F01 to exactly 300 cycles → RETIRED. The afternoon long leg missions.csv line 36 (MSN-034, DRN-05, 800 g, 30.0 km, wind 7.0, 14:20:00) is then NO_BATTERY. Short FW-2 legs (missions.csv line 9 (MSN-007, DRN-05, 600 g, 18.0 km, wind 5.0, 08:10:00), missions.csv line 42 (MSN-040, DRN-05, 600 g, 17.5 km, wind 8.0, 15:35:00)) go to BAT-F02 because it has fewer cycles.
- **Wind of exactly 18 and exactly 25 km/h** — missions.csv line 37 (MSN-035, DRN-01, 0 g, 17.5 km, wind 18.0, 14:26:00): wind exactly 18.0 → range × 0.9 → 24 × 0.9 × 0.8 = 17.28 km < 17.5 → OUT_OF_RANGE, while missions.csv line 38 (MSN-036, DRN-02, 0 g, 17.5 km, wind 17.0, 14:30:00) (17.0) flies the same 17.5 km. missions.csv line 39 (MSN-037, DRN-01, 300 g, 10.0 km, wind 25.0, 14:52:00): exactly 25.0 is not above 25 → allowed (with the 10% cut); missions.csv line 40 (MSN-038, DRN-02, 300 g, 10.0 km, wind 26.0, 14:59:00): 26.0 → WIND.
- **Departure exactly at a no-fly window start** — No-fly window NFW-01 on ZN-HAL runs 09:30:00–10:30:00. missions.csv line 17 (MSN-015, DRN-02, 400 g, 12.0 km, wind 5.0, 09:30:00) departs exactly at the start → NO_FLY; missions.csv line 19 (MSN-017, DRN-01, 450 g, 11.0 km, wind 4.0, 10:29:59) departs 1 s before the end → NO_FLY; missions.csv line 20 (MSN-018, DRN-02, 400 g, 12.0 km, wind 5.0, 10:30:00) departs exactly at the end → allowed.

Extra traps (realistic things your validation should catch):

- **Payload exactly at the maximum** — missions.csv line 54 (MSN-052, DRN-03, 3000 g, 6.0 km, wind 7.0, 17:20:00) carries exactly 3000 g (the HX-6 maximum) → allowed; missions.csv line 55 (MSN-053, DRN-04, 3001 g, 6.0 km, wind 7.0, 17:29:00) carries 3001 g → OVERWEIGHT.
- **Six missions per pack per day, and health exactly 80.0%** — BAT-H01 has by far the fewest cycles, so it flies the first six HX-6 missions and then hits the 6-per-day limit. The 7th, missions.csv line 33 (MSN-031, DRN-04, 0 g, 30.0 km, wind 10.0, 13:48:00), needs 30.0 km: BAT-H02 is at exactly 80.0% (not below 80, so no scaling: 40 × 0.8 = 32.0 km) and is chosen. If you scale at 80.0% you would wrongly skip BAT-H02 (25.6 km) and BAT-H03 at 79.9% (25.57 km) and pick BAT-H04.
- **Retired at load** — BAT-H05 already has 300 cycles and BAT-F03 is at 68.5% health — both are RETIRED before the first mission and must never be assigned.
- **Unknown drone** — missions.csv line 47 (MSN-045, DRN-07, 800 g, 9.0 km, wind 6.0, 16:11:00) names DRN-07, which is not in drones.csv → rejected with UNKNOWN_DRONE.
- **Duplicate request** — missions.csv line 5 repeats mission id MSN-001 (first seen at line 2) → rejected with DUPLICATE_ID; the first one stands.

## What is NOT in this pack
Expected outputs are not provided for this set. Validate your engine with your own test suite against the rules in your brief (BR-01 … BR-07). A separate hidden input set with the same schema will be used at final evaluation; outputs are compared field-for-field, so follow the column formats above exactly in your own output.

## Output format expected at evaluation
Produce these files (CSV, header row, same conventions as above). Column order matters.

### decisions.csv
One row per missions.csv row, in file order.

Columns in order: `mission_id`, `drone_id`, `departure_time`, `decision`, `reason`, `battery_id`, `effective_range_km`, `max_allowed_km`

### battery_report.csv
One row per pack, ordered by pack_id.

Columns in order: `pack_id`, `drone_type`, `cycles_used`, `health_pct`, `missions_today`, `status`
