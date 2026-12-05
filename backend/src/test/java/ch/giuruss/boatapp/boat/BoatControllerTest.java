package ch.giuruss.boatapp.boat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;

/**
 * The HTTP contract of /api/boats: status codes, JSON shape, Problem Details, and how page parameters reach the
 * service.
 */
@WebMvcTest(BoatController.class)
class BoatControllerTest {

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private BoatService boatService;

	@Test
	void listReturnsTheStablePageFormat() throws Exception {
		BoatResponse boat = new BoatResponse(7L, "Sea Breeze", null, Instant.parse("2026-12-04T10:15:30.123456Z"));
		when(boatService.list(any())).thenReturn(new PageImpl<>(List.of(boat), PageRequest.of(0, 10), 1));

		mockMvc.perform(get("/api/boats"))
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
		when(boatService.list(any())).thenReturn(Page.empty());

		mockMvc.perform(get(url)).andExpect(status().isOk());

		ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
		verify(boatService).list(pageable.capture());
		assertThat(pageable.getValue().getPageNumber()).isEqualTo(expectedPage);
		assertThat(pageable.getValue().getPageSize()).isEqualTo(expectedSize);
	}

	@Test
	void getReturnsTheBoat() throws Exception {
		BoatResponse boat = new BoatResponse(7L, "Sea Breeze", "A small sailing boat",
				Instant.parse("2026-12-04T10:15:30.123456Z"));
		when(boatService.get(7L)).thenReturn(boat);

		mockMvc.perform(get("/api/boats/7"))
				.andExpect(status().isOk())
				.andExpect(content().json("""
						{ "id": 7, "name": "Sea Breeze", "description": "A small sailing boat", "createdAt": "2026-12-04T10:15:30.123456Z" }
						""", JsonCompareMode.STRICT));
	}

	@Test
	void getOfAnUnknownIdIsA404ProblemDetail() throws Exception {
		when(boatService.get(42L)).thenThrow(new BoatNotFoundException(42L));

		mockMvc.perform(get("/api/boats/42"))
				.andExpect(status().isNotFound())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(content().json("""
						{ "title": "Not Found", "status": 404, "detail": "Boat 42 does not exist." }
						""", JsonCompareMode.STRICT));
	}

	@Test
	void getWithANonNumericIdIsA400ProblemDetail() throws Exception {
		mockMvc.perform(get("/api/boats/abc"))
				.andExpect(status().isBadRequest())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(content().json("""
						{ "title": "Bad Request", "status": 400, "detail": "Failed to convert 'id' with value: 'abc'" }
						""", JsonCompareMode.STRICT));
		verifyNoInteractions(boatService);
	}

}
