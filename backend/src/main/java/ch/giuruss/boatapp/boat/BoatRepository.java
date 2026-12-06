package ch.giuruss.boatapp.boat;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BoatRepository extends JpaRepository<Boat, Long> {

	/**
	 * Boats whose name or description contains the given text, ignoring case. Spring Data escapes {@code %} and
	 * {@code _} in the text, so they are searched as typed. The text is passed twice, once per field.
	 */
	Page<Boat> findByNameContainingIgnoreCaseOrDescriptionContainingIgnoreCase(String name, String description,
			Pageable pageable);

}
