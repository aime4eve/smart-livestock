package com.smartlivestock.shared.security;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.smartlivestock.identity.application.TenantSubscriptionResolver;
import com.smartlivestock.ranch.application.signal.SignalCursorInvalidException;
import com.smartlivestock.ranch.application.signal.SignalRevisionService;
import com.smartlivestock.ranch.application.signal.SignalRevisionService.FarmSignalRevision;
import com.smartlivestock.ranch.application.signal.SignalRevisionService.MapCursor;
import com.smartlivestock.ranch.application.signal.SignalStreamTicketService;
import com.smartlivestock.ranch.application.signal.SignalStreamTicketService.TicketGrant;
import com.smartlivestock.ranch.infrastructure.signal.SignalStreamHub;
import com.smartlivestock.shared.common.GlobalExceptionHandler;
import com.smartlivestock.shared.common.MessageResolver;
import jakarta.annotation.PreDestroy;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.context.PropertyPlaceholderAutoConfiguration;
import org.springframework.boot.autoconfigure.http.HttpMessageConvertersAutoConfiguration;
import org.springframework.boot.autoconfigure.jackson.JacksonAutoConfiguration;
import org.springframework.boot.autoconfigure.security.servlet.SecurityFilterAutoConfiguration;
import org.springframework.boot.autoconfigure.web.servlet.DispatcherServletAutoConfiguration;
import org.springframework.boot.autoconfigure.web.servlet.ServletWebServerFactoryAutoConfiguration;
import org.springframework.boot.autoconfigure.web.servlet.WebMvcAutoConfiguration;
import org.springframework.boot.autoconfigure.web.servlet.error.ErrorMvcAutoConfiguration;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.boot.web.servlet.context.AnnotationConfigServletWebServerApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.Ordered;
import org.springframework.core.env.MapPropertySource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.mockito.Mockito.when;

/**
 * Regression test for GitLab issue #43: when a client drops an SSE stream,
 * Tomcat renders the error page for the already committed response via an
 * INCLUDE dispatch. Left alone, the security chain denies that include for
 * the anonymous stream endpoint (two ERROR lines) and the plain IOException
 * from the failed heartbeat write falls into the generic 500 handler (ERROR +
 * WARN). {@link CommittedResponseErrorPageFilter} now ends the include before
 * the security chain and Spring MVC can see it, and
 * {@link GlobalExceptionHandler} keeps non-REQUEST-dispatch IOExceptions
 * quiet. Permitting the include instead (the first attempt) let Spring MVC
 * consume the pending async result, so the queued ASYNC dispatch re-ran the
 * stream handler; the exact closed-connection count guards against that.
 * <p>
 * The test runs a real embedded Tomcat with the project's real security
 * configuration and the real {@link GlobalExceptionHandler} (no copies, no
 * subclasses), plus a stub SSE controller shaped like the production signal
 * stream endpoint. Sockets are aborted with RST or FIN to emulate clients
 * going away. Noise is counted on both channels Tomcat can take: logback
 * (application logging) and JULI (Tomcat's own logger, which an embedded
 * context does not bridge through logback).
 * <p>
 * The whole suite runs in one JVM and other tests' cached Spring contexts
 * keep logging from their own background schedulers, so only events logged
 * on threads owned by this test's server are counted (see {@link #isOwnThread}).
 */
class SignalStreamAbortLogTest {

    private static final int CONNECTIONS = 12;
    private static final long CLOSED_COUNT_TIMEOUT_MS = 15_000;
    private static final long SETTLE_MS = 3_000;
    private static final String STREAM_PATH = "/api/v1/farms/{farmId}/signals/stream";
    private static final String HEARTBEAT_THREAD_NAME = "signal-stream-test-heartbeat";
    /**
     * Per-user-farm stream limit wired into the real {@link SignalStreamHub}
     * for the connection-limit scenario (issue #61), via the test property
     * source.
     */
    private static final int STREAM_LIMIT = 2;
    private static final Long LIMIT_USER_ID = 9L;
    private static final Long LIMIT_TENANT_ID = 7L;
    /** Thread-name prefix of this server's Tomcat endpoint, recorded by {@link RequestThreadRecorder}. */
    private static final AtomicReference<String> REQUEST_THREAD_PREFIX = new AtomicReference<>();

    private AnnotationConfigServletWebServerApplicationContext context;
    private StubSignalStreamController stubController;
    private SignalRevisionService signalRevisionService;
    private ListAppender<ILoggingEvent> logbackCapture;
    private JuliCapture juliCapture;

    // ----- scenarios -----

    /**
     * The application notices the dead socket first: the 300 ms heartbeat send
     * fails on every reset-aborted connection and the hub's
     * completeWithError(IOException) re-dispatch must stay silent.
     */
    @Test
    void appDetectsFirstRstAbortsQuietly() throws Exception {
        try {
            startApplication(300);
            int connected = abortStreams(true);
            awaitAppNoticedClosedConnections();
            settle();
            stopContext();
            assertAbortsWereQuiet(connected);
        } finally {
            stopContext();
            detachCapture();
        }
    }

    /**
     * The client goes away behind a proxy that closes the upstream with FIN:
     * the first heartbeat after the FIN still succeeds, the next one fails.
     */
    @Test
    void appDetectsFirstFinAbortsQuietly() throws Exception {
        try {
            startApplication(1000);
            int connected = abortStreams(false);
            awaitAppNoticedClosedConnections();
            settle();
            stopContext();
            assertAbortsWereQuiet(connected);
        } finally {
            stopContext();
            detachCapture();
        }
    }

    /**
     * The application never writes again (heartbeat far in the future), so
     * only the container could notice the FIN: whatever the container does,
     * it must not log WARN+ either.
     */
    @Test
    void containerOnlyDetectionStaysQuiet() throws Exception {
        try {
            startApplication(600_000);
            int connected = abortStreams(false);
            settle();
            stopContext();
            assertEquals(CONNECTIONS, connected,
                    "every connection must have received the first frame before the abort");
            assertNoWarnOrAbove();
        } finally {
            stopContext();
            detachCapture();
        }
    }

