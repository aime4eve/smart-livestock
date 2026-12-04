package com.smartlivestock.shared.common;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.smartlivestock.ranch.application.signal.SignalCursorTooOldException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Unit tests for the error-body negotiation shared by the 4xx handlers of
 * {@link GlobalExceptionHandler} (issues #43 and #61): when the client's
 * Accept cannot receive the JSON error body (an SSE caller's
 * text/event-stream), every handler returns the same status without a body —
 * writing the JSON anyway would raise HttpMediaTypeNotAcceptableException
 * and let the original exception escape to the container as an ERROR with a
 * "Failure in {@code @ExceptionHandler}" WARN. The json-only-Accept on the
 * SSE stream endpoint never reaches these handlers at all (handler-mapping
 * rejects it with HttpMediaTypeNotAcceptableException) — that family is
 * answered by {@code handleMediaNotAcceptable} with a 406. {@code
 * handleNotFound} has never logged and stays quiet.
 */
class GlobalExceptionHandlerBodyNegotiationTest {

    private static final String TICKET_MESSAGE_KEY = "error.signalStreamTicketInvalid";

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
    void apiExceptionWithSseAcceptGetsABodyless401() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Accept", "text/event-stream");

        ResponseEntity<ApiResponse<Void>> response = handler.handleApiException(
                new ApiException(ErrorCode.SIGNAL_STREAM_TICKET_INVALID, TICKET_MESSAGE_KEY),
                request);

        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
        assertNull(response.getBody(),
                "an Accept that excludes JSON must not attempt the JSON body");
        assertExactlyOneWarnLine();
    }

    @Test
    void apiExceptionWithDefaultAcceptGetsTheJsonBody() {
        ResponseEntity<ApiResponse<Void>> response = handler.handleApiException(
                new ApiException(ErrorCode.SIGNAL_STREAM_TICKET_INVALID, TICKET_MESSAGE_KEY),
                new MockHttpServletRequest());

        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
        assertNotNull(response.getBody(), "a request without an Accept header gets the JSON body");
        assertEquals(ErrorCode.SIGNAL_STREAM_TICKET_INVALID.name(), response.getBody().getCode());
        assertEquals(TICKET_MESSAGE_KEY, response.getBody().getMessage());
        assertExactlyOneWarnLine();
    }

    @Test
    void cursorTooOldWithSseAcceptGetsABodyless410() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Accept", "text/event-stream");

        ResponseEntity<ApiResponse<Map<String, Boolean>>> response =
                handler.handleSignalCursorTooOld(
                        new SignalCursorTooOldException("cursor too old"), request);

        assertEquals(HttpStatus.GONE, response.getStatusCode());
        assertNull(response.getBody(),
                "an Accept that excludes JSON must not attempt the JSON body");
        assertExactlyOneWarnLine();
    }

    @Test
    void cursorTooOldWithDefaultAcceptKeepsTheDataBody() {
        ResponseEntity<ApiResponse<Map<String, Boolean>>> response =
                handler.handleSignalCursorTooOld(
                        new SignalCursorTooOldException("cursor too old"),
                        new MockHttpServletRequest());

        assertEquals(HttpStatus.GONE, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(Map.of("resyncRequired", true), response.getBody().getData());
    }

    @Test
    void accessDeniedWithSseAcceptGetsABodyless403() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Accept", "text/event-stream");

        ResponseEntity<ApiResponse<Void>> response = handler.handleAccessDenied(
                new AccessDeniedException("no farm access"), request);

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        assertNull(response.getBody(),
                "an Accept that excludes JSON must not attempt the JSON body");
        assertExactlyOneWarnLine();
    }

    @Test
    void notFoundWithSseAcceptGetsABodyless404() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Accept", "text/event-stream");

        ResponseEntity<ApiResponse<Void>> response = handler.handleNotFound(
                new NoResourceFoundException(HttpMethod.GET, "missing.css"), request);

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertNull(response.getBody(),
                "an Accept that excludes JSON must not attempt the JSON body");
        // handleNotFound has never logged (unknown static resources would be
        // noisy): quiet means zero WARN and zero ERROR here.
        assertEquals(0, eventsAt(Level.WARN).size(),
                () -> "handleNotFound must stay quiet, got: " + describe(eventsAt(Level.DEBUG)));
        assertEquals(0, eventsAt(Level.ERROR).size(),
                () -> "a 404 must not log ERROR, got: " + describe(eventsAt(Level.DEBUG)));
    }

    // ----- json-only Accept on the SSE stream endpoint (dev report on #61) -----

    /**
     * Handler-mapping rejects a JSON-only Accept against the stream endpoint
     * (it only produces text/event-stream) with
     * {@link HttpMediaTypeNotAcceptableException}; previously that fell into
     * the generic 500 + ERROR. The dedicated handler answers 406, and a
     * JSON-accepting client can still read the body because the advice
     * method itself carries no produces restriction.
     */
    @Test
    void mediaNotAcceptableWithJsonClientGets406AndBody() {
        ResponseEntity<ApiResponse<Void>> response = handler.handleMediaNotAcceptable(
                new HttpMediaTypeNotAcceptableException(List.of(MediaType.TEXT_EVENT_STREAM)),
                new MockHttpServletRequest());

        assertEquals(HttpStatus.NOT_ACCEPTABLE, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(ErrorCode.VALIDATION_ERROR.name(), response.getBody().getCode());
        assertEquals("Cannot produce a response matching the accepted media types",
                response.getBody().getMessage());
        assertExactlyOneWarnLine();
    }

    /** An SSE caller that somehow triggers the exception gets the bodyless variant. */
    @Test
    void mediaNotAcceptableWithSseAcceptGetsBodyless406() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Accept", "text/event-stream");

        ResponseEntity<ApiResponse<Void>> response = handler.handleMediaNotAcceptable(
                new HttpMediaTypeNotAcceptableException(List.of(MediaType.TEXT_EVENT_STREAM)),
                request);

        assertEquals(HttpStatus.NOT_ACCEPTABLE, response.getStatusCode());
        assertNull(response.getBody(),
                "an Accept that excludes JSON must not attempt the JSON body");
        assertExactlyOneWarnLine();
    }

    private void assertExactlyOneWarnLine() {
        List<ILoggingEvent> warnPlus = eventsAtLeast(Level.WARN);
        assertEquals(1, warnPlus.size(),
                () -> "expected exactly one WARN log line without a stack trace, got: "
                        + describe(eventsAtLeast(Level.DEBUG)));
        assertNull(warnPlus.get(0).getThrowableProxy(),
                "the WARN line must not carry the exception stack trace");
        assertEquals(0, eventsAt(Level.ERROR).size(),
                () -> "a handled 4xx must not log ERROR, got: " + describe(eventsAt(Level.DEBUG)));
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
