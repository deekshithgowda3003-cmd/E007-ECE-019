package drone.model;

import java.time.LocalTime;

/** A no-fly period for a zone. Start is blocked, end is allowed (BR-05). */
public record NoFlyWindow(String zone, LocalTime start, LocalTime end) { }