    /**
     * A container error-page dispatch on an uncommitted response must keep its
     * existing behaviour (ERROR dispatch is still authorized and an anonymous
     * caller gets the 401 entry point) and must not log at WARN+.
     */
    @Test
    void errorPageDispatchOnUncommittedResponseStillReturns401() throws Exception {
        try {
            startApplication(300);
            String response = httpGet(port(), STREAM_PATH.replace("{farmId}", "1")
                    + "?ticket=x&probe=sendError");
            settle();
            stopContext();
            assertTrue(firstLine(response).contains(" 401"),
                    "sendError on the stream endpoint must keep the existing 401 behaviour, got: "
                            + firstLine(response));
            assertNoWarnOrAbove();
        } finally {
            stopContext();
            detachCapture();
        }
    }

    /** Ordinary anonymous requests stay rejected exactly as before. */
    @Test
    void anonymousRequestsStayDenied() throws Exception {
        try {
            startApplication(300);
            String anyApi = httpGet(port(), "/api/v1/anything");
            String errorPage = httpGet(port(), "/error");
            settle();
            stopContext();
            assertTrue(firstLine(anyApi).contains(" 401"),
                    "anonymous API access must stay denied, got: " + firstLine(anyApi));
            assertTrue(firstLine(errorPage).contains(" 401"),
                    "direct /error access must stay denied, got: " + firstLine(errorPage));
            assertNoWarnOrAbove();
        } finally {
            stopContext();
            detachCapture();
        }
    }

    // ----- issue #61: bad stream requests are 400s, not 500s -----

    /**
     * Issue #61: a stream request without the required {@code ticket}
     * parameter is the caller's fault and must be answered 400 by the
     * request-binding handler instead of the generic 500, and must not log
     * ERROR (the WARN line of the handler is expected).
     */
    @Test
    void missingTicketParameterReturns400WithoutErrorLog() throws Exception {
        try {
            startApplication(300);
            String response = httpGet(port(), STREAM_PATH.replace("{farmId}", "1"));
            assertTrue(firstLine(response).contains(" 400"),
                    "missing ticket must yield 400, got: " + firstLine(response)
                            + describeOwnErrorEvents());
            settle();
            stopContext();
            assertNoError();
        } finally {
            stopContext();
            detachCapture();
        }
    }

    /**
     * An SSE client advertises {@code Accept: text/event-stream}: the answer
     * must still be 400 (not 406/500) and without a JSON body — writing the
     * JSON error body into a text/event-stream-only request would raise
     * HttpMediaTypeNotAcceptableException and let the original exception
     * escape as a 500 again (issue #61, the "Failure in @ExceptionHandler"
     * noise from #43).
     */
    @Test
    void missingTicketWithSseAcceptReturnsBodyless400WithoutErrorLog() throws Exception {
        try {
            startApplication(300);
            String response = httpGet(port(), STREAM_PATH.replace("{farmId}", "1"),
                    "text/event-stream");
            assertTrue(firstLine(response).contains(" 400"),
                    "missing ticket with SSE accept must yield 400, got: " + firstLine(response)
                            + describeOwnErrorEvents());
            assertFalse(response.contains("VALIDATION_ERROR"),
                    "the SSE branch must not attempt a JSON body, got: " + response);
            settle();
            stopContext();
            assertNoError();
        } finally {
            stopContext();
            detachCapture();
        }
    }

    /**
     * A path variable of the wrong type ({@code farmId} is numeric) fails
     * binding exactly like a missing parameter and must be a 400 too
     * (issue #61).
     */
    @Test
    void malformedFarmIdReturns400WithoutErrorLog() throws Exception {
        try {
            startApplication(300);
            String response = httpGet(port(), STREAM_PATH.replace("{farmId}", "not-a-number")
                    + "?ticket=" + UUID.randomUUID());
            assertTrue(firstLine(response).contains(" 400"),
                    "malformed farmId must yield 400, got: " + firstLine(response)
                            + describeOwnErrorEvents());
            settle();
            stopContext();
            assertNoError();
        } finally {
            stopContext();
            detachCapture();
        }
    }

    /**
     * Issue #61: with the real {@link SignalStreamHub} wired (limit
     * {@value #STREAM_LIMIT} via the test property source), the first
     * {@value #STREAM_LIMIT} stream connects are answered normally with their
     * first frame, while the next connect is rejected with 429 (not 500) and
     * without an ERROR log. The SSE-accept request gets the bodyless 429; a
     * request without an Accept header gets the JSON body carrying
     * RATE_LIMIT_EXCEEDED.
     */
    @Test
    void connectionLimitIsAnswered429WithoutErrorLog() throws Exception {
        List<Socket> openConnections = new ArrayList<>();
        try {
            startApplication(300);
            stubRevisionForLimit(1L);
            String limitStream = STREAM_PATH.replace("{farmId}", "1")
                    + "?ticket=" + UUID.randomUUID() + "&probe=limit";
            for (int slot = 0; slot < STREAM_LIMIT; slot++) {
                openConnections.add(openStreamAndKeep(port(), limitStream, null));
            }
            String sseRejected = httpGet(port(), limitStream, "text/event-stream");
            assertTrue(firstLine(sseRejected).contains(" 429"),
                    "the over-limit SSE request must get 429, got: " + firstLine(sseRejected)
                            + describeOwnErrorEvents());
            assertFalse(sseRejected.contains("RATE_LIMIT_EXCEEDED"),
                    "the SSE branch must not attempt a JSON body, got: " + sseRejected);
            String jsonRejected = httpGet(port(), limitStream);
            assertTrue(firstLine(jsonRejected).contains(" 429"),
                    "the over-limit request without Accept must get 429, got: "
                            + firstLine(jsonRejected) + describeOwnErrorEvents());
            assertTrue(jsonRejected.contains("RATE_LIMIT_EXCEEDED"),
                    "the JSON body must carry the rate-limit code, got: " + jsonRejected);
            closeQuietly(openConnections);
            settle();
            stopContext();
            assertNoError();
        } finally {
            closeQuietly(openConnections);
            stopContext();
            detachCapture();
        }
    }

