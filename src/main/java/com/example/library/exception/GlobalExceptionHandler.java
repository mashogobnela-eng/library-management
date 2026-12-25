package com.example.library.exception;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.MessageSource;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.LocaleResolver;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Turns exceptions thrown by controllers and services into consistent JSON error responses
 * in the client's language, and logs each of them once.
 *
 * <p>Log entries hold the message key and field names, never the rejected values: those can be
 * passwords or personal data.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private final MessageSource messageSource;
    private final LocaleResolver localeResolver;

    public GlobalExceptionHandler(MessageSource messageSource, LocaleResolver localeResolver) {
        this.messageSource = messageSource;
        this.localeResolver = localeResolver;
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ApiError> handleAuthentication(AuthenticationException ex, HttpServletRequest request) {
        return build(HttpStatus.UNAUTHORIZED, "error.unauthorized", request);
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiError> handleNotFound(ResourceNotFoundException ex, HttpServletRequest request) {
        return build(HttpStatus.NOT_FOUND, ex, request);
    }

    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<ApiError> handleConflict(ConflictException ex, HttpServletRequest request) {
        return build(HttpStatus.CONFLICT, ex, request);
    }

    /** Also covers {@link InvalidFileException}. */
    @ExceptionHandler(BadRequestException.class)
    public ResponseEntity<ApiError> handleBadRequest(BadRequestException ex, HttpServletRequest request) {
        return build(HttpStatus.BAD_REQUEST, ex, request);
    }

    /** @Valid failed on a @RequestBody or @ModelAttribute object. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException ex, HttpServletRequest request) {
        Locale locale = localeResolver.resolveLocale(request);
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            fieldErrors.merge(error.getField(), text(error, locale), (a, b) -> a + "; " + b);
        }
        ex.getBindingResult().getGlobalErrors()
                .forEach(error -> fieldErrors.put(error.getObjectName(), text(error, locale)));
        return validationFailed(fieldErrors, request);
    }

    /** Constraint annotations on @RequestParam / @PathVariable failed (e.g. size=0). */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ApiError> handleMethodValidation(HandlerMethodValidationException ex,
                                                           HttpServletRequest request) {
        Locale locale = localeResolver.resolveLocale(request);
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        ex.getParameterValidationResults().forEach(result -> {
            String name = result.getMethodParameter().getParameterName();
            result.getResolvableErrors().forEach(error ->
                    fieldErrors.merge(String.valueOf(name), text(error, locale), (a, b) -> a + "; " + b));
        });
        return validationFailed(fieldErrors, request);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiError> handleTypeMismatch(MethodArgumentTypeMismatchException ex,
                                                       HttpServletRequest request) {
        return build(HttpStatus.BAD_REQUEST, "error.parameter.invalid", request, ex.getName(),
                String.valueOf(ex.getValue()));
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ApiError> handleMissingParameter(MissingServletRequestParameterException ex,
                                                           HttpServletRequest request) {
        return build(HttpStatus.BAD_REQUEST, "error.parameter.missing", request, ex.getParameterName());
    }

    @ExceptionHandler(MissingServletRequestPartException.class)
    public ResponseEntity<ApiError> handleMissingPart(MissingServletRequestPartException ex,
                                                      HttpServletRequest request) {
        return build(HttpStatus.BAD_REQUEST, "error.parameter.missing", request, ex.getRequestPartName());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> handleUnreadableBody(HttpMessageNotReadableException ex,
                                                         HttpServletRequest request) {
        return build(HttpStatus.BAD_REQUEST, "error.body.unreadable", request);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiError> handleMaxUploadSize(MaxUploadSizeExceededException ex,
                                                        HttpServletRequest request) {
        return build(HttpStatus.CONTENT_TOO_LARGE, "error.file.tooLarge", request);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiError> handleDataIntegrity(DataIntegrityViolationException ex,
                                                        HttpServletRequest request) {
        return build(HttpStatus.CONFLICT, "error.database.constraint", request);
    }

    @ExceptionHandler(FileStorageException.class)
    public ResponseEntity<ApiError> handleFileStorage(FileStorageException ex, HttpServletRequest request) {
        log.error("File storage error on {} {}", request.getMethod(), request.getRequestURI(), ex);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, ex, request);
    }

    /** Fallback. Standard Spring MVC exceptions (404 no handler, 405, 415...) keep their own status. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleOther(Exception ex, HttpServletRequest request) {
        if (ex instanceof ErrorResponse errorResponse) {
            HttpStatusCode status = errorResponse.getStatusCode();
            Locale locale = localeResolver.resolveLocale(request);
            String key = "error.http." + status.value();
            String message = messageSource.getMessage(key, null,
                    messageSource.getMessage("error.http.other", null, locale), locale);
            return respond(status, key, message, request, null);
        }
        log.error("Unexpected error on {} {}", request.getMethod(), request.getRequestURI(), ex);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "error.unexpected", request);
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private String text(MessageSourceResolvable error, Locale locale) {
        return messageSource.getMessage(error, locale);
    }

    private ResponseEntity<ApiError> validationFailed(Map<String, String> fieldErrors, HttpServletRequest request) {
        String message = messageSource.getMessage("error.validation", null, localeResolver.resolveLocale(request));
        return respond(HttpStatus.BAD_REQUEST, "error.validation, fields=" + fieldErrors.keySet(), message, request,
                fieldErrors);
    }

    private ResponseEntity<ApiError> build(HttpStatusCode status, LocalizedException ex, HttpServletRequest request) {
        return respond(status, ex.getMessageKey(), text(ex, localeResolver.resolveLocale(request)), request, null);
    }

    private ResponseEntity<ApiError> build(HttpStatusCode status, String key, HttpServletRequest request,
                                           Object... arguments) {
        String message = messageSource.getMessage(key, arguments, localeResolver.resolveLocale(request));
        return respond(status, key, message, request, null);
    }

    /**
     * The locale always comes from the LocaleResolver, not from LocaleContextHolder: a 401 is created in the
     * security filter chain, before Spring MVC has put the client's locale in the holder.
     */
    private ResponseEntity<ApiError> respond(HttpStatusCode status, String logReason, String message,
                                             HttpServletRequest request, Map<String, String> fieldErrors) {
        if (status.is4xxClientError()) {
            log.warn("{} {} -> {}: {}", request.getMethod(), request.getRequestURI(), status.value(), logReason);
        }
        Locale locale = localeResolver.resolveLocale(request);
        HttpStatus resolved = HttpStatus.resolve(status.value());
        String reason = messageSource.getMessage("status." + status.value(), null,
                resolved != null ? resolved.getReasonPhrase() : String.valueOf(status.value()), locale);
        ApiError body = new ApiError(Instant.now(), status.value(), reason, message, request.getRequestURI(),
                fieldErrors);
        return ResponseEntity.status(status)
                .header(HttpHeaders.CONTENT_LANGUAGE, locale.toLanguageTag())
                .body(body);
    }
}
