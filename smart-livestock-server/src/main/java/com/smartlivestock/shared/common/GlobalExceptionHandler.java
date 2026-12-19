package com.smartlivestock.shared.common;

import com.smartlivestock.ranch.application.signal.SignalCursorInvalidException;
import com.smartlivestock.ranch.application.signal.SignalCursorTooOldException;
import com.smartlivestock.ranch.application.signal.SignalStreamLimitReachedException;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.InvalidMediaTypeException;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingMatrixVariableException;
import org.springframework.web.bind.MissingPathVariableException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.ServletRequestBindingException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private final MessageResolver messageResolver;

    public GlobalExceptionHandler(MessageResolver messageResolver) {
        this.messageResolver = messageResolver;
    }

    private static String currentRequestId() {
        String id = MDC.get("requestId");
        return id != null ? id : UUID.randomUUID().toString();
    }

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ApiResponse<Void>> handleApiException(
            ApiException ex, HttpServletRequest request) {
        String requestId = currentRequestId();
        HttpStatus status = mapToHttpStatus(ex.getCode());
        String resolvedMessage = resolveMessage(ex);
        log.warn("[{}] ApiException {}: {}", requestId, ex.getCode(), resolvedMessage);
        return respond(status, ex.getCode(), resolvedMessage, requestId, request);
    }

    @ExceptionHandler(SignalCursorTooOldException.class)
    public ResponseEntity<ApiResponse<Map<String, Boolean>>> handleSignalCursorTooOld(
            SignalCursorTooOldException ex, HttpServletRequest request) {
        String requestId = currentRequestId();
        log.warn("[{}] Signal cursor too old: {}", requestId, ex.getMessage());
        return respondWithData(
                HttpStatus.GONE,
                ErrorCode.SIGNAL_CURSOR_TOO_OLD,
                ex.getMessage(),
                Map.of("resyncRequired", true),
                requestId,
                request
        );
    }

    /**
     * A stream request from a client that already holds the configured number
     * of connections for its user+farm pair is deliberately rejected instead
     * of answered 500: 429 tells the client it hit a limit, not a server
     * failure (issue #61). SSE callers (Accept: text/event-stream) get the
     * bodyless variant, for the same content-negotiation reason as the
     * bad-request handler above.
     */
    @ExceptionHandler(SignalStreamLimitReachedException.class)
    public ResponseEntity<ApiResponse<Void>> handleSignalStreamLimitReached(
            SignalStreamLimitReachedException ex, HttpServletRequest request) {
        String requestId = currentRequestId();
        log.warn("[{}] Signal stream limit reached: {}", requestId, ex.getMessage());
        // Localized limit copy instead of the English developer message (issue #61).
        String message = messageResolver.resolve("signal.stream.connectionLimit",
                null, LocaleContextHolder.getLocale());
        return respond(HttpStatus.TOO_MANY_REQUESTS, ErrorCode.RATE_LIMIT_EXCEEDED,
                message, requestId, request);
    }

    /**
     * A stream or map request whose cursor cannot be parsed against the
     * current revision is the caller's fault: it gets a 409 with the
     * dedicated {@code SIGNAL_CURSOR_INVALID} code instead of the generic
     * 500 (issue #61), while a merely too-old cursor keeps its own 410
     * handler above. SSE callers (Accept: text/event-stream) get the
     * bodyless variant, for the same content-negotiation reason as the
     * bad-request handler above.
     */
    @ExceptionHandler(SignalCursorInvalidException.class)
    public ResponseEntity<ApiResponse<Void>> handleSignalCursorInvalid(
            SignalCursorInvalidException ex, HttpServletRequest request) {
        String requestId = currentRequestId();
        log.warn("[{}] Signal cursor invalid: {}", requestId, ex.getMessage());
        return respond(HttpStatus.CONFLICT, ErrorCode.SIGNAL_CURSOR_INVALID,
                ex.getMessage(), requestId, request);
    }

    @ExceptionHandler(DomainException.class)
    public ResponseEntity<ApiResponse<Void>> handleDomainException(
            DomainException ex, HttpServletRequest request) {
        String requestId = currentRequestId();
        HttpStatus status = mapToHttpStatus(ex.getCode());
        // Domain messages are English developer text (e.g. "Cannot changeTier:
        // current status is RENEWAL_FAILED") — surface a localized generic
        // message per error code and keep the raw detail in the log. The
        // resolve() fallback returns the key itself when no property exists,
        // so only codes with an error.domain.* entry are rewritten.
        String key = "error.domain." + ex.getCode();
        String resolved = messageResolver.resolve(key, null, LocaleContextHolder.getLocale());
        String userMessage = key.equals(resolved) ? ex.getMessage() : resolved;
        log.warn("[{}] DomainException {}: {}", requestId, ex.getCode(), ex.getMessage());
        return respond(status, ex.getCode(), userMessage, requestId, request);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> handleValidationException(
            MethodArgumentNotValidException ex, HttpServletRequest request) {
        String requestId = currentRequestId();
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .reduce((a, b) -> a + "; " + b)
                .orElse("Validation failed");
        log.warn("[{}] Validation error: {}", requestId, message);
        return respond(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR,
                message, requestId, request);
    }

    /**
     * A request that fails binding before any controller code runs — a
     * missing required parameter or header (subclasses of
     * {@link ServletRequestBindingException}) or a value that cannot be
     * converted ({@link MethodArgumentTypeMismatchException}) — is the
     * caller's fault and gets a 400 instead of the generic 500 (issue #61).
     * The missing path/matrix variable subclasses are carved out below:
     * they are server-side routing bugs and keep the server-error
     * treatment. SSE callers advertise {@code Accept: text/event-stream},
     * which no JSON converter satisfies, so writing the JSON body would
     * raise HttpMediaTypeNotAcceptableException and let the original
     * exception escape as a 500 again (the "Failure in
     * {@code @ExceptionHandler}" noise from issue #43): those requests get
     * a bodyless 400.
     */
    @ExceptionHandler({ServletRequestBindingException.class,
            MethodArgumentTypeMismatchException.class})
    public ResponseEntity<ApiResponse<Void>> handleServletRequestBinding(
            Exception ex, HttpServletRequest request) {
        String requestId = currentRequestId();
        // A missing required query parameter is the most common user-facing
        // binding failure (issue #61, e.g. the SSE stream ticket), so it gets
        // a localized message naming the parameter; the other binding cases
        // keep the English developer text (they indicate broken callers).
        String message = ex instanceof MissingServletRequestParameterException missing
                ? messageResolver.resolve("common.missingParameter",
                        new Object[]{missing.getParameterName()}, LocaleContextHolder.getLocale())
                : describeBindingProblem(ex);
        log.warn("[{}] Bad request binding: {}", requestId, message);
        return respond(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR,
                message, requestId, request);
    }

    /**
     * English developer text in the style of the {@code field: message}
     * lines of {@code handleValidationException}, naming the parameter or
     * header that could not be bound.
     */
    private static String describeBindingProblem(Exception ex) {
        if (ex instanceof MissingServletRequestParameterException missing) {
            return "Missing required parameter: " + missing.getParameterName();
        }
        if (ex instanceof MissingRequestHeaderException missingHeader) {
            return "Missing required header: " + missingHeader.getHeaderName();
        }
        if (ex instanceof MethodArgumentTypeMismatchException mismatch) {
            Class<?> requiredType = mismatch.getRequiredType();
            String expected = requiredType != null ? requiredType.getSimpleName() : "convertible";
            return "Malformed parameter '" + mismatch.getName() + "': expected " + expected;
        }
        return ex.getMessage();
    }

    /**
     * The single decision point for every 4xx error body: when the client's
     * Accept cannot receive the JSON error body (an SSE caller's
     * {@code text/event-stream}), return the same status without a body —
     * writing the JSON anyway fails with HttpMessageNotWritableException or
     * HttpMediaTypeNotAcceptableException and lets the original exception
     * escape to the container as an ERROR with a "Failure in
     * {@code @ExceptionHandler}" WARN (issues #43 and #61).
     */
    private static ResponseEntity<ApiResponse<Void>> respond(
            HttpStatus status, ErrorCode code, String message, String requestId,
            HttpServletRequest request) {
        if (!clientAcceptsJson(request)) {
            return ResponseEntity.status(status).build();
        }
        return ResponseEntity.status(status)
                .body(ApiResponse.error(code, message, requestId));
    }

    /** Same negotiation as {@link #respond}, for bodies that carry data. */
    private static <T> ResponseEntity<ApiResponse<T>> respondWithData(
            HttpStatus status, ErrorCode code, String message, T data, String requestId,
            HttpServletRequest request) {
        if (!clientAcceptsJson(request)) {
            return ResponseEntity.status(status).build();
        }
        return ResponseEntity.status(status)
                .body(ApiResponse.errorWithData(code, message, data, requestId));
    }

    /**
     * The stream endpoint declares {@code produces = text/event-stream}, so a
     * request whose Accept is JSON-only is rejected during handler-mapping
     * (before any controller code runs) with
     * {@link HttpMediaTypeNotAcceptableException}, which used to fall into
     * the generic 500 + ERROR (dev report on #61). 406 Not Acceptable is the
     * honest answer — the request never reached the controller, so the
     * business status of the would-be error is unknown — and the error body
     * itself can still be written in JSON because the advice method carries
     * no produces restriction.
     */
    @ExceptionHandler(HttpMediaTypeNotAcceptableException.class)
    public ResponseEntity<ApiResponse<Void>> handleMediaNotAcceptable(
            HttpMediaTypeNotAcceptableException ex, HttpServletRequest request) {
        String requestId = currentRequestId();
        log.warn("[{}] Accept not satisfiable: {}", requestId, ex.getMessage());
        return respond(HttpStatus.NOT_ACCEPTABLE, ErrorCode.VALIDATION_ERROR,
                "Cannot produce a response matching the accepted media types",
                requestId, request);
    }

    /**
     * Whether content negotiation allows writing a JSON error body into this
     * request. An absent Accept header behaves like a wildcard, so the body
     * is safe; a concrete incompatible type such as
     * {@code text/event-stream} is not. For a fully unparsable Accept the
     * lenient parse below also says "safe": Spring's
     * HeaderContentNegotiationStrategy raises
     * HttpMediaTypeNotAcceptableException for such a header and the render
     * layer silently drops the body of the already-committed error status, so
     * the net effect on the wire is the same bodyless answer.
     */
    private static boolean clientAcceptsJson(HttpServletRequest request) {
        List<MediaType> acceptable = new ArrayList<>();
        Enumeration<String> acceptHeaders = request.getHeaders(HttpHeaders.ACCEPT);
        while (acceptHeaders.hasMoreElements()) {
            try {
                acceptable.addAll(MediaType.parseMediaTypes(acceptHeaders.nextElement()));
            }
            catch (InvalidMediaTypeException ignored) {
                // Net effect on the wire is a dropped body either way (see
                // the javadoc above).
            }
        }
        if (acceptable.isEmpty()) {
            return true;
        }
        return acceptable.stream()
                .anyMatch(candidate -> candidate.isCompatibleWith(MediaType.APPLICATION_JSON));
    }

    /**
     * A missing path or matrix variable is not the client's fault: the
     * handler method declares a template variable its mapping does not
     * provide, which is a server-side routing bug (Spring's own
     * DefaultHandlerExceptionResolver answers it as a server error too).
     * This mapping is more specific than the request-binding family handler
     * above — Spring resolves {@code @ExceptionHandler} by the closest
     * exception type — so the two exceptions are carved out of the 400 and
     * keep the generic 500 with its ERROR log (review of issue #61).
     */
    @ExceptionHandler({MissingPathVariableException.class,
            MissingMatrixVariableException.class})
    public ResponseEntity<ApiResponse<Void>> handleMissingTemplateVariable(
            ServletRequestBindingException ex) {
        return handleGenericException(ex);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleNotFound(
            NoResourceFoundException ex, HttpServletRequest request) {
        String requestId = currentRequestId();
        return respond(HttpStatus.NOT_FOUND, ErrorCode.RESOURCE_NOT_FOUND,
                ex.getResourcePath() != null ? "Not found: " + ex.getResourcePath() : "Not found",
                requestId, request);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiResponse<Void>> handleMethodNotAllowed(
            HttpRequestMethodNotSupportedException ex, HttpServletRequest request) {
        String requestId = currentRequestId();
        log.warn("[{}] Method not allowed: {} {}", ex.getMethod(), ex.getMessage());
        return respond(HttpStatus.METHOD_NOT_ALLOWED, ErrorCode.BAD_REQUEST,
                "Method not allowed: " + ex.getMethod(), requestId, request);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiResponse<Void>> handleAccessDenied(
            AccessDeniedException ex, HttpServletRequest request) {
        String requestId = currentRequestId();
        log.warn("[{}] Access denied: {}", requestId, ex.getMessage());
        return respond(HttpStatus.FORBIDDEN, ErrorCode.AUTH_FORBIDDEN,
                "权限不足", requestId, request);
    }

    /**
     * Last-resort safety net for a reference that a migration did not make
     * deletable: answer 409 with a localized message instead of leaking the
     * database text through the generic 500 path.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiResponse<Void>> handleDataIntegrityViolation(
            DataIntegrityViolationException ex, HttpServletRequest request) {
        String requestId = currentRequestId();
        Throwable cause = ex.getMostSpecificCause();
        log.warn("[{}] Data integrity violation: {}",
                requestId, cause != null ? cause.getMessage() : ex.getMessage());
        // A unique-constraint hit behind a lost race (e.g. two concurrent
        // registrations passing the duplicate pre-check, issue #66) is a
        // duplicate-resource conflict, not a generic state conflict: answer
        // 409 DUPLICATE_RESOURCE so clients map it to the dedicated
        // "already exists" copy. Any other constraint (FK / NOT NULL / CHECK)
        // keeps the generic data-conflict treatment.
        String rootMessage = cause != null ? String.valueOf(cause.getMessage()) : "";
        if (rootMessage.contains("uq_") || rootMessage.toLowerCase(Locale.ROOT).contains("unique")) {
            String duplicateMessage = messageResolver.resolve(
                    "common.duplicateResource", null, LocaleContextHolder.getLocale());
            return respond(HttpStatus.CONFLICT, ErrorCode.DUPLICATE_RESOURCE,
                    duplicateMessage, requestId, request);
        }
        String message = messageResolver.resolve(
                "error.dataIntegrityConflict", null, LocaleContextHolder.getLocale());
        return respond(HttpStatus.CONFLICT, ErrorCode.STATE_CONFLICT,
                message, requestId, request);
    }

    /**
     * An IOException surfacing on an ASYNC dispatch (or on the container's
     * error-page re-dispatch) means a streaming response could not be written
     * because the client is gone: Tomcat's ClientAbortException, Spring's
     * AsyncRequestNotUsableException or a plain broken pipe. Nothing can be
     * sent anymore and the server itself is healthy, so this only logs at
     * DEBUG and does not attempt to write a body into the dead response
     * (issue #43). On a REQUEST dispatch an IOException is a real failure and
     * falls through to the generic handler (ERROR log + 500 body), exactly as
     * before.
     */
    @ExceptionHandler(IOException.class)
    public ResponseEntity<ApiResponse<Void>> handleIOException(IOException ex, HttpServletRequest request) {
        if (request.getDispatcherType() != DispatcherType.REQUEST) {
            log.debug("[{}] Streaming response could not be written, client is gone: {}",
                    currentRequestId(), ex.toString());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
        return handleGenericException(ex);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleGenericException(Exception ex) {
        String requestId = currentRequestId();
        log.error("[{}] Unexpected error", requestId, ex);
        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error(ErrorCode.INTERNAL_ERROR,
                        "An unexpected error occurred", requestId));
    }

    private HttpStatus mapToHttpStatus(ErrorCode code) {
        return switch (code) {
            case OK -> HttpStatus.OK;
            case VALIDATION_ERROR, BAD_REQUEST -> HttpStatus.BAD_REQUEST;
            case AUTH_TOKEN_EXPIRED -> HttpStatus.UNAUTHORIZED;
            case AUTH_INVALID_TOKEN -> HttpStatus.UNAUTHORIZED;
            case AUTH_API_KEY_INVALID -> HttpStatus.UNAUTHORIZED;
            case AUTH_API_KEY_EXPIRED -> HttpStatus.UNAUTHORIZED;
            case AUTH_FORBIDDEN -> HttpStatus.FORBIDDEN;
            case TENANT_DISABLED -> HttpStatus.FORBIDDEN;
            case QUOTA_EXCEEDED -> HttpStatus.FORBIDDEN;
            case LICENSE_EXPIRED -> HttpStatus.FORBIDDEN;
            case RESOURCE_NOT_FOUND -> HttpStatus.NOT_FOUND;
            case STATE_CONFLICT -> HttpStatus.CONFLICT;
            case DUPLICATE_RESOURCE -> HttpStatus.CONFLICT;
            case DEVICE_NOT_ACTIVE -> HttpStatus.CONFLICT;
            // Calibration lifecycle (spec §1.3 rule 3): same 409 semantics as
            // DEVICE_NOT_ACTIVE — a state conflict, not a malformed request.
            case DEVICE_CALIBRATION_REQUIRED -> HttpStatus.CONFLICT;
            case RESOURCE_DELETED -> HttpStatus.GONE;
            case FARM_SCOPE_CONFLICT -> HttpStatus.CONFLICT;
            case RATE_LIMIT_EXCEEDED -> HttpStatus.TOO_MANY_REQUESTS;
            case SIGNAL_CURSOR_INVALID -> HttpStatus.CONFLICT;
            case SIGNAL_CURSOR_TOO_OLD -> HttpStatus.GONE;
            case SIGNAL_MAP_TOO_LARGE -> HttpStatus.BAD_REQUEST;
            case SIGNAL_STREAM_TICKET_INVALID -> HttpStatus.UNAUTHORIZED;
            case AGENTIC_PLATFORM_DEVICE_NOT_MAPPED -> HttpStatus.CONFLICT;
            case AGENTIC_PLATFORM_SERVICE_UNAVAILABLE -> HttpStatus.SERVICE_UNAVAILABLE;
            case AGENTIC_PLATFORM_REGISTRATION_FAILED -> HttpStatus.BAD_GATEWAY;
            case AGENTIC_PLATFORM_LICENSE_INVALID -> HttpStatus.CONFLICT;
            case DEVICE_ANTI_DISASSEMBLY -> HttpStatus.CONFLICT;
            case ENTERPRISE_CUSTOM_PRICING -> HttpStatus.BAD_REQUEST;
            case INVALID_BILLING_MODEL -> HttpStatus.BAD_REQUEST;
            case INVALID_REVENUE_SHARE_RATIO -> HttpStatus.BAD_REQUEST;
            case SUBSCRIPTION_NOT_FOUND -> HttpStatus.NOT_FOUND;
            case SUBSCRIPTION_NOT_ACTIVE -> HttpStatus.CONFLICT;
            case CONTRACT_NOT_ACTIVE -> HttpStatus.CONFLICT;
            case SERVICE_KEY_MISMATCH -> HttpStatus.BAD_REQUEST;
            case SERVICE_LICENSE_EXPIRED -> HttpStatus.FORBIDDEN;
            case SETTLEMENT_DUPLICATE_CONFIRM -> HttpStatus.CONFLICT;
            // Deployment licensing (NIX-184): forbidden semantics align with the
            // existing LICENSE_EXPIRED / QUOTA_EXCEEDED mappings; time rollback is
            // a state conflict between the host clock and validation preconditions.
            case LICENSE_REQUIRED -> HttpStatus.FORBIDDEN;
            case LICENSE_INVALID -> HttpStatus.FORBIDDEN;
            case LICENSE_BINDING_MISMATCH -> HttpStatus.FORBIDDEN;
            case LICENSE_TIME_ROLLBACK -> HttpStatus.CONFLICT;
            case LICENSE_QUOTA_EXCEEDED -> HttpStatus.FORBIDDEN;
            // NIX-191: the account is locked to the password-change flow.
            case PASSWORD_CHANGE_REQUIRED -> HttpStatus.FORBIDDEN;
            // Fence validation pilot (spec §5.4): every precondition failure is
            // a state conflict rather than a malformed request.
            case FENCE_VALIDATION_ALREADY_ACTIVE,
                 FENCE_VALIDATION_ILLEGAL_STATE,
                 FENCE_VALIDATION_NOT_READY,
                 FENCE_VALIDATION_INSUFFICIENT_EVENTS -> HttpStatus.CONFLICT;
            case INTERNAL_ERROR -> HttpStatus.INTERNAL_SERVER_ERROR;
        };
    }

    private String resolveMessage(ApiException ex) {
        Locale locale = LocaleContextHolder.getLocale();
        return messageResolver.resolve(ex.getMessage(), ex.getMessageArgs(), locale);
    }
}
