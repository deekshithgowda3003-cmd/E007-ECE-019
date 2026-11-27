package drone.rules;

import drone.model.NoFlyWindow;

import java.time.LocalTime;
import java.util.Collection;

/** BR-05: departure in [start, end) for the mission's zone is blocked. Exactly at end is allowed. */
public final class NoFlyRule {
    private NoFlyRule() { }

    public static boolean isInside(LocalTime departure, NoFlyWindow w) {
        return !departure.isBefore(w.start()) && departure.isBefore(w.end());
    }

    public static boolean isBlocked(String zone, LocalTime departure, Collection<NoFlyWindow> windows) {
        for (NoFlyWindow w : windows) {
            if (w.zone().equals(zone) && isInside(departure, w)) {
                return true;
            }
        }
        return false;
    }
}
