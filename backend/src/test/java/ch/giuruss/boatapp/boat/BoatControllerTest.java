package ch.giuruss.boatapp.boat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;

import ch.giuruss.boatapp.security.SecurityConfiguration;

/**
 * The HTTP contract of /api/boats: status codes, JSON shape, Problem Details, and how page parameters reach the
 * service.
 * <p>
 * Every request carries a mocked login, and those that change data a CSRF token; the security rules themselves are
 * tested in {@link BoatApiSecurityTest}.
 */
@WebMvcTest(BoatController.class)
@Import(SecurityConfiguration.class)
class BoatControllerTest {

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private BoatService boatService;

	@Test
	void listReturnsTheStablePageFormat() throws Exception {
		BoatResponse boat = new BoatResponse(7L, "Sea Breeze", null, Instant.parse("2026-12-04T10:15:30.123456Z"));
		when(boatService.list(any(), any())).thenReturn(new PageImpl<>(List.of(boat), PageRequest.of(0, 10), 1));

		mockMvc.perform(get("/api/boats").with(oidcLogin()))
				.andExpect(status().isOk())
				.andExpect(content().json("""
						{
						  "content": [
						    { "id": 7, "name": "Sea Breeze", "description": null, "createdAt": "2026-12-04T10:15:30.123456Z" }
						  ],
						  "page": { "size": 10, "number": 0, "totalElements": 1, "totalPages": 1 }
						}
						""", JsonCompareMode.STRICT));
	}

	@ParameterizedTest(name = "{0} -> page {1}, size {2}")
	@CsvSource(delimiter = '|', textBlock = """
			/api/boats                 | 0 | 10
			/api/boats?page=3&size=25  | 3 | 25
			/api/boats?size=500        | 0 | 100
			/api/boats?page=-1         | 0 | 10
			/api/boats?size=0          | 0 | 10
			/api/boats?size=abc        | 0 | 10
			""")
	void pageParametersAreAppliedWithTheirLimits(String url, int expectedPage, int expectedSize) throws Exception {
		when(boatService.list(any(), any())).thenReturn(Page.empty());

		mockMvc.perform(get(url).with(oidcLogin())).andExpect(status().isOk());

		ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
		verify(boatService).list(isNull(), pageable.capture());
		assertThat(pageable.getValue().getPageNumber()).isEqualTo(expectedPage);
		assertThat(pageable.getValue().getPageSize()).isEqualTo(expectedSize);
	}

	@Test
	void listPassesTheSearchTextToTheServiceWithThePage() throws Exception {
		when(boatService.list(any(), any())).thenReturn(Page.empty());

		mockMvc.perform(get("/api/boats").param("q", "sea breeze").param("page", "1").with(oidcLogin()))
				.andExpect(status().isOk());

		ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
		verify(boatService).list(eq("sea breeze"), pageable.capture());
		assertThat(pageable.getValue().getPageNumber()).isEqualTo(1);
	}

	@Test
	void listAcceptsASearchTextOf100Characters() throws Exception {
		when(boatService.list(any(), any())).thenReturn(Page.empty());

		mockMvc.perform(get("/api/boats").param("q", "s".repeat(100)).with(oidcLogin())).andExpect(status().isOk());

		verify(boatService).list(eq("s".repeat(100)), any());
	}

	@Test
	void listWithASearchTextOver100CharactersIsA400ProblemDetailListingIt() throws Exception {
		mockMvc.perform(get("/api/boats").param("q", "s".repeat(101)).with(oidcLogin()))
				.andExpect(status().isBadRequest())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(content().json("""
						{ "title": "Bad Request", "status": 400, "detail": "Validation failure",
						  "errors": [ { "field": "q", "message": "Search must be at most 100 characters." } ] }
						""", JsonCompareMode.STRICT));
		verifyNoInteractions(boatService);
	}

	@Test
	void searchWithoutSessionIsA401() throws Exception {
		mockMvc.perform(get("/api/boats").param("q", "sea")).andExpect(status().isUnauthorized());
		verifyNoInteractions(boatService);
	}

