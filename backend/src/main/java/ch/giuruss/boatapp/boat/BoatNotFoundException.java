package ch.giuruss.boatapp.boat;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

/**
 * Thrown when no boat has the requested id. As an {@link ErrorResponseException}, it carries its own
 * Problem Details body: 404 with a clear detail.
 */
class BoatNotFoundException extends ErrorResponseException {

	BoatNotFoundException(long id) {
		super(HttpStatus.NOT_FOUND, ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, "Boat " + id + " does not exist."),
				null);
	}

}
