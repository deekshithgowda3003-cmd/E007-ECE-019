package drone.model;

import java.math.BigDecimal;

public record Drone(String id, String droneType, int maxPayloadG, BigDecimal baseRangeKm) {

    public Drone {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Drone ID is required");
        }
        if (droneType == null || droneType.isBlank()) {
            throw new IllegalArgumentException("Drone type is required");
        }
        if (maxPayloadG <= 0 || baseRangeKm == null || baseRangeKm.signum() <= 0) {
            throw new IllegalArgumentException("Payload and range must be positive");
        }
    }

    /** Old form: the type defaults to the drone id. */
    public Drone(String id, int maxPayloadG, BigDecimal baseRangeKm) {
        this(id, id, maxPayloadG, baseRangeKm);
    }

    public void displayDrone() {
        System.out.println("Drone ID: " + id + " (" + droneType + ")");
        System.out.println("Maximum Payload: " + maxPayloadG + " g");
        System.out.println("Base Range: " + baseRangeKm + " km");
    }
}
