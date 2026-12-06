package ch.giuruss.boatapp.boat;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class BoatService {

	/**
	 * Newest first; the id breaks ties between equal dates, so consecutive pages never repeat or skip a boat.
	 */
	static final Sort FIXED_ORDER = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));

	private final BoatRepository boatRepository;

	private final Clock clock;

	BoatService(BoatRepository boatRepository, Clock clock) {
		this.boatRepository = boatRepository;
		this.clock = clock;
	}

	/**
	 * Returns the requested page in the fixed order; any sort requested by the client is ignored. With a search text,
	 * only the boats whose name or description contains it, ignoring case; a missing or blank text means no filter.
	 */
	@Transactional(readOnly = true)
	Page<BoatResponse> list(String search, Pageable pageable) {
		PageRequest request = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), FIXED_ORDER);
		if (search == null || search.isBlank()) {
			return boatRepository.findAll(request).map(BoatResponse::from);
		}
		String text = search.strip();
		return boatRepository.findByNameContainingIgnoreCaseOrDescriptionContainingIgnoreCase(text, text, request)
			.map(BoatResponse::from);
	}

	@Transactional(readOnly = true)
	BoatResponse get(long id) {
		return boatRepository.findById(id).map(BoatResponse::from).orElseThrow(() -> new BoatNotFoundException(id));
	}

	/**
	 * Creates a boat from an already validated request. The server sets the creation date.
	 */
	@Transactional
	BoatResponse create(BoatRequest request) {
		// PostgreSQL stores microseconds: truncating here makes the date returned at creation equal the date read back.
		Instant createdAt = Instant.now(clock).truncatedTo(ChronoUnit.MICROS);
		Boat boat = new Boat(request.name().strip(), normalizeDescription(request.description()), createdAt);
		return BoatResponse.from(boatRepository.save(boat));
	}

	/**
	 * Replaces the name and description of a boat from an already validated request. The id and the creation date
	 * never change. The boat is managed by JPA inside the transaction, so the changes are saved when it commits.
	 */
	@Transactional
	BoatResponse update(long id, BoatRequest request) {
		Boat boat = boatRepository.findById(id).orElseThrow(() -> new BoatNotFoundException(id));
		boat.setName(request.name().strip());
		boat.setDescription(normalizeDescription(request.description()));
		return BoatResponse.from(boat);
	}

	/**
	 * Deletes a boat. Spring Data's deleteById ignores an unknown id silently, so the boat is loaded first: an unknown
	 * id answers 404.
	 */
	@Transactional
	void delete(long id) {
		Boat boat = boatRepository.findById(id).orElseThrow(() -> new BoatNotFoundException(id));
		boatRepository.delete(boat);
	}

	/**
	 * Trims the description, and stores an empty or blank one as null: one single way to say a boat has none.
	 */
	private static String normalizeDescription(String description) {
		return description == null || description.isBlank() ? null : description.strip();
	}

}
