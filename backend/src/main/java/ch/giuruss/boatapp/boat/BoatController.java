package ch.giuruss.boatapp.boat;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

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

	// Swagger UI documents only page and size: the API ignores sort, as the order is fixed.
	@GetMapping
	@Parameter(in = ParameterIn.QUERY, name = "page", description = "Page number, starting from 0.",
			schema = @Schema(type = "integer", defaultValue = "0", minimum = "0"))
	@Parameter(in = ParameterIn.QUERY, name = "size", description = "Page size: 10 by default, at most 100.",
			schema = @Schema(type = "integer", defaultValue = "10", minimum = "1", maximum = "100"))
	Page<BoatResponse> list(@Parameter(hidden = true) Pageable pageable) {
		return boatService.list(pageable);
	}

	@GetMapping("/{id}")
	BoatResponse get(@PathVariable long id) {
		return boatService.get(id);
	}

}
