# ECE-019 Drone Delivery Mission Approval and Battery Planning Engine
**Design document (Week 1 draft)**  |  Language: Java 17  |  Repo: E007-ECE-019

## 1. Overview
A command-file driven engine (no UI). For every mission request it decides APPROVED or REJECTED with a reason code, assigns a battery pack, updates battery wear, and finally prints a mission decision log and a battery fleet status report.

## 2. Business rules
| ID | Rule | Reason code | Implemented in |
|----|------|-------------|----------------|
| BR-01 | Payload (grams, incl. packaging) above the drone's max payload is rejected. Exactly max is allowed. | OVERWEIGHT | `PayloadRule` |
| BR-02 | Effective range = base range - 4 km per full 500 g of payload. Reject if round-trip distance > 80% of effective range (20% reserve). Exactly 80% is allowed. | OUT_OF_RANGE | `RangeRule` |
| BR-03 | A pack below 80% health has usable range scaled by health/100 before the reserve check. A pack with >= 300 cycles or health < 70% is RETIRED and never assigned. | (pack excluded) | `RangeRule`, `BatteryPack` |
| BR-04 | Among non-retired packs of the drone's type that satisfy the range check, pick the fewest cycles; ties broken by id. If none, reject. | NO_BATTERY | `BatterySelector`, `ApprovalEngine` |
| BR-05 | Departure inside a no-fly window for the mission's zone is rejected. Start time is blocked, exact end time is allowed. | NO_FLY | `NoFlyRule` |
| BR-06 | Wind > 25 km/h is rejected. Wind from 18 to 25 km/h (inclusive) reduces effective range by a further 10%. | WIND | `WeatherRule`, `RangeRule` |
| BR-07 | Each approved mission adds 1 cycle and reduces health by 0.1% (rounded to 1 decimal). A pack flies at most 6 missions per day. | (pack excluded when full) | `BatteryPack` |

## 3. Domain model
- `Drone` (id, maxPayloadG, baseRangeKm)
- `BatteryPack` (id, droneType, capacityMah, cyclesUsed, healthPct, missionsToday)
- `NoFlyWindow` (zone, start, end)
- `MissionRequest` (id, droneId, payloadG, distanceKm, zone, departure, windKmh)
- `Decision` (missionId, approved, reason, batteryId)
- `Reason` enum: OK, OVERWEIGHT, OUT_OF_RANGE, NO_BATTERY, NO_FLY, WIND, UNKNOWN_DRONE

## 4. Check order
1. Drone exists (else UNKNOWN_DRONE)
2. BR-01 payload -> OVERWEIGHT
3. BR-06 wind > 25 -> WIND
4. BR-05 no-fly -> NO_FLY
5. Collect eligible packs: matching drone type, not RETIRED, fewer than 6 missions today. None -> NO_BATTERY
6. For each eligible pack compute usable range: payload step reduction, then wind reduction, then health scaling. Apply the 80% reserve check to that usable range. None pass -> OUT_OF_RANGE
7. BR-04 choose the fewest cycles, tie by id
8. BR-07 update cycles, health, missions today

### Why this order
- Cheap, pack-independent rejections (payload, wind, no-fly) come first. They do not depend on any battery.
- Range is computed **after** health and wind adjustments because both shrink the range the drone can actually fly. The 20% reserve is a safety margin on the *real* usable range, so applying it to the unadjusted range would approve missions that could not be flown safely.
- Health scaling is per pack, so the range check must happen per pack, before the choice of the fewest-cycle pack.

## 5. Numeric handling
- Health, range, distance and wind use `BigDecimal` so "exactly 80%" and 0.1 steps are exact (no floating-point drift).
- Payload steps use integer division: `payloadG / 500`.
- Times use `java.time.LocalTime`; no-fly test is `!t.isBefore(start) && t.isBefore(end)`.

## 6. Assumptions (to confirm on the email thread)
| # | Assumption | Question for support |
|---|-----------|----------------------|
| A1 | A battery's "drone type" equals the drone id. | Is drone type the drone id or a separate model name? |
| A2 | If no eligible pack exists (retired, wrong type, daily cap) -> NO_BATTERY. If eligible packs exist but none pass the range check -> OUT_OF_RANGE. | Which code when every pack fails the range check? |
| A3 | When several checks fail, the first in the check order wins (OVERWEIGHT, WIND, NO_FLY, then battery/range). | Confirm the expected precedence. |
| A4 | The 6-missions-per-day cap counts approved missions only. | Confirm. |
| A5 | Retirement takes effect immediately after the mission that reaches 300 cycles or health < 70%. | Confirm. |
| A6 | No-fly windows do not cross midnight. | Confirm. |
| A7 | Fleet report lists RETIRED status for packs that meet BR-03 at end of day. | Need the exact report format (Week 2 sample). |
| A8 | The command-file format (DRONE, BATTERY, NOFLY, MISSION lines, # comments) is a draft. | Send us a sample command file and the exact report format. |
| A9 | DRONE lines must come before the BATTERY lines that reference them. Duplicate drone, battery and mission IDs are rejected. | Confirm that command files list drones first, and that duplicate IDs should be errors. |

## 7. Status
| Item | Status |
|------|--------|
| Models, rules, engine | Done (Week 1) |
| JUnit tests for every BR and edge case | Done (Week 1) |
| Command-file parser | Done (draft format, see A8) |
| Decision log and fleet report printer | Done (draft format) |
| Input validation (duplicates, unknown drone, ranges, times) | Done (see A9) |
| Validation, README, PDF, demo video | Weeks 3 to 4 |
