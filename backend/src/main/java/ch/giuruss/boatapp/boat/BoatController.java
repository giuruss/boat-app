package ch.giuruss.boatapp.boat;

import java.net.URI;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;

@RestController
@RequestMapping("/api/boats")
class BoatController {

	private final BoatService boatService;

	BoatController(BoatService boatService) {
		this.boatService = boatService;
	}

	// Swagger UI documents q, page and size, but not sort: the API ignores it, as the order is fixed.
	@GetMapping
	@Parameter(in = ParameterIn.QUERY, name = "page", description = "Page number, starting from 0.",
			schema = @Schema(type = "integer", defaultValue = "0", minimum = "0"))
	@Parameter(in = ParameterIn.QUERY, name = "size", description = "Page size: 10 by default, at most 100.",
			schema = @Schema(type = "integer", defaultValue = "10", minimum = "1", maximum = "100"))
	Page<BoatResponse> list(
			@Parameter(description = "Search text: only the boats whose name or description contains it, ignoring "
					+ "case. Empty means no filter.")
			@RequestParam(name = "q", required = false)
			@Size(max = 100, message = "Search must be at most 100 characters.") String q,
			@Parameter(hidden = true) Pageable pageable) {
		return boatService.list(q, pageable);
	}

	@GetMapping("/{id}")
	BoatResponse get(@PathVariable long id) {
		return boatService.get(id);
	}

	/**
	 * Answers 201 Created, with the new boat's address in the Location header. The address is relative
	 * (/api/boats/{id}), so it stays right behind the reverse proxy.
	 */
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED) // For the OpenAPI documentation; the ResponseEntity sets the same status.
	ResponseEntity<BoatResponse> create(@Valid @RequestBody BoatRequest request) {
		BoatResponse created = boatService.create(request);
		URI location = UriComponentsBuilder.fromPath("/api/boats/{id}").buildAndExpand(created.id()).toUri();
		return ResponseEntity.created(location).body(created);
	}

	/**
	 * Replaces the whole boat (name and description) and returns it.
	 */
	@PutMapping("/{id}")
	BoatResponse update(@PathVariable long id, @Valid @RequestBody BoatRequest request) {
		return boatService.update(id, request);
	}

	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@PathVariable long id) {
		boatService.delete(id);
	}

}