	@Test
	void getReturnsTheBoat() throws Exception {
		BoatResponse boat = new BoatResponse(7L, "Sea Breeze", "A small sailing boat",
				Instant.parse("2026-12-04T10:15:30.123456Z"));
		when(boatService.get(7L)).thenReturn(boat);

		mockMvc.perform(get("/api/boats/7").with(oidcLogin()))
				.andExpect(status().isOk())
				.andExpect(content().json("""
						{ "id": 7, "name": "Sea Breeze", "description": "A small sailing boat", "createdAt": "2026-12-04T10:15:30.123456Z" }
						""", JsonCompareMode.STRICT));
	}

	@Test
	void getOfAnUnknownIdIsA404ProblemDetail() throws Exception {
		when(boatService.get(42L)).thenThrow(new BoatNotFoundException(42L));

		mockMvc.perform(get("/api/boats/42").with(oidcLogin()))
				.andExpect(status().isNotFound())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(content().json("""
						{ "title": "Not Found", "status": 404, "detail": "Boat 42 does not exist." }
						""", JsonCompareMode.STRICT));
	}

	@Test
	void getWithANonNumericIdIsA400ProblemDetail() throws Exception {
		mockMvc.perform(get("/api/boats/abc").with(oidcLogin()))
				.andExpect(status().isBadRequest())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(content().json("""
						{ "title": "Bad Request", "status": 400, "detail": "Failed to convert 'id' with value: 'abc'" }
						""", JsonCompareMode.STRICT));
		verifyNoInteractions(boatService);
	}

	@Test
	void createAnswers201WithTheLocationAndTheBoat() throws Exception {
		when(boatService.create(any())).thenReturn(new BoatResponse(7L, "Sea Breeze", "A small sailing boat",
				Instant.parse("2026-12-05T09:30:15.123456Z")));

		// id, createdAt and unknown fields are not part of BoatRequest: they are ignored.
		mockMvc.perform(post("/api/boats").with(oidcLogin()).with(csrf()).contentType(MediaType.APPLICATION_JSON).content("""
				{ "id": 99, "name": "Sea Breeze", "description": "A small sailing boat",
				  "createdAt": "2000-01-01T00:00:00Z", "unknown": true }
				"""))
				.andExpect(status().isCreated())
				.andExpect(header().string(HttpHeaders.LOCATION, "/api/boats/7"))
				.andExpect(content().json("""
						{ "id": 7, "name": "Sea Breeze", "description": "A small sailing boat", "createdAt": "2026-12-05T09:30:15.123456Z" }
						""", JsonCompareMode.STRICT));
		verify(boatService).create(new BoatRequest("Sea Breeze", "A small sailing boat"));
	}

