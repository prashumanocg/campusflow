package com.campusflow.common;

import java.util.Map;
import java.util.TreeMap;

import org.apache.tomcat.util.http.InvalidParameterException;
import org.hibernate.exception.ConstraintViolationException;
import org.hibernate.exception.DataException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler
    ResponseEntity<ProblemDetail> handleApi(ApiException ex) {
        return respond(ex.code());
    }

    @ExceptionHandler
    ResponseEntity<ProblemDetail> handleUnauthenticated(AuthenticationException ex) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .header(HttpHeaders.WWW_AUTHENTICATE, "Bearer")
                .body(problem(ErrorCode.UNAUTHENTICATED));
    }

    @ExceptionHandler
    ResponseEntity<ProblemDetail> handleForbidden(AccessDeniedException ex) {
        return respond(ErrorCode.FORBIDDEN);
    }

    /** Tomcat throws this for a query string it cannot decode, such as a % without two hex digits. */
    @ExceptionHandler
    ResponseEntity<ProblemDetail> handleUnreadableParameter(InvalidParameterException ex) {
        return respond(ErrorCode.VALIDATION_FAILED);
    }

    /** The services check these rules first. This covers requests that race past those checks. */
    @ExceptionHandler
    ResponseEntity<ProblemDetail> handleDatabaseRejection(DataIntegrityViolationException ex) {
        if (ex.getCause() instanceof ConstraintViolationException violation && violation.getConstraintName() != null) {
            switch (violation.getConstraintName()) {
                case "uq_users_email":
                    return respond(ErrorCode.EMAIL_TAKEN);
                case "uq_registrations_event_student":
                    return respond(ErrorCode.ALREADY_REGISTERED);
                // Times less than a microsecond apart pass validation but are stored as equal.
                case "ck_events_times":
                    return respond(ErrorCode.VALIDATION_FAILED);
                default:
                    break;
            }
        }
        // PostgreSQL cannot store some valid JSON values, such as the \u0000 character.
        if (ex.getCause() instanceof DataException) {
            return respond(ErrorCode.VALIDATION_FAILED);
        }
        return handleUnexpected(ex);
    }

    @ExceptionHandler
    ResponseEntity<ProblemDetail> handleUnexpected(Exception ex) {
        log.error("Unhandled exception", ex);
        return respond(ErrorCode.INTERNAL_ERROR);
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Map<String, String> errors = new TreeMap<>();
        ex.getFieldErrors().forEach(error -> errors.put(error.getField(), error.getDefaultMessage()));
        return handleExceptionInternal(ex, validationProblem(errors), headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(HandlerMethodValidationException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Map<String, String> errors = new TreeMap<>();
        ex.getParameterValidationResults().forEach(result -> result.getResolvableErrors()
                .forEach(error -> errors.put(result.getMethodParameter().getParameterName(), error.getDefaultMessage())));
        return handleExceptionInternal(ex, validationProblem(errors), headers, status, request);
    }

    /** Every error Spring MVC handles itself passes through here, so each one gets a code. */
    @Override
    protected ResponseEntity<Object> createResponseEntity(Object body, HttpHeaders headers, HttpStatusCode status,
            WebRequest request) {
        if (body instanceof ProblemDetail problem
                && (problem.getProperties() == null || !problem.getProperties().containsKey("code"))) {
            problem.setProperty("code", HttpStatus.valueOf(status.value()).name());
        }
        return super.createResponseEntity(body, headers, status, request);
    }

    private static ResponseEntity<ProblemDetail> respond(ErrorCode code) {
        return ResponseEntity.status(code.status()).body(problem(code));
    }

    private static ProblemDetail validationProblem(Map<String, String> errors) {
        ProblemDetail problem = problem(ErrorCode.VALIDATION_FAILED);
        problem.setProperty("errors", errors);
        return problem;
    }

    private static ProblemDetail problem(ErrorCode code) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(code.status(), code.message());
        problem.setProperty("code", code.name());
        return problem;
    }
}
