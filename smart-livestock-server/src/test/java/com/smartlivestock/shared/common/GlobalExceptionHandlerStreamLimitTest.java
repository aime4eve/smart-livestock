package com.smartlivestock.shared.common;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.smartlivestock.ranch.application.signal.SignalStreamLimitReachedException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Unit tests for {@link GlobalExceptionHandler#handleSignalStreamLimitReached}
 * (issue #61): a stream connect rejected by the per-user-per-farm connection
 * limit is a deliberate answer, not a failure - HTTP 429 with
 * {@link ErrorCode#RATE_LIMIT_EXCEEDED} and one WARN line without a stack
 * trace, while SSE callers (Accept: text/event-stream) get a bodyless 429
 * because no JSON converter can satisfy that Accept and a JSON body attempt
 * would raise HttpMediaTypeNotAcceptableException.
 */
class GlobalExceptionHandlerStreamLimitTest {

    private static final String LIMIT_MESSAGE = "Signal stream connection limit reached";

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
    void limitReachedIsA429WithRateLimitExceeded() {
        ResponseEntity<ApiResponse<Void>> response = handler.handleSignalStreamLimitReached(
                new SignalStreamLimitReachedException(LIMIT_MESSAGE),
                new MockHttpServletRequest());

        assertEquals(HttpStatus.TOO_MANY_REQUESTS, response.getStatusCode());
        assertNotNull(response.getBody(), "a request without an Accept header gets the JSON body");
        assertEquals(ErrorCode.RATE_LIMIT_EXCEEDED.name(), response.getBody().getCode());
        // Issue #61 follow-up: the body now carries the localized
        // signal.stream.connectionLimit copy (ResourceBundleMessageSource without
        // a basename falls back to the key itself).
        assertEquals("signal.stream.connectionLimit", response.getBody().getMessage());
        assertExactlyOneWarnLine();
    }

    @Test
    void sseAcceptGetsABodyless429() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Accept", "text/event-stream");

        ResponseEntity<ApiResponse<Void>> response = handler.handleSignalStreamLimitReached(
                new SignalStreamLimitReachedException(LIMIT_MESSAGE),
                request);

        assertEquals(HttpStatus.TOO_MANY_REQUESTS, response.getStatusCode());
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
        assertEquals(0, eventsAtLeast(Level.ERROR).size(),
                () -> "a rejected stream connect must not log ERROR, got: "
                        + describe(eventsAtLeast(Level.DEBUG)));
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