	@Test
	void createAcceptsANameAndADescriptionAtTheirMaximumLength() throws Exception {
		String name = "n".repeat(100);
		String description = "d".repeat(1000);
		when(boatService.create(any())).thenReturn(new BoatResponse(7L, name, description, Instant.now()));

		mockMvc.perform(post("/api/boats").with(oidcLogin()).with(csrf()).contentType(MediaType.APPLICATION_JSON).content("""
				{ "name": "%s", "description": "%s" }
				""".formatted(name, description)))
				.andExpect(status().isCreated());
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("invalidBoats")
	void createWithAnInvalidBoatIsA400ProblemDetailListingEachInvalidField(String requestBody, String expectedErrors)
			throws Exception {
		mockMvc.perform(post("/api/boats").with(oidcLogin()).with(csrf())
				.contentType(MediaType.APPLICATION_JSON).content(requestBody))
				.andExpect(status().isBadRequest())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(content().json("""
						{ "title": "Bad Request", "status": 400, "detail": "Invalid request content.", "errors": %s }
						""".formatted(expectedErrors), JsonCompareMode.STRICT));
		verifyNoInteractions(boatService);
	}

	static Stream<Arguments> invalidBoats() {
		String nameRequired = """
				[ { "field": "name", "message": "Name is required." } ]""";
		return Stream.of(
				Arguments.of("{ }", nameRequired),
				Arguments.of("""
						{ "name": null }""", nameRequired),
				Arguments.of("""
						{ "name": "" }""", nameRequired),
				Arguments.of("""
						{ "name": "   " }""", nameRequired),
				Arguments.of("""
						{ "name": "%s" }""".formatted("n".repeat(101)), """
						[ { "field": "name", "message": "Name must be at most 100 characters." } ]"""),
				Arguments.of("""
						{ "name": "Sea Breeze", "description": "%s" }""".formatted("d".repeat(1001)), """
						[ { "field": "description", "message": "Description must be at most 1000 characters." } ]"""),
				Arguments.of("""
						{ "name": " ", "description": "%s" }""".formatted("d".repeat(1001)), """
						[ { "field": "description", "message": "Description must be at most 1000 characters." },
						  { "field": "name", "message": "Name is required." } ]"""));
	}

	@Test
	void updateReturnsTheUpdatedBoat() throws Exception {
		when(boatService.update(eq(7L), any())).thenReturn(new BoatResponse(7L, "New name", null,
				Instant.parse("2026-12-04T10:15:30.123456Z")));

		mockMvc.perform(put("/api/boats/7").with(oidcLogin()).with(csrf()).contentType(MediaType.APPLICATION_JSON).content("""
				{ "name": "New name" }
				"""))
				.andExpect(status().isOk())
				.andExpect(content().json("""
						{ "id": 7, "name": "New name", "description": null, "createdAt": "2026-12-04T10:15:30.123456Z" }
						""", JsonCompareMode.STRICT));
		verify(boatService).update(7L, new BoatRequest("New name", null));
	}

	@Test
	void updateOfAnUnknownIdIsA404ProblemDetail() throws Exception {
		when(boatService.update(eq(42L), any())).thenThrow(new BoatNotFoundException(42L));

		mockMvc.perform(put("/api/boats/42").with(oidcLogin()).with(csrf()).contentType(MediaType.APPLICATION_JSON).content("""
				{ "name": "New name" }
				"""))
				.andExpect(status().isNotFound())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(content().json("""
						{ "title": "Not Found", "status": 404, "detail": "Boat 42 does not exist." }
						""", JsonCompareMode.STRICT));
	}

	// The validation rules are those of BoatRequest, tested in detail on POST: one case shows PUT applies them.
	@Test
	void updateWithAnInvalidBoatIsA400ProblemDetail() throws Exception {
		mockMvc.perform(put("/api/boats/7").with(oidcLogin()).with(csrf()).contentType(MediaType.APPLICATION_JSON).content("""
				{ "name": " " }
				"""))
				.andExpect(status().isBadRequest())
				.andExpect(content().json("""
						{ "title": "Bad Request", "status": 400, "detail": "Invalid request content.",
						  "errors": [ { "field": "name", "message": "Name is required." } ] }
						""", JsonCompareMode.STRICT));
		verifyNoInteractions(boatService);
	}

	@Test
	void deleteAnswers204WithNoBody() throws Exception {
		mockMvc.perform(delete("/api/boats/7").with(oidcLogin()).with(csrf()))
				.andExpect(status().isNoContent())
				.andExpect(content().string(""));
		verify(boatService).delete(7L);
	}

	@Test
	void deleteOfAnUnknownIdIsA404ProblemDetail() throws Exception {
		doThrow(new BoatNotFoundException(42L)).when(boatService).delete(42L);

		mockMvc.perform(delete("/api/boats/42").with(oidcLogin()).with(csrf()))
				.andExpect(status().isNotFound())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(content().json("""
						{ "title": "Not Found", "status": 404, "detail": "Boat 42 does not exist." }
						""", JsonCompareMode.STRICT));
	}

	@Test
	void createWithMalformedJsonIsA400ProblemDetail() throws Exception {
		mockMvc.perform(post("/api/boats").with(oidcLogin()).with(csrf())
				.contentType(MediaType.APPLICATION_JSON).content("{ \"name\": "))
				.andExpect(status().isBadRequest())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(content().json("""
						{ "title": "Bad Request", "status": 400, "detail": "Failed to read request" }
						""", JsonCompareMode.STRICT));
		verifyNoInteractions(boatService);
	}

}
