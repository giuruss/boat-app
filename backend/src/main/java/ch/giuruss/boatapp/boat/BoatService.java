package ch.giuruss.boatapp.boat;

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

	BoatService(BoatRepository boatRepository) {
		this.boatRepository = boatRepository;
	}

	/**
	 * Returns the requested page in the fixed order; any sort requested by the client is ignored.
	 */
	@Transactional(readOnly = true)
	Page<BoatResponse> list(Pageable pageable) {
		PageRequest request = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), FIXED_ORDER);
		return boatRepository.findAll(request).map(BoatResponse::from);
	}

	@Transactional(readOnly = true)
	BoatResponse get(long id) {
		return boatRepository.findById(id).map(BoatResponse::from).orElseThrow(() -> new BoatNotFoundException(id));
	}

}
