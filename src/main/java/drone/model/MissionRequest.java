package drone.model;

import java.math.BigDecimal;
import java.time.LocalTime;

/** One mission request. payloadG includes packaging; distanceKm is the round-trip distance. */
public record MissionRequest(String id, String droneId, int payloadG, BigDecimal distanceKm,
                             String zone, LocalTime departure, BigDecimal windKmh) { }