    /**
     * Issue #61: a stream request whose cursor cannot be parsed (the mock
     * validator throws for the same shapes the real one rejects: "0" has no
     * three components, "abc" has non-numeric components) must be answered
     * 409 with the dedicated code instead of the generic 500, and must not
     * log ERROR. The SSE-accept request gets the bodyless 409; a request
     * without an Accept header gets the JSON body carrying
     * SIGNAL_CURSOR_INVALID.
     */
    @Test
    void invalidStreamCursorIsAnswered409WithoutErrorLog() throws Exception {
        try {
            startApplication(300);
            FarmSignalRevision revision = stubRevisionForLimit(1L);
            when(signalRevisionService.validateMapCursor(revision, "0"))
                    .thenThrow(new SignalCursorInvalidException(
                            "cursor must be statusRevision:positionRevision:fenceGeometryRevision"));
            when(signalRevisionService.validateMapCursor(revision, "abc"))
                    .thenThrow(new SignalCursorInvalidException(
                            "cursor components must be non-negative integers"));
            String zeroCursor = STREAM_PATH.replace("{farmId}", "1")
                    + "?ticket=" + UUID.randomUUID() + "&probe=limit&cursor=0";
            String sseRejected = httpGet(port(), zeroCursor, "text/event-stream");
            assertTrue(firstLine(sseRejected).contains(" 409"),
                    "the zero-cursor SSE request must get 409, got: " + firstLine(sseRejected)
                            + describeOwnErrorEvents());
            assertFalse(sseRejected.contains("SIGNAL_CURSOR_INVALID"),
                    "the SSE branch must not attempt a JSON body, got: " + sseRejected);
            String nonNumericCursor = STREAM_PATH.replace("{farmId}", "1")
                    + "?ticket=" + UUID.randomUUID() + "&probe=limit&cursor=abc";
            String jsonRejected = httpGet(port(), nonNumericCursor);
            assertTrue(firstLine(jsonRejected).contains(" 409"),
                    "the non-numeric-cursor request without Accept must get 409, got: "
                            + firstLine(jsonRejected) + describeOwnErrorEvents());
            assertTrue(jsonRejected.contains("SIGNAL_CURSOR_INVALID"),
                    "the JSON body must carry the cursor code, got: " + jsonRejected);
            settle();
            stopContext();
            assertNoError();
        } finally {
            stopContext();
            detachCapture();
        }
    }

    /**
     * Review fix for #61: a handler method that declares a path variable its
     * mapping template does not have (the {@code ghost=1} gated stub endpoint
     * below is exactly that shape) is a server-side routing bug: it must keep
     * the generic 500 with its ERROR log, not the client-error 400 of the
     * request-binding family handler.
     */
    @Test
    void missingPathVariableStaysServerErrorWith500() throws Exception {
        try {
            startApplication(300);
            String response = httpGet(port(), "/health");
            assertTrue(firstLine(response).contains(" 500"),
                    "a missing path variable is a server-side routing bug and must stay 500, got: "
                            + firstLine(response) + describeOwnErrorEvents());
            settle();
            stopContext();
            assertServerErrorForMissingPathVariable();
        } finally {
            stopContext();
            detachCapture();
        }
    }

    /**
     * The dev-investigated #61 family case: an SSE stream request whose
     * ticket is forged, or whose ticket an earlier request already consumed,
     * ends in ApiException(SIGNAL_STREAM_TICKET_INVALID). handleApiException
     * must answer 401 without a body and without any ERROR on either channel
     * (previously the JSON body write failed, the exception escaped to the
     * container and the client got 401 plus a container error page while the
     * server logged ERROR and a "Failure in {@code @ExceptionHandler}" WARN).
     */
    @Test
    void forgedAndReusedTicketsWithSseAcceptReturnBodyless401WithoutErrorLog() throws Exception {
        List<Socket> openConnections = new ArrayList<>();
        try {
            startApplication(300);
            SignalStreamTicketService tickets = context.getBean(SignalStreamTicketService.class);
            TicketGrant grant = tickets.issue(LIMIT_USER_ID, LIMIT_TENANT_ID, 1L);
            String cookie = StubSignalStreamController.STREAM_TOKEN_COOKIE + "_" + grant.ticket()
                    + "=" + grant.streamToken();
            String path = STREAM_PATH.replace("{farmId}", "1");
            String forged = httpGetWithCookie(port(),
                    path + "?ticket=" + UUID.randomUUID() + "&probe=ticket",
                    "text/event-stream", cookie);
            assertTrue(firstLine(forged).contains(" 401"),
                    "a forged ticket must yield 401, got: " + firstLine(forged)
                            + describeOwnErrorEvents());
            assertFalse(forged.contains("SIGNAL_STREAM_TICKET_INVALID"),
                    "the SSE branch must not attempt a JSON body, got: " + forged);
            assertFalse(forged.contains("\"timestamp\""),
                    "no container error page may be rendered for a handled 401, got: " + forged);
            Socket firstUse = openStreamAndKeep(port(),
                    path + "?ticket=" + grant.ticket() + "&probe=ticket", cookie);
            openConnections.add(firstUse);
            String reused = httpGetWithCookie(port(),
                    path + "?ticket=" + grant.ticket() + "&probe=ticket",
                    "text/event-stream", cookie);
            assertTrue(firstLine(reused).contains(" 401"),
                    "a reused ticket must yield 401, got: " + firstLine(reused)
                            + describeOwnErrorEvents());
            assertFalse(reused.contains("SIGNAL_STREAM_TICKET_INVALID"),
                    "the SSE branch must not attempt a JSON body, got: " + reused);
            assertFalse(reused.contains("\"timestamp\""),
                    "no container error page may be rendered for a handled 401, got: " + reused);
            closeQuietly(openConnections);
            settle();
            stopContext();
            assertNoError();
        } finally {
            closeQuietly(openConnections);
            stopContext();
            detachCapture();
        }
    }

