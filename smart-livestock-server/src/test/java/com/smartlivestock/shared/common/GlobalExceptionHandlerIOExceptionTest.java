package com.smartlivestock.shared.common;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import jakarta.servlet.DispatcherType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.slf4j.LoggerFactory;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Unit tests for the client-gone branch of
 * {@link GlobalExceptionHandler#handleIOException} (issue #43): an IOException
 * on any dispatch other than REQUEST belongs to a streaming response that can
 * no longer be written (client disconnected), so it must stay quiet (DEBUG,
 * no response body), while a REQUEST-dispatch IOException is a real failure
 * and keeps the generic 500 behaviour.
 */
class GlobalExceptionHandlerIOExceptionTest {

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
    void requestDispatchIOExceptionIsARealFailure() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setDispatcherType(DispatcherType.REQUEST);

        ResponseEntity<ApiResponse<Void>> response =
                handler.handleIOException(new IOException("boom"), request);

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
        assertNotNull(response.getBody(), "REQUEST dispatch must keep the 500 body");
        assertEquals(ErrorCode.INTERNAL_ERROR.name(), response.getBody().getCode());

        List<ILoggingEvent> errors = eventsAtLeast(Level.ERROR);
        assertEquals(1, errors.size(),
                () -> "expected exactly one ERROR log event, got: " + describe(eventsAtLeast(Level.DEBUG)));
    }

    @ParameterizedTest
    @EnumSource(value = DispatcherType.class, names = {"ASYNC", "ERROR", "INCLUDE"})
    void nonRequestDispatchIOExceptionMeansClientGone(DispatcherType dispatchType) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setDispatcherType(dispatchType);

        ResponseEntity<ApiResponse<Void>> response =
                handler.handleIOException(new IOException("broken pipe"), request);

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode(),
                () -> "status for " + dispatchType + " dispatch");
        assertNull(response.getBody(),
                () -> "no body may be written into the dead response on a " + dispatchType + " dispatch");
        assertEquals(0, eventsAtLeast(Level.WARN).size(),
                () -> "client-gone IOException on a " + dispatchType
                        + " dispatch must not log at WARN or above, got: " + describe(eventsAtLeast(Level.WARN)));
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
