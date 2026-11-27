package drone.engine;

import drone.model.BatteryPack;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** BR-04: among qualifying packs pick the fewest cycles; ties broken by id. */
public final class BatterySelector {
    private static final Comparator<BatteryPack> ORDER =
            Comparator.comparingInt(BatteryPack::getCyclesUsed).thenComparing(BatteryPack::getId);

    private BatterySelector() { }

    public static Optional<BatteryPack> choose(List<BatteryPack> candidates) {
        return candidates.stream().min(ORDER);
    }
}