    /**
     * The stream stub only produces text/event-stream, so a JSON-only Accept
     * is rejected during handler-mapping with
     * {@code HttpMediaTypeNotAcceptableException} — the request never reaches
     * the controller, so missing ticket / forged ticket / invalid cursor all
     * surface as the same 406 (previously: generic 500 + ERROR, the dev
     * report on #61). A JSON client can still read the error body because
     * the advice method itself carries no produces restriction.
     */
    @Test
    void jsonOnlyAcceptOnStreamEndpointGets406WithoutErrorLog() throws Exception {
        try {
            startApplication(300);
            String path = STREAM_PATH.replace("{farmId}", "1");
            String missingTicket = httpGetWithCookie(port(), path, "application/json", null);
            assertTrue(firstLine(missingTicket).contains(" 406"),
                    "missing ticket with JSON-only accept must yield 406, got: "
                            + firstLine(missingTicket) + describeOwnErrorEvents());
            assertTrue(missingTicket.contains("VALIDATION_ERROR"),
                    "a JSON client must be able to read the 406 body, got: " + missingTicket);
            String forged = httpGetWithCookie(port(),
                    path + "?ticket=" + UUID.randomUUID() + "&probe=ticket",
                    "application/json", null);
            assertTrue(firstLine(forged).contains(" 406"),
                    "forged ticket with JSON-only accept must yield 406, got: "
                            + firstLine(forged) + describeOwnErrorEvents());
            assertTrue(forged.contains("VALIDATION_ERROR"),
                    "a JSON client must be able to read the 406 body, got: " + forged);
            String badCursor = httpGetWithCookie(port(),
                    path + "?ticket=x&probe=limit&cursor=abc",
                    "application/json", null);
            assertTrue(firstLine(badCursor).contains(" 406"),
                    "invalid cursor with JSON-only accept must yield 406, got: "
                            + firstLine(badCursor) + describeOwnErrorEvents());
            assertTrue(badCursor.contains("VALIDATION_ERROR"),
                    "a JSON client must be able to read the 406 body, got: " + badCursor);
            settle();
            stopContext();
            assertNoError();
        } finally {
            stopContext();
            detachCapture();
        }
    }

    // ----- application lifecycle -----

    /**
     * Starts a real servlet container with the project's SecurityConfig and the
     * project's GlobalExceptionHandler. SecurityAutoConfiguration is left out
     * on purpose: Boot's default chain would win the ordering over the
     * project's. The capture is attached before the scenario so that events
     * logged up to and after context.close() all count.
     */
    private void startApplication(long heartbeatMs) {
        attachCapture();
        REQUEST_THREAD_PREFIX.set(null);
        context = new AnnotationConfigServletWebServerApplicationContext();
        context.getEnvironment().getPropertySources().addFirst(new MapPropertySource(
                "signal-stream-abort-test", Map.of(
                "server.port", "0",
                "server.address", "127.0.0.1",
                "signal.stream.max-connections-per-user-farm", String.valueOf(STREAM_LIMIT))));
        context.register(
                SecurityConfig.class,
                GlobalExceptionHandler.class,
                TestBeans.class,
                WebLayer.class,
                StubSignalStreamController.class);
        context.refresh();
        stubController = context.getBean(StubSignalStreamController.class);
        stubController.configureHeartbeat(heartbeatMs);
        signalRevisionService = context.getBean(SignalRevisionService.class);
    }

    private void stopContext() {
        if (context != null) {
            if (stubController != null && stubController.completeAllLive() > 0) {
                // End still-open streams before the container stops: expiring
                // live async requests at shutdown raises AsyncRequestTimeoutException
                // through the generic handler. That is graceful-shutdown behaviour,
                // unrelated to the client-disconnect noise under test (issue #43).
                // Give the ASYNC re-dispatches of the drained emitters time to finish
                // so the capture below still sees everything they log.
                try {
                    Thread.sleep(1_000L);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                }
            }
            context.close();
            context = null;
        }
    }

    private void attachCapture() {
        logbackCapture = new ListAppender<>();
        logbackCapture.start();
        ((Logger) LoggerFactory.getLogger(Logger.ROOT_LOGGER_NAME)).addAppender(logbackCapture);
        juliCapture = new JuliCapture();
        java.util.logging.Logger.getLogger("").addHandler(juliCapture);
    }

    private void detachCapture() {
        if (juliCapture != null) {
            java.util.logging.Logger.getLogger("").removeHandler(juliCapture);
            juliCapture = null;
        }
        if (logbackCapture != null) {
            ((Logger) LoggerFactory.getLogger(Logger.ROOT_LOGGER_NAME)).detachAppender(logbackCapture);
            logbackCapture = null;
        }
    }

    private int port() {
        return context.getWebServer().getPort();
    }

    /**
     * Stubs the mocked {@link SignalRevisionService} so the real hub's
     * connect reaches its first {@code :connected} frame for the limit
     * scenario: current revision equals the requested cursor, so no
     * signal-changed event follows the comment. Returns the revision so
     * other scenarios can stub further cursor validations against it.
     */
    private FarmSignalRevision stubRevisionForLimit(Long farmId) {
        FarmSignalRevision revision = new FarmSignalRevision(
                farmId, 1L, 0L, 0L, Instant.parse("2026-09-28T00:00:00Z"));
        when(signalRevisionService.ensureFarm(farmId)).thenReturn(revision);
        when(signalRevisionService.validateMapCursor(revision, "0:0:0"))
                .thenReturn(new MapCursor(1L, 0L, 0L));
        return revision;
    }

    // ----- assertions -----

    private void awaitAppNoticedClosedConnections() throws InterruptedException {
        long deadline = System.currentTimeMillis() + CLOSED_COUNT_TIMEOUT_MS;
        while (System.currentTimeMillis() < deadline
                && stubController.closedConnections() < CONNECTIONS) {
            Thread.sleep(100);
        }
    }

