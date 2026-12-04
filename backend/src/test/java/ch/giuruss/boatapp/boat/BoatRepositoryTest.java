package ch.giuruss.boatapp.boat;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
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

}
