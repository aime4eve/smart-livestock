package com.smartlivestock.shared.common;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.smartlivestock.ranch.application.signal.SignalCursorInvalidException;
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
 * Unit tests for {@link GlobalExceptionHandler#handleSignalCursorInvalid}
 * (issue #61): a stream or map request whose cursor cannot be parsed gets a
 * 409 with {@link ErrorCode#SIGNAL_CURSOR_INVALID} and one WARN line without
 * a stack trace (a merely too-old cursor keeps its own 410 handler), while
 * SSE callers (Accept: text/event-stream) get a bodyless 409 because no JSON
 * converter can satisfy that Accept and a JSON body attempt would raise
 * HttpMediaTypeNotAcceptableException.
 */
class GlobalExceptionHandlerCursorInvalidTest {

    private static final String CURSOR_MESSAGE =
            "cursor must be statusRevision:positionRevision:fenceGeometryRevision";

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
    void invalidCursorIsA409WithDedicatedCode() {
        ResponseEntity<ApiResponse<Void>> response = handler.handleSignalCursorInvalid(
                new SignalCursorInvalidException(CURSOR_MESSAGE),
                new MockHttpServletRequest());

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertNotNull(response.getBody(), "a request without an Accept header gets the JSON body");
        assertEquals(ErrorCode.SIGNAL_CURSOR_INVALID.name(), response.getBody().getCode());
        assertEquals(CURSOR_MESSAGE, response.getBody().getMessage());
        assertExactlyOneWarnLine();
    }

    @Test
    void sseAcceptGetsABodyless409() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Accept", "text/event-stream");

        ResponseEntity<ApiResponse<Void>> response = handler.handleSignalCursorInvalid(
                new SignalCursorInvalidException(CURSOR_MESSAGE),
                request);

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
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
                () -> "an invalid cursor must not log ERROR, got: "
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
