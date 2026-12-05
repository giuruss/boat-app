package ch.giuruss.boatapp.error;

import java.util.Comparator;
import java.util.List;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Turns the errors of every controller into Problem Details (RFC 9457).
 * <p>
 * {@link ResponseEntityExceptionHandler} already handles the errors Spring MVC raises, such as malformed JSON or a
 * wrong parameter type (400), and every {@link org.springframework.web.ErrorResponseException}, such as a boat that
 * does not exist (404). The only addition is the list of invalid fields on validation errors.
 */
@RestControllerAdvice
class ApiExceptionHandler extends ResponseEntityExceptionHandler {

	/**
	 * Adds an "errors" list to the 400 response, with each invalid field and its message, so that the frontend can
	 * show each message under its field. Sorted by field, so the order does not depend on the validator.
	 */
	@Override
	protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		List<FieldErrorResponse> errors = ex.getBindingResult()
			.getFieldErrors()
			.stream()
			.map(FieldErrorResponse::of)
			.sorted(Comparator.comparing(FieldErrorResponse::field).thenComparing(FieldErrorResponse::message))
			.toList();
		ProblemDetail body = ex.getBody();
		body.setProperty("errors", errors);
		return handleExceptionInternal(ex, body, headers, status, request);
	}

	/**
	 * One invalid field and its message, as listed in a 400 validation error.
	 */
	record FieldErrorResponse(String field, String message) {

		static FieldErrorResponse of(FieldError error) {
			return new FieldErrorResponse(error.getField(), error.getDefaultMessage());
		}

	}

}