    private static void settle() throws InterruptedException {
        // Fixed grace period so async re-dispatches and container error handling
        // have finished before the captures are read.
        Thread.sleep(SETTLE_MS);
    }

    private void assertAbortsWereQuiet(int connected) {
        assertEquals(CONNECTIONS, connected,
                "every connection must have received the first frame before the abort");
        assertEquals(CONNECTIONS, stubController.closedConnections(),
                "the application must have noticed all " + CONNECTIONS + " dead connections");
        assertNoWarnOrAbove();
    }

    /**
     * Whether a logging thread belongs to this test's embedded application.
     * Tomcat names request threads {@code <endpoint name>-exec-N} (poller and
     * acceptor threads share the endpoint name), and the endpoint name is
     * unique per embedded server inside a JVM. Everything else, such as the
     * scheduler of a Spring context some other test left running, is foreign
     * and says nothing about this application. The prefix is recorded by a
     * filter that sees every dispatch, so scenarios that never reach the
     * stream endpoint (anonymous access) count the server's logs as well.
     */
    private static boolean isOwnThread(String threadName) {
        String prefix = REQUEST_THREAD_PREFIX.get();
        return (prefix != null && threadName.startsWith(prefix))
                || HEARTBEAT_THREAD_NAME.equals(threadName);
    }

    /**
     * The server-error path keeps the generic handler's logging on this
     * server's threads: exactly one ERROR carrying the missing path-variable
     * exception, no plain WARN line (that would be the client-error treatment
     * the review rejected), and no container SEVERE record.
     */
    private void assertServerErrorForMissingPathVariable() {
        if (REQUEST_THREAD_PREFIX.get() == null) {
            fail("no request thread of this server was observed; the quiet assertion would be vacuous");
        }
        List<ILoggingEvent> ownErrors = logbackCapture.list.stream()
                .filter(event -> event.getLevel().isGreaterOrEqual(Level.ERROR))
                .filter(event -> isOwnThread(event.getThreadName()))
                .toList();
        List<ILoggingEvent> ownPlainWarns = logbackCapture.list.stream()
                .filter(event -> event.getLevel() == Level.WARN)
                .filter(event -> isOwnThread(event.getThreadName()))
                .toList();
        List<String> juliSevere = juliCapture.records.stream()
                .filter(record -> isOwnThread(record.threadName()))
                .filter(record -> record.line().startsWith("SEVERE"))
                .map(JuliCapture.Record::line)
                .toList();
        assertEquals(1, ownErrors.size(),
                () -> "expected exactly one ERROR for the server-side bug, got: " + ownErrors.size());
        assertEquals("org.springframework.web.bind.MissingPathVariableException",
                ownErrors.get(0).getThrowableProxy() == null
                        ? null
                        : ownErrors.get(0).getThrowableProxy().getClassName(),
                "the ERROR must carry the missing path-variable exception");
        assertEquals(0, ownPlainWarns.size(),
                () -> "a server-side routing bug must not be logged as a client WARN, got: "
                        + ownPlainWarns.stream().map(ILoggingEvent::getFormattedMessage).toList());
        assertEquals(0, juliSevere.size(),
                () -> "the container must stay quiet for the handled server error, got: " + juliSevere);
    }

    private void assertNoWarnOrAbove() {
        if (REQUEST_THREAD_PREFIX.get() == null) {
            fail("no request thread of this server was observed; the quiet assertion would be vacuous");
        }
        List<ILoggingEvent> ownWarnPlus = logbackCapture.list.stream()
                .filter(event -> event.getLevel().isGreaterOrEqual(Level.WARN))
                .filter(event -> isOwnThread(event.getThreadName()))
                .toList();
        long foreignWarnPlus = logbackCapture.list.stream()
                .filter(event -> event.getLevel().isGreaterOrEqual(Level.WARN))
                .filter(event -> !isOwnThread(event.getThreadName()))
                .count();
        List<String> juliWarningPlus = juliCapture.records.stream()
                .filter(record -> isOwnThread(record.threadName()))
                .map(JuliCapture.Record::line)
                .toList();
        if (ownWarnPlus.isEmpty() && juliWarningPlus.isEmpty()) {
            return;
        }
        StringBuilder failure = new StringBuilder(
                "client disconnects must not produce WARN+ logs on any channel ("
                        + foreignWarnPlus + " WARN+ events from foreign threads were ignored)");
        failure.append("\nlogback WARN+ events (").append(ownWarnPlus.size()).append("):");
        for (ILoggingEvent event : ownWarnPlus) {
            String throwable = event.getThrowableProxy() == null ? ""
                    : " | " + event.getThrowableProxy().getClassName();
            failure.append("\n  [").append(event.getLevel()).append("] ")
                    .append(event.getThreadName()).append(" ")
                    .append(event.getLoggerName()).append(" : ")
                    .append(event.getFormattedMessage()).append(throwable);
        }
        failure.append("\nJULI WARNING+ records (").append(juliWarningPlus.size()).append("):");
        for (String record : juliWarningPlus) {
            failure.append("\n  ").append(record);
        }
        fail(failure.toString());
    }

