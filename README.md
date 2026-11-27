# E007-ECE-019: Drone Delivery Mission Approval and Battery Planning Engine

Command-file driven pre-flight approval engine for drone deliveries (Java 17, no UI).

## Team
- DEEKSHITH GOWDA J


## Build and test
```
mvn test
mvn package
```

The test suite checks rejection priority: `OVERWEIGHT` before `NO_FLY`, and
`NO_FLY` before `WIND`. It also distinguishes `OUT_OF_RANGE` (the drone cannot
meet the distance limit) from `NO_BATTERY` (the drone can meet it, but no
eligible battery can after health scaling).

## Run
```
java -cp target/classes drone.Main data/pack/commands.txt
```

The command file is processed in order. By default, reports are written to
`output/`; an optional second argument selects another output directory:

```
java -cp target/classes drone.Main data/pack/commands.txt output
```

## Command file format
```
LOAD_DRONES|drones.csv
LOAD_BATTERIES|batteries.csv
LOAD_ZONES|zones.csv
LOAD_NO_FLY|no_fly_windows.csv
PROCESS_MISSIONS|missions.csv
PRINT_DECISIONS
BATTERY_REPORT|2026-10-20
```
Commands use `|` separators and are resolved relative to the command file's
folder. Blank lines and lines starting with `#` are ignored. The program writes
`decisions.csv` and `battery_report.csv` to the output directory.
## Docs
See `design.md` for the business rules (BR-01 to BR-07), check order and assumptions.

