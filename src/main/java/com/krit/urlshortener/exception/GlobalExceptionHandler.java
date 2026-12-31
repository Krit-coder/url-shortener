package com.krit.urlshortener.exception;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.*;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    // 400: a field failed validation
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {

        Map<String, String> errors = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(fe -> errors.put(fe.getField(), fe.getDefaultMessage()));

        ProblemDetail problem = ex.getBody();
        problem.setTitle("Validation failed");
        problem.setDetail("One or more fields are invalid");
        problem.setProperty("errors", errors);
        return ResponseEntity.status(status).headers(headers).body(problem);
    }

    // 400: right shape, but not allowed
    @ExceptionHandler(InvalidUrlRequestException.class)
    public ProblemDetail handleInvalidRequest(InvalidUrlRequestException ex) {
        return problem(HttpStatus.BAD_REQUEST, "Invalid request", ex.getMessage());
    }

    // 401: the client must say who it is
    @ExceptionHandler(InvalidApiKeyException.class)
    public ResponseEntity<ProblemDetail> handleInvalidApiKey(InvalidApiKeyException ex) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .header(HttpHeaders.WWW_AUTHENTICATE, "ApiKey")
                .body(problem(HttpStatus.UNAUTHORIZED, "Invalid API key", ex.getMessage()));
    }

    // 403: we know who it is, but the link isn't theirs
    @ExceptionHandler(NotLinkOwnerException.class)
    public ProblemDetail handleNotOwner(NotLinkOwnerException ex) {
        return problem(HttpStatus.FORBIDDEN, "Not your link", ex.getMessage());
    }

    // 429: Retry-After tells the client when to come back
    @ExceptionHandler(RateLimitExceededException.class)
    public ResponseEntity<ProblemDetail> handleRateLimit(RateLimitExceededException ex) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(ex.getRetryAfterSeconds()))
                .body(problem(HttpStatus.TOO_MANY_REQUESTS, "Rate limit exceeded",
                        "Try again in " + ex.getRetryAfterSeconds() + " s"));
    }

    // 409
    @ExceptionHandler(AliasAlreadyTakenException.class)
    public ProblemDetail handleAliasTaken(AliasAlreadyTakenException ex) {
        return problem(HttpStatus.CONFLICT, "Alias already taken", ex.getMessage());
    }

    // 404: this code never existed
    @ExceptionHandler(ShortUrlNotFoundException.class)
    public ProblemDetail handleNotFound(ShortUrlNotFoundException ex) {
        return problem(HttpStatus.NOT_FOUND, "Short link not found", ex.getMessage());
    }

    // 410: it existed, but it is finished
    @ExceptionHandler(ShortUrlGoneException.class)
    public ProblemDetail handleGone(ShortUrlGoneException ex) {
        return problem(HttpStatus.GONE, "Short link no longer available", ex.getMessage());
    }

    // 500: log the details, never send them to the client
    @ExceptionHandler(Exception.class)
    public ProblemDetail handleUnexpected(Exception ex) {
        log.error("Unexpected error", ex);
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "Internal server error",
                "Something went wrong. Please try again later.");
    }

    private ProblemDetail problem(HttpStatus status, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        return problem;
    }
}