package ch.giuruss.boatapp.error;

import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Turns the errors of every controller into Problem Details (RFC 9457).
 * <p>
 * {@link ResponseEntityExceptionHandler} already handles the errors Spring MVC raises, such as malformed JSON or a
 * wrong parameter type (400), and every {@link org.springframework.web.ErrorResponseException}, such as a boat that
 * does not exist (404).
 */
@RestControllerAdvice
class ApiExceptionHandler extends ResponseEntityExceptionHandler {
}
