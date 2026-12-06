package ch.giuruss.boatapp.boat;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import ch.giuruss.boatapp.TestcontainersConfiguration;

/**
 * The normal path of each endpoint, through the whole backend, against PostgreSQL in Testcontainers.
 * <p>
 * Every request carries a mocked login, and those that change data a CSRF token: no Keycloak runs.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class BoatApiIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private BoatRepository boatRepository;

	@BeforeEach
	void emptyTheFleet() {
		boatRepository.deleteAll();
	}

	@Test
	void listReturnsNewestFirstWithTheIdBreakingTies() throws Exception {
		Instant earlier = Instant.parse("2026-12-01T08:00:00Z");
		Instant later = Instant.parse("2026-12-02T08:00:00Z");
		boatRepository.save(new Boat("Oldest", null, earlier));
		boatRepository.save(new Boat("Same date, lower id", null, later));
		boatRepository.save(new Boat("Same date, higher id", null, later));

		mockMvc.perform(get("/api/boats").with(oidcLogin()))
				.andExpect(status().isOk())
				// contains() checks the elements in this exact order.
				.andExpect(jsonPath("$.content[*].name")
						.value(contains("Same date, higher id", "Same date, lower id", "Oldest")))
				.andExpect(jsonPath("$.page.size").value(10))
				.andExpect(jsonPath("$.page.number").value(0))
				.andExpect(jsonPath("$.page.totalElements").value(3))
				.andExpect(jsonPath("$.page.totalPages").value(1));
	}

	@Test
	void searchReturnsOnlyTheMatchingBoatsNewestFirst() throws Exception {
		boatRepository.save(new Boat("Sea Breeze", null, Instant.parse("2026-12-01T08:00:00Z")));
		boatRepository.save(new Boat("Sunfish", "A small dinghy", Instant.parse("2026-12-02T08:00:00Z")));
		boatRepository.save(new Boat("Blue Wave", "A fast sea kayak", Instant.parse("2026-12-03T08:00:00Z")));

		mockMvc.perform(get("/api/boats").param("q", " SEA ").with(oidcLogin()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content[*].name").value(contains("Blue Wave", "Sea Breeze")))
				.andExpect(jsonPath("$.page.totalElements").value(2))
				.andExpect(jsonPath("$.page.totalPages").value(1));
	}

	@Test
	void listOfAnEmptyFleetIsAnEmptyPage() throws Exception {
		mockMvc.perform(get("/api/boats").with(oidcLogin()))
				.andExpect(status().isOk())
				.andExpect(content().json("""
						{
						  "content": [],
						  "page": { "size": 10, "number": 0, "totalElements": 0, "totalPages": 0 }
						}
						""", JsonCompareMode.STRICT));
	}

	@Test
	void getReturnsTheStoredBoat() throws Exception {
		Boat saved = boatRepository.save(
				new Boat("Sea Breeze", "A small sailing boat", Instant.parse("2026-12-04T10:15:30.123456Z")));

		mockMvc.perform(get("/api/boats/" + saved.getId()).with(oidcLogin()))
				.andExpect(status().isOk())
				.andExpect(content().json("""
						{ "id": %d, "name": "Sea Breeze", "description": "A small sailing boat", "createdAt": "2026-12-04T10:15:30.123456Z" }
						""".formatted(saved.getId()), JsonCompareMode.STRICT));
	}

	@Test
	void createdBoatIsReadBackIdenticalThroughItsLocation() throws Exception {
		MvcResult created = mockMvc.perform(post("/api/boats").with(oidcLogin()).with(csrf()).contentType(MediaType.APPLICATION_JSON).content("""
				{ "name": "  Sea Breeze ", "description": "  " }
				"""))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.name").value("Sea Breeze"))
				.andExpect(jsonPath("$.description").value(nullValue()))
				.andReturn();

		// With the real clock: the creation date returned at creation must equal the one PostgreSQL stored.
		mockMvc.perform(get(created.getResponse().getHeader(HttpHeaders.LOCATION)).with(oidcLogin()))
				.andExpect(status().isOk())
				.andExpect(content().json(created.getResponse().getContentAsString(), JsonCompareMode.STRICT));
	}

	@Test
	void deletedBoatIsGone() throws Exception {
		Boat saved = boatRepository.save(new Boat("Sea Breeze", null, Instant.parse("2026-12-04T10:15:30.123456Z")));

		mockMvc.perform(delete("/api/boats/" + saved.getId()).with(oidcLogin()).with(csrf()))
				.andExpect(status().isNoContent());

		mockMvc.perform(get("/api/boats/" + saved.getId()).with(oidcLogin())).andExpect(status().isNotFound());
	}

	@Test
	void updatedBoatIsStoredWithItsCreationDateUnchanged() throws Exception {
		Boat saved = boatRepository.save(
				new Boat("Old name", "Old description", Instant.parse("2026-12-04T10:15:30.123456Z")));
		String expected = """
				{ "id": %d, "name": "New name", "description": "New description", "createdAt": "2026-12-04T10:15:30.123456Z" }
				""".formatted(saved.getId());

		mockMvc.perform(put("/api/boats/" + saved.getId()).with(oidcLogin()).with(csrf()).contentType(MediaType.APPLICATION_JSON).content("""
				{ "name": "New name", "description": "New description" }
				"""))
				.andExpect(status().isOk())
				.andExpect(content().json(expected, JsonCompareMode.STRICT));

		// Read back in a new request: the change was saved when the transaction committed.
		mockMvc.perform(get("/api/boats/" + saved.getId()).with(oidcLogin()))
				.andExpect(status().isOk())
				.andExpect(content().json(expected, JsonCompareMode.STRICT));
	}

}