    /**
     * The WARN-allowing sibling of {@link #assertNoWarnOrAbove()} for issue
     * #61: a bad request is answered with a deliberate one-line WARN, so only
     * ERROR+ is forbidden; same thread isolation and vacuity guard as above.
     */
    private void assertNoError() {
        if (REQUEST_THREAD_PREFIX.get() == null) {
            fail("no request thread of this server was observed; the quiet assertion would be vacuous");
        }
        List<ILoggingEvent> ownErrors = logbackCapture.list.stream()
                .filter(event -> event.getLevel().isGreaterOrEqual(Level.ERROR))
                .filter(event -> isOwnThread(event.getThreadName()))
                .toList();
        List<String> juliSevere = juliCapture.records.stream()
                .filter(record -> isOwnThread(record.threadName()))
                .filter(record -> record.line().startsWith("SEVERE"))
                .map(JuliCapture.Record::line)
                .toList();
        if (ownErrors.isEmpty() && juliSevere.isEmpty()) {
            return;
        }
        StringBuilder failure = new StringBuilder(
                "bad requests must not produce ERROR logs on any channel");
        failure.append("\nlogback ERROR+ events (").append(ownErrors.size()).append("):");
        for (ILoggingEvent event : ownErrors) {
            String throwable = event.getThrowableProxy() == null ? ""
                    : " | " + event.getThrowableProxy().getClassName();
            failure.append("\n  [").append(event.getLevel()).append("] ")
                    .append(event.getThreadName()).append(" ")
                    .append(event.getLoggerName()).append(" : ")
                    .append(event.getFormattedMessage()).append(throwable);
        }
        failure.append("\nJULI SEVERE records (").append(juliSevere.size()).append("):");
        for (String record : juliSevere) {
            failure.append("\n  ").append(record);
        }
        fail(failure.toString());
    }

    /** Diagnostic-only formatting of this server's ERROR+ events (no vacuity guard, never fails). */
    private String describeOwnErrorEvents() {
        List<ILoggingEvent> ownErrors = logbackCapture == null ? List.of()
                : logbackCapture.list.stream()
                        .filter(event -> event.getLevel().isGreaterOrEqual(Level.ERROR))
                        .filter(event -> isOwnThread(event.getThreadName()))
                        .toList();
        if (ownErrors.isEmpty()) {
            return "";
        }
        StringBuilder out = new StringBuilder("\nERROR+ events while serving the request:");
        for (ILoggingEvent event : ownErrors) {
            String throwable = event.getThrowableProxy() == null ? ""
                    : " | " + event.getThrowableProxy().getClassName();
            out.append("\n  [").append(event.getLevel()).append("] ")
                    .append(event.getLoggerName()).append(" : ")
                    .append(event.getFormattedMessage()).append(throwable);
        }
        return out.toString();
    }

    // ----- socket helpers -----

    /** Opens every stream connection in turn and aborts it (RST or FIN). Returns how many saw the first frame. */
    private int abortStreams(boolean reset) throws IOException {
        int connected = 0;
        for (int i = 0; i < CONNECTIONS; i++) {
            String received = openStreamAndAbort(port(), reset);
            if (received.contains(":connected")) {
                connected++;
            }
        }
        return connected;
    }

    /** Plain GET on a raw socket; reads everything until the server closes the connection. */
    private static String httpGet(int port, String path) throws IOException {
        return httpGet(port, path, null);
    }

    /** Same as {@link #httpGet(int, String)} with an explicit Accept header (null = none). */
    private static String httpGet(int port, String path, String acceptHeader) throws IOException {
        return httpGetWithCookie(port, path, acceptHeader, null);
    }

