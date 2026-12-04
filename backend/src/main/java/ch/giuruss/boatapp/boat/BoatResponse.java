package ch.giuruss.boatapp.boat;

import java.time.Instant;

/**
 * A boat as the API returns it. The JPA entity never leaves the backend.
 */
public record BoatResponse(Long id, String name, String description, Instant createdAt) {

	static BoatResponse from(Boat boat) {
		return new BoatResponse(boat.getId(), boat.getName(), boat.getDescription(), boat.getCreatedAt());
	}

}
