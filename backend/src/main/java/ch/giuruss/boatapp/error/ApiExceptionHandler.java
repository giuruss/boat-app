package ch.giuruss.boatapp.error;

import java.util.Comparator;
import java.util.List;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Turns the errors of every controller into Problem Details (RFC 9457).
 * <p>
 * {@link ResponseEntityExceptionHandler} already handles the errors Spring MVC raises, such as malformed JSON or a
 * wrong parameter type (400), and every {@link org.springframework.web.ErrorResponseException}, such as a boat that
 * does not exist (404). The additions are the list of invalid fields or parameters on validation errors, and the 401
 * and 403 answers of the API, which the security configuration hands over to this class.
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
			.toList();
		ProblemDetail body = ex.getBody();
		body.setProperty("errors", sorted(errors));
		return handleExceptionInternal(ex, body, headers, status, request);
	}

	/**
	 * The same "errors" list for an invalid request parameter, such as a search text that is too long. The field is
	 * the parameter's name.
	 */
	@Override
	protected ResponseEntity<Object> handleHandlerMethodValidationException(HandlerMethodValidationException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		List<FieldErrorResponse> errors = ex.getParameterValidationResults()
			.stream()
			.flatMap(result -> result.getResolvableErrors()
				.stream()
				.map(error -> new FieldErrorResponse(result.getMethodParameter().getParameterName(),
						error.getDefaultMessage())))
			.toList();
		ProblemDetail body = ex.getBody();
		body.setProperty("errors", sorted(errors));
		return handleExceptionInternal(ex, body, headers, status, request);
	}

	private static List<FieldErrorResponse> sorted(List<FieldErrorResponse> errors) {
		return errors.stream()
			.sorted(Comparator.comparing(FieldErrorResponse::field).thenComparing(FieldErrorResponse::message))
			.toList();
	}

	/**
	 * A request without a session, handed over by the security configuration.
	 */
	@ExceptionHandler(AuthenticationException.class)
	ProblemDetail handleAuthentication(AuthenticationException ex) {
		return ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, "Authentication is required.");
	}

	/**
	 * A request that changes data without a valid CSRF token, handed over by the security configuration.
	 */
	@ExceptionHandler(CsrfException.class)
	ProblemDetail handleCsrf(CsrfException ex) {
		return ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, "The CSRF token is missing or invalid.");
	}

	/**
	 * Any other refusal handed over by the security configuration, so that it never goes without an answer.
	 */
	@ExceptionHandler(AccessDeniedException.class)
	ProblemDetail handleAccessDenied(AccessDeniedException ex) {
		return ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, "Access is denied.");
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