    /**
     * GET on a raw socket with an explicit Accept header and an optional
     * cookie (e.g. the ticket-scoped stream token of the production
     * controller shape); reads everything until the server closes.
     */
    private static String httpGetWithCookie(int port, String path, String acceptHeader,
                                            String cookie) throws IOException {
        String acceptLine = acceptHeader == null ? "" : "Accept: " + acceptHeader + "\r\n";
        String cookieLine = cookie == null ? "" : "Cookie: " + cookie + "\r\n";
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress("127.0.0.1", port), 5000);
            socket.setSoTimeout(8000);
            socket.getOutputStream().write(("GET " + path + " HTTP/1.1\r\nHost: localhost\r\n"
                    + acceptLine + cookieLine + "Connection: close\r\n\r\n")
                    .getBytes(StandardCharsets.UTF_8));
            socket.getOutputStream().flush();
            StringBuilder received = new StringBuilder();
            byte[] buf = new byte[1024];
            while (received.length() < 4096) {
                int n = socket.getInputStream().read(buf);
                if (n < 0) {
                    break;
                }
                received.append(new String(buf, 0, n, StandardCharsets.UTF_8));
            }
            return received.toString();
        }
    }

    private static String firstLine(String response) {
        int end = response.indexOf("\r\n");
        return end < 0 ? response : response.substring(0, end);
    }

    /**
     * Opens one SSE request with a raw socket and returns the still-open
     * socket once the first {@code :connected} frame arrived; used to hold
     * stream connections open while a later request tests the connection
     * limit or the ticket validation (issue #61). Fails if the server closes
     * before the first frame.
     */
    private static Socket openStreamAndKeep(int port, String pathWithQuery,
                                            String cookie) throws IOException {
        String cookieLine = cookie == null ? "" : "Cookie: " + cookie + "\r\n";
        Socket socket = new Socket();
        socket.connect(new InetSocketAddress("127.0.0.1", port), 5000);
        socket.setSoTimeout(8000);
        socket.getOutputStream().write(("GET " + pathWithQuery + " HTTP/1.1\r\nHost: localhost\r\n"
                + "Accept: text/event-stream\r\n" + cookieLine + "\r\n")
                .getBytes(StandardCharsets.UTF_8));
        socket.getOutputStream().flush();
        StringBuilder received = new StringBuilder();
        byte[] buf = new byte[256];
        while (received.indexOf(":connected") < 0 && received.length() < 4096) {
            int n = socket.getInputStream().read(buf);
            if (n < 0) {
                throw new IOException(
                        "server closed the stream before the first frame, got: " + received);
            }
            received.append(new String(buf, 0, n, StandardCharsets.UTF_8));
        }
        return socket;
    }

    /** Best-effort close of kept-open stream sockets; the container also notices dead sockets. */
    private static void closeQuietly(List<Socket> sockets) {
        for (Socket socket : sockets) {
            try {
                socket.close();
            } catch (IOException ignored) {
                // already dead
            }
        }
    }

    /**
     * Opens one SSE request with a raw socket, waits for the first
     * {@code :connected} frame, then aborts: RST (soLinger 0) emulates an
     * abrupt client death that the server only notices on its next write;
     * a plain close (FIN) emulates a proxy dropping the upstream.
     */
    private static String openStreamAndAbort(int port, boolean reset) throws IOException {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress("127.0.0.1", port), 5000);
            socket.setSoTimeout(8000);
            socket.getOutputStream().write(("GET " + STREAM_PATH.replace("{farmId}", "1")
                    + "?ticket=" + UUID.randomUUID()
                    + " HTTP/1.1\r\nHost: localhost\r\nAccept: text/event-stream\r\n\r\n")
                    .getBytes(StandardCharsets.UTF_8));
            socket.getOutputStream().flush();
            StringBuilder received = new StringBuilder();
            byte[] buf = new byte[256];
            while (received.indexOf(":connected") < 0 && received.length() < 4096) {
                int n = socket.getInputStream().read(buf);
                if (n < 0) {
                    break;
                }
                received.append(new String(buf, 0, n, StandardCharsets.UTF_8));
            }
            if (reset) {
                socket.setSoLinger(true, 0);
            }
            return received.toString();
        }
    }

    /** Collects Tomcat's own WARNING+ records (JULI), which logback never sees in an embedded context. */
    private static final class JuliCapture extends java.util.logging.Handler {

        record Record(String threadName, String line) {
        }

        private final ConcurrentLinkedQueue<Record> records = new ConcurrentLinkedQueue<>();

        @Override
        public void publish(java.util.logging.LogRecord record) {
            if (record.getLevel().intValue() < java.util.logging.Level.WARNING.intValue()) {
                return;
            }
            // A LogRecord carries a thread id, not a name. JULI publishes
            // synchronously on the logging thread, so the id matches here.
            String threadName = record.getLongThreadID() == Thread.currentThread().getId()
                    ? Thread.currentThread().getName()
                    : "thread-id-" + record.getLongThreadID();
            StringBuilder line = new StringBuilder(record.getLevel() + " " + record.getLoggerName()
                    + " : " + record.getMessage());
            for (Throwable t = record.getThrown(); t != null; t = t.getCause()) {
                line.append(" | ").append(t.getClass().getName()).append(": ").append(t.getMessage());
            }
            records.add(new Record(threadName, line.toString()));
        }

        @Override
        public void flush() {
        }

        @Override
        public void close() {
        }
    }

    // ----- test wiring -----

    /** The web layer of a web-slice test, composed by hand so a real servlet container is used. */
    @Configuration(proxyBeanMethods = false)
    @Import({
            ServletWebServerFactoryAutoConfiguration.class,
            DispatcherServletAutoConfiguration.class,
            WebMvcAutoConfiguration.class,
            HttpMessageConvertersAutoConfiguration.class,
            JacksonAutoConfiguration.class,
            PropertyPlaceholderAutoConfiguration.class,
            ErrorMvcAutoConfiguration.class,
            // SecurityAutoConfiguration is left out on purpose: it would also
            // register Boot's default chain, which then wins on ordering.
            SecurityFilterAutoConfiguration.class})
    static class WebLayer {
    }

    /** The two security filters with mocked dependencies, a mocked message resolver, and the thread recorder. */
    @Configuration(proxyBeanMethods = false)
    static class TestBeans {

        // Test-only: placed right behind the production include filter so it
        // sees every dispatch the server processes, including those the
        // security chain is about to reject.
        @Bean
        FilterRegistrationBean<Filter> requestThreadRecorder() {
            FilterRegistrationBean<Filter> registration = new FilterRegistrationBean<>(new RequestThreadRecorder());
            registration.setDispatcherTypes(EnumSet.allOf(DispatcherType.class));
            registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 1);
            registration.addUrlPatterns("/*");
            return registration;
        }

        // The real filters: both pass anonymous requests through unchanged
        // (a mocked filter would swallow the chain).
        @Bean
        JwtAuthenticationFilter jwtAuthenticationFilter() {
            return new JwtAuthenticationFilter(Mockito.mock(JwtTokenProvider.class));
        }

        @Bean
        ApiKeyAuthFilter apiKeyAuthFilter() {
            return new ApiKeyAuthFilter(
                    Mockito.mock(ApiKeyAuthService.class),
                    Mockito.mock(TenantSubscriptionResolver.class));
        }

        @Bean
        MessageResolver messageResolver() {
            return Mockito.mock(MessageResolver.class);
        }

        /**
         * The real signal-stream beans behind the connection-limit scenario
         * (issue #61): the production hub constructor reads the small limit
         * from the test property source; revision stubs only validate the
         * cursor so connect reaches its first frame.
         */
        @Bean
        SignalRevisionService signalRevisionService() {
            return Mockito.mock(SignalRevisionService.class);
        }

        @Bean
        SignalStreamTicketService signalStreamTicketService() {
            return new SignalStreamTicketService(
                    Clock.fixed(Instant.parse("2026-09-28T00:00:00Z"), ZoneOffset.UTC),
                    Duration.ofSeconds(30),
                    Duration.ofMinutes(10));
        }

        @Bean
        SignalStreamHub signalStreamHub(
                SignalRevisionService revisionService,
                @Value("${signal.stream.max-connections-per-user-farm:5}")
                int maxConnectionsPerUserFarm) {
            return new SignalStreamHub(revisionService, maxConnectionsPerUserFarm);
        }
    }

    /** Test-only filter that records the thread-name prefix of this server's Tomcat request threads. */
    static class RequestThreadRecorder implements Filter {
        @Override
        public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
                throws IOException, ServletException {
            String threadName = Thread.currentThread().getName();
            int exec = threadName.lastIndexOf("-exec-");
            if (exec > 0) {
                REQUEST_THREAD_PREFIX.compareAndSet(null, threadName.substring(0, exec));
            }
            chain.doFilter(request, response);
        }
    }

    /**
     * Stub controller shaped like the production signal stream endpoint (first
     * frame immediately, then a comment heartbeat; on a failed send the hub
     * completes the emitter with a plain IOException). No @ExceptionHandler of
     * its own, so errors surface through the real GlobalExceptionHandler. The
     * stream method declares the same required {@code ticket} parameter as the
     * production endpoint, so a request without it fails binding the same way
     * (issue #61).
     */
    @RestController
    static class StubSignalStreamController {

        private static final String STREAM_TOKEN_COOKIE = "sl_signal_stream";

        private final ScheduledExecutorService heartbeatExecutor =
                Executors.newSingleThreadScheduledExecutor(runnable -> {
                    Thread thread = new Thread(runnable, HEARTBEAT_THREAD_NAME);
                    thread.setDaemon(true);
                    return thread;
                });
        private final List<SseEmitter> live = new CopyOnWriteArrayList<>();
        private final AtomicInteger closedConnections = new AtomicInteger();
        private final SignalStreamHub signalStreamHub;
        private final SignalStreamTicketService ticketService;

        StubSignalStreamController(
                SignalStreamHub signalStreamHub,
                SignalStreamTicketService ticketService) {
            this.signalStreamHub = signalStreamHub;
            this.ticketService = ticketService;
        }

        private volatile long heartbeatMs = 300;

        void configureHeartbeat(long heartbeatMs) {
            this.heartbeatMs = heartbeatMs;
        }

        int closedConnections() {
            return closedConnections.get();
        }

        /**
         * Teardown only: gracefully ends every still-open emitter so container
         * shutdown stays clean. Returns how many emitters were still open.
         */
        int completeAllLive() {
            int drained = 0;
            for (SseEmitter emitter : live) {
                live.remove(emitter);
                drained++;
                try {
                    emitter.complete();
                } catch (Exception ignored) {
                    // the client may already be gone
                }
            }
            return drained;
        }

        @PreDestroy
        void shutdown() {
            heartbeatExecutor.shutdownNow();
        }

        /** Mirrors the production controller: the stream token rides in a ticket-scoped cookie. */
        private String streamCookie(HttpServletRequest request, String ticket) {
            Cookie[] cookies = request.getCookies();
            if (cookies == null) return null;
            String expectedName = STREAM_TOKEN_COOKIE + "_" + ticket;
            for (Cookie cookie : cookies) {
                if (expectedName.equals(cookie.getName())) {
                    return cookie.getValue();
                }
            }
            return null;
        }

        /**
         * A handler method that reads a path variable its mapping template
         * does not provide is a server-side routing bug; this stub has
         * exactly that shape on {@code /health} (permit-all and otherwise
         * unmapped in this slice). Argument resolution fails with
         * MissingPathVariableException before the method runs, which is the
         * production failure the review of issue #61 asked to keep a server
         * error. Kept OFF the stream path: an extra mapping there would turn
         * the json-only-Accept matrix of issue #61 into
         * UnsatisfiedServletRequestParameterException and hide the real
         * production behaviour.
         */
        @GetMapping("/health")
        public SseEmitter misroutedTemplateVariable(@PathVariable("ghost") long ghost) {
            // Never runs: argument resolution fails first.
            return null;
        }

        @GetMapping(path = STREAM_PATH, produces = "text/event-stream")
        public SseEmitter stream(@PathVariable long farmId,
                                 @RequestParam String ticket,
                                 @RequestParam(defaultValue = "0:0:0") String cursor,
                                 @RequestParam(required = false) String probe,
                                 HttpServletRequest request,
                                 HttpServletResponse response) throws IOException {
            if ("sendError".equals(probe)) {
                // Forces a real container error-page dispatch on an uncommitted response.
                response.sendError(418);
                return null;
            }
            if ("ticket".equals(probe)) {
                // Exactly the production controller's ticket validation:
                // consume the request ticket against the cookie-bound stream
                // token without browser reconnect. A forged ticket (unknown
                // to the service) and an already-used ticket both throw
                // ApiException(SIGNAL_STREAM_TICKET_INVALID); a valid ticket
                // falls through and opens a regular heartbeat stream.
                ticketService.consume(ticket, farmId, streamCookie(request, ticket), false);
            }
            if ("limit".equals(probe)) {
                // Route through the real SignalStreamHub (the test property
                // source sets a small per-user-farm limit): every request
                // issues a fresh grant, so the (N+1)th connect is rejected by
                // the hub. The optional cursor parameter also drives the
                // invalid-cursor scenario. Same shape as the production
                // controller: pass the hub's live count for this user+farm
                // pair (issue #61).
                TicketGrant issued = ticketService.issue(LIMIT_USER_ID, LIMIT_TENANT_ID, farmId);
                TicketGrant grant = ticketService.consume(
                        issued.ticket(), LIMIT_USER_ID, LIMIT_TENANT_ID, farmId,
                        issued.streamToken());
                SseEmitter emitter = signalStreamHub.connect(
                        grant,
                        cursor,
                        null,
                        signalStreamHub.countUserFarmConnections(LIMIT_USER_ID, farmId));
                // Track the hub emitter like the stub's own ones so teardown
                // drains it: a hub emitter still open at container shutdown
                // expires through AsyncRequestTimeoutException and the generic
                // 500 handler would log ERROR for it (issue #61 quietness).
                live.add(emitter);
                return emitter;
            }
            SseEmitter emitter = new SseEmitter(0L);
            emitter.send(SseEmitter.event().comment("connected"));
            live.add(emitter);
            heartbeatExecutor.scheduleAtFixedRate(() -> {
                if (!live.contains(emitter)) {
                    return;
                }
                try {
                    emitter.send(SseEmitter.event().comment("heartbeat"));
                } catch (Exception sendFailed) {
                    // Same shape as SignalStreamHub: remove first, then complete with error.
                    live.remove(emitter);
                    closedConnections.incrementAndGet();
                    try {
                        emitter.completeWithError(new IOException("heartbeat failed"));
                    } catch (Exception ignored) {
                        // the async request may already be in an error state
                    }
                }
            }, heartbeatMs, heartbeatMs, TimeUnit.MILLISECONDS);
            return emitter;
        }
    }
}
