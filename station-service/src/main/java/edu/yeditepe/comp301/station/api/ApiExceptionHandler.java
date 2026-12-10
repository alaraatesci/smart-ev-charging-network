package edu.yeditepe.comp301.station.api;

import edu.yeditepe.comp301.station.service.InvalidFilterException;
import edu.yeditepe.comp301.station.service.ResourceNotFoundException;
import java.net.URI;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Maps exceptions to RFC 9457 {@link ProblemDetail} responses with {@code application/problem+json}.
 * Framework errors (404 unknown route, 405, 406, ...) are handled by the base class in the same format.
 */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(ResourceNotFoundException.class)
    ResponseEntity<ProblemDetail> handleNotFound(ResourceNotFoundException ex) {
        return problem(HttpStatus.NOT_FOUND, "Resource not found", ex.getMessage(), null);
    }

    @ExceptionHandler(InvalidFilterException.class)
    ResponseEntity<ProblemDetail> handleInvalidFilter(InvalidFilterException ex) {
        return problem(HttpStatus.BAD_REQUEST, "Invalid request parameter", ex.getMessage(), ex.getParameter());
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ResponseEntity<ProblemDetail> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        String detail = "id".equals(ex.getName())
                ? "Parameter 'id' must be a positive integer."
                : "Parameter '" + ex.getName() + "' has an invalid value.";
        return problem(HttpStatus.BAD_REQUEST, "Invalid request parameter", detail, ex.getName());
    }

    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(
            HandlerMethodValidationException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String parameter = ex.getParameterValidationResults().stream()
                .findFirst()
                .map(result -> result.getMethodParameter().getParameterName())
                .orElse("request");
        String detail = "id".equals(parameter)
                ? "Parameter 'id' must be a positive integer."
                : "Parameter '" + parameter + "' is invalid.";
        return ResponseEntity.badRequest()
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(build(HttpStatus.BAD_REQUEST, "Invalid request parameter", detail, parameter));
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ProblemDetail> handleUnexpected(Exception ex) {
        log.error("Unexpected error", ex);
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "Internal server error",
                "An unexpected error occurred. Please try again later.", null);
    }

    private static ResponseEntity<ProblemDetail> problem(HttpStatus status, String title, String detail,
                                                         String parameter) {
        return ResponseEntity.status(status)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(build(status, title, detail, parameter));
    }

    private static ProblemDetail build(HttpStatus status, String title, String detail, String parameter) {
        ProblemDetail body = ProblemDetail.forStatusAndDetail(status, detail);
        body.setTitle(title);
        if (parameter != null) {
            body.setProperty("parameter", parameter);
        }
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            body.setInstance(URI.create(attributes.getRequest().getRequestURI()));
        }
        return body;
    }
}
