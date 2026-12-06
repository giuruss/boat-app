package ch.giuruss.boatapp.boat;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import ch.giuruss.boatapp.TestcontainersConfiguration;

/**
 * Runs against PostgreSQL in Testcontainers: the Flyway migration creates the table, and Hibernate checks
 * that the entity matches it ({@code ddl-auto: validate}) before any test runs.
 */
@DataJpaTest
@Import(TestcontainersConfiguration.class)
class BoatRepositoryTest {

	@Autowired
	private BoatRepository boatRepository;

	@Autowired
	private TestEntityManager entityManager;

	@Test
	void savedBoatIsReadBackWithItsGeneratedIdAndCreationDate() {
		Instant createdAt = Instant.parse("2026-12-04T10:15:30.123456Z");
		Boat saved = boatRepository.save(new Boat("Sea Breeze", "A small sailing boat", createdAt));
		// Write to PostgreSQL and empty Hibernate's cache, so that the read below really queries the database.
		entityManager.flush();
		entityManager.clear();

		Boat found = boatRepository.findById(saved.getId()).orElseThrow();

		assertThat(found.getId()).isNotNull();
		assertThat(found.getName()).isEqualTo("Sea Breeze");
		assertThat(found.getDescription()).isEqualTo("A small sailing boat");
		assertThat(found.getCreatedAt()).isEqualTo(createdAt);
	}

	@Test
	void searchFindsTheTextInTheNameOrTheDescriptionIgnoringCaseInTheFixedOrder() {
		saveBoats("Sea Breeze", null, // In the name, with no description.
				"Blue Wave", "A fast SEA kayak", // In the description, in another case.
				"Sunfish", "A small dinghy"); // Nowhere.

		Page<Boat> found = search("sEa", PageRequest.of(0, 10, BoatService.FIXED_ORDER));

		// Newest first: Blue Wave was saved after Sea Breeze.
		assertThat(found.getContent()).extracting(Boat::getName).containsExactly("Blue Wave", "Sea Breeze");
	}

	@Test
	void searchTreatsPercentAndUnderscoreAsTheCharactersTyped() {
		saveBoats("50% off", null, "500 club", null, "my_boat", null, "myXboat", null);

		PageRequest all = PageRequest.of(0, 10, BoatService.FIXED_ORDER);
		// Unescaped, % would match any text and _ any one character: "500 club" and "myXboat" would be found too.
		assertThat(search("50%", all).getContent()).extracting(Boat::getName).containsExactly("50% off");
		assertThat(search("y_b", all).getContent()).extracting(Boat::getName).containsExactly("my_boat");
	}

	@Test
	void searchPagesAndCountsOnlyTheMatchingBoats() {
		saveBoats("Sea 1", null, "Other", null, "Sea 2", null, "Sea 3", null);

		Page<Boat> secondPage = search("sea", PageRequest.of(1, 2, BoatService.FIXED_ORDER));

		assertThat(secondPage.getTotalElements()).isEqualTo(3);
		assertThat(secondPage.getTotalPages()).isEqualTo(2);
		assertThat(secondPage.getContent()).extracting(Boat::getName).containsExactly("Sea 1");
	}

	private Page<Boat> search(String text, PageRequest request) {
		return boatRepository.findByNameContainingIgnoreCaseOrDescriptionContainingIgnoreCase(text, text, request);
	}

	/**
	 * Saves boats from name and description pairs, one minute apart in the given order, on an empty table, then
	 * empties Hibernate's cache so that the search really queries the database.
	 */
	private void saveBoats(String... namesAndDescriptions) {
		boatRepository.deleteAll();
		Instant createdAt = Instant.parse("2026-12-06T10:00:00Z");
		for (int i = 0; i < namesAndDescriptions.length; i += 2) {
			boatRepository.save(new Boat(namesAndDescriptions[i], namesAndDescriptions[i + 1],
					createdAt.plus(i, ChronoUnit.MINUTES)));
		}
		entityManager.flush();
		entityManager.clear();
	}

}
