package ch.giuruss.boatapp.boat;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * A boat as the client sends it to create or update it. It has no id and no creation date: the server sets them.
 */
public record BoatRequest(

		@NotBlank(message = "Name is required.")
		@Size(max = 100, message = "Name must be at most 100 characters.")
		String name,

		@Size(max = 1000, message = "Description must be at most 1000 characters.")
		String description) {
}
