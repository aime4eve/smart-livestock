package com.smartlivestock.shared.common;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.bind.MissingMatrixVariableException;
import org.springframework.web.bind.MissingPathVariableException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.lang.reflect.Method;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for the bad-request binding branch of
 * {@link GlobalExceptionHandler#handleServletRequestBinding} (issue #61): a
 * missing required parameter/header or an unconvertible parameter value is
 * the caller's fault and gets a 400 with {@link ErrorCode#VALIDATION_ERROR}
 * instead of the generic 500, while SSE callers (Accept: text/event-stream)
 * get a bodyless 400 because no JSON converter can satisfy that Accept and a
 * JSON body attempt would raise HttpMediaTypeNotAcceptableException. The
 * missing path/matrix variable subclasses are the carved-out exception: they
 * signal a server-side routing bug and keep the generic 500 with its ERROR
 * log (review of issue #61).
 */
class GlobalExceptionHandlerBadRequestTest {

    private final GlobalExceptionHandler handler =
            new GlobalExceptionHandler(new MessageResolver(new ResourceBundleMessageSource()));

    private Logger handlerLogger;
    private ListAppender<ILoggingEvent> appender;

    @BeforeEach
    void attachAppender() {
        handlerLogger = (Logger) LoggerFactory.getLogger(GlobalExceptionHandler.class);
        appender = new ListAppender<>();
        appender.start();
        handlerLogger.addAppender(appender);
    }

    @AfterEach
    void detachAppender() {
        handlerLogger.detachAppender(appender);
        appender.stop();
    }

    @Test
    void missingParameterIsA400WithValidationError() {
        ResponseEntity<ApiResponse<Void>> response = handler.handleServletRequestBinding(
                new MissingServletRequestParameterException("ticket", "String"),
                new MockHttpServletRequest());

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody(), "a request without an Accept header gets the JSON body");
        assertEquals(ErrorCode.VALIDATION_ERROR.name(), response.getBody().getCode());
        // Missing query parameters now go through the localized
        // common.missingParameter copy (issues #61/#66 follow-up); with this
        // empty ResourceBundleMessageSource the key itself is the fallback.
        assertTrue(response.getBody().getMessage().contains("ticket")
                        || response.getBody().getMessage().equals("common.missingParameter"),
                () -> "message must name the missing parameter, got: " + response.getBody().getMessage());
        assertExactlyOneWarnLine();
    }

    @Test
    void missingHeaderIsA400WithValidationError() throws NoSuchMethodException {
        ResponseEntity<ApiResponse<Void>> response = handler.handleServletRequestBinding(
                new MissingRequestHeaderException("Last-Event-ID", stringParameter()),
                new MockHttpServletRequest());

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(ErrorCode.VALIDATION_ERROR.name(), response.getBody().getCode());
        assertTrue(response.getBody().getMessage().contains("Last-Event-ID"),
                () -> "message must name the missing header, got: " + response.getBody().getMessage());
        assertExactlyOneWarnLine();
    }

    @Test
    void typeMismatchIsA400WithValidationError() {
        ResponseEntity<ApiResponse<Void>> response = handler.handleServletRequestBinding(
                new MethodArgumentTypeMismatchException("abc", Long.class, "farmId", null,
                        new NumberFormatException("For input string: \"abc\"")),
                new MockHttpServletRequest());

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(ErrorCode.VALIDATION_ERROR.name(), response.getBody().getCode());
        String message = response.getBody().getMessage();
        assertTrue(message.contains("farmId"),
                () -> "message must name the malformed parameter, got: " + message);
        assertTrue(message.contains("Long"),
                () -> "message must name the expected type, got: " + message);
        assertExactlyOneWarnLine();
    }

    @Test
    void sseAcceptGetsABodyless400() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Accept", "text/event-stream");

        ResponseEntity<ApiResponse<Void>> response = handler.handleServletRequestBinding(
                new MissingServletRequestParameterException("ticket", "String"), request);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNull(response.getBody(),
                "an Accept that excludes JSON must not attempt the JSON body");
        assertExactlyOneWarnLine();
    }

    @Test
    void jsonAcceptGetsTheBody() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Accept", "application/json");

        ResponseEntity<ApiResponse<Void>> response = handler.handleServletRequestBinding(
                new MissingServletRequestParameterException("ticket", "String"), request);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(ErrorCode.VALIDATION_ERROR.name(), response.getBody().getCode());
    }

    @Test
    void wildcardAcceptGetsTheBody() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Accept", "*/*");

        ResponseEntity<ApiResponse<Void>> response = handler.handleServletRequestBinding(
                new MissingServletRequestParameterException("ticket", "String"), request);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
    }

    @Test
    void unparsableAcceptBehavesLikeWildcard() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Accept", ";;garbage;;");

        ResponseEntity<ApiResponse<Void>> response = handler.handleServletRequestBinding(
                new MissingServletRequestParameterException("ticket", "String"), request);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody(),
                "Spring's negotiation ignores unparsable Accept entries, so the body is safe");
    }

    @Test
    void missingPathVariableStaysAServerError() throws NoSuchMethodException {
        ResponseEntity<ApiResponse<Void>> response = handler.handleMissingTemplateVariable(
                new MissingPathVariableException("farmId", stringParameter()));

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
        assertNotNull(response.getBody(), "a server-side template bug keeps the 500 body");
        assertEquals(ErrorCode.INTERNAL_ERROR.name(), response.getBody().getCode());
        assertServerSideErrorLog();
    }

    @Test
    void missingMatrixVariableStaysAServerError() throws NoSuchMethodException {
        ResponseEntity<ApiResponse<Void>> response = handler.handleMissingTemplateVariable(
                new MissingMatrixVariableException("matrixVar", stringParameter()));

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(ErrorCode.INTERNAL_ERROR.name(), response.getBody().getCode());
        assertServerSideErrorLog();
    }

    private void assertExactlyOneWarnLine() {
        List<ILoggingEvent> warnPlus = eventsAtLeast(Level.WARN);
        assertEquals(1, warnPlus.size(),
                () -> "expected exactly one WARN log line without a stack trace, got: "
                        + describe(eventsAtLeast(Level.DEBUG)));
        assertNull(warnPlus.get(0).getThrowableProxy(),
                "the WARN line must not carry the exception stack trace");
        assertEquals(0, eventsAtLeast(Level.ERROR).size(),
                () -> "a bad request must not log ERROR, got: " + describe(eventsAtLeast(Level.DEBUG)));
    }

    /** A real parameter position for exceptions that expect a {@link MethodParameter}. */
    private static MethodParameter stringParameter() throws NoSuchMethodException {
        Method method = GlobalExceptionHandlerBadRequestTest.class
                .getDeclaredMethod("sampleEndpoint", String.class);
        return new MethodParameter(method, 0);
    }

    @SuppressWarnings("unused")
    private static void sampleEndpoint(String anyHeader) {
    }

    /**
     * The server-error contract of {@code handleMissingTemplateVariable}:
     * the generic handler's logging is kept — exactly one ERROR carrying the
     * stack trace, and no plain WARN line (that would be the client-error
     * treatment the review of issue #61 rejected for these server-side bugs).
     */
    private void assertServerSideErrorLog() {
        List<ILoggingEvent> errors = eventsAtLeast(Level.ERROR);
        assertEquals(1, errors.size(),
                () -> "expected exactly one ERROR log event, got: "
                        + describe(eventsAtLeast(Level.DEBUG)));
        assertNotNull(errors.get(0).getThrowableProxy(),
                "the server-error path must keep the stack trace");
        assertEquals(0, eventsAt(Level.WARN).size(),
                () -> "a server-side bug must not be logged as a client WARN, got: "
                        + describe(eventsAtLeast(Level.DEBUG)));
    }

    private List<ILoggingEvent> eventsAt(Level level) {
        return appender.list.stream()
                .filter(event -> event.getLevel() == level)
                .toList();
    }

    private List<ILoggingEvent> eventsAtLeast(Level level) {
        return appender.list.stream()
                .filter(event -> event.getLevel().isGreaterOrEqual(level))
                .toList();
    }

    private static String describe(List<ILoggingEvent> events) {
        if (events.isEmpty()) {
            return "(no events)";
        }
        StringBuilder out = new StringBuilder();
        for (ILoggingEvent event : events) {
            String throwable = event.getThrowableProxy() == null ? ""
                    : " | " + event.getThrowableProxy().getClassName();
            out.append("\n  [").append(event.getLevel()).append("] ").append(event.getLoggerName())
                    .append(" : ").append(event.getFormattedMessage()).append(throwable);
        }
        return out.toString();
    }
}
