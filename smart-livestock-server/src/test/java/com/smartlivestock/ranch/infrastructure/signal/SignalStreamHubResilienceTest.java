package com.smartlivestock.ranch.infrastructure.signal;

import com.smartlivestock.ranch.application.signal.SignalCursorTooOldException;
import com.smartlivestock.ranch.application.signal.SignalRevisionService;
import com.smartlivestock.ranch.application.signal.SignalRevisionService.FarmSignalRevision;
import com.smartlivestock.ranch.application.signal.SignalRevisionService.MapCursor;
import com.smartlivestock.ranch.application.signal.SignalStreamNotification;
import com.smartlivestock.ranch.application.signal.SignalStreamTicketService;
import com.smartlivestock.ranch.application.signal.SignalStreamTicketService.TicketGrant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Queue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/**
 * Resilience tests for {@link SignalStreamHub}: a dead SSE connection (client
 * abandoned the stream, servlet async context already errored) must be removed
 * and closed without ever throwing out of broadcast/heartbeat/connect, and
 * without aborting the other connections or farms.
 */
@ExtendWith(MockitoExtension.class)
class SignalStreamHubResilienceTest {

    private static final Long USER_ID = 9L;
    private static final Long TENANT_ID = 7L;

    @Mock
    private SignalRevisionService revisionService;

    private SignalStreamTicketService ticketService;
    private final Queue<SseEmitter> emitters = new ArrayDeque<>();
    private SignalStreamHub hub;

    @BeforeEach
    void setUp() {
        ticketService = new SignalStreamTicketService(
                Clock.fixed(Instant.parse("2026-09-28T00:00:00Z"), ZoneOffset.UTC),
                Duration.ofSeconds(30),
                Duration.ofMinutes(10)
        );
        hub = new SignalStreamHub(revisionService, 5, emitters::poll);
    }

    @Test
    void broadcastRemovesDeadConnectionAndStillDeliversToHealthyOnes() {
        DeadEmitter dead = new DeadEmitter(2);
        RecordingEmitter healthy = new RecordingEmitter();
        emitters.add(dead);
        emitters.add(healthy);
        stubCursor(1L, 2L, 3L, 4L);

        hub.connect(grant(1L), "2:3:4", null, 0);
        hub.connect(grant(1L), "2:3:4", null, 0);
        assertThat(hub.countUserFarmConnections(USER_ID, 1L)).isEqualTo(2);
        // Each connect sent only the "connected" comment so far.
        assertThat(healthy.sendCount()).isEqualTo(1);

        // The dead emitter fails on this broadcast send; cleanup must not throw.
        hub.broadcast(new SignalStreamNotification(
                1L, List.of(), List.of(), 5L, 3L, 4L));

        assertThat(healthy.sendCount()).isEqualTo(2);
        assertThat(dead.sendCount()).isEqualTo(2);
        assertThat(hub.countUserFarmConnections(USER_ID, 1L)).isEqualTo(1);
        assertThat(hub.hasSubscribers(1L)).isTrue();
    }

    @Test
    void broadcastWithOnlyDeadConnectionDoesNotThrowAndNeverRetouchesIt() {
        // failFrom=2: the connect handshake succeeds, the first broadcast send dies.
        DeadEmitter dead = new DeadEmitter(2);
        emitters.add(dead);
        stubCursor(1L, 2L, 3L, 4L);

        hub.connect(grant(1L), "2:3:4", null, 0);
        assertThat(hub.countUserFarmConnections(USER_ID, 1L)).isEqualTo(1);

        hub.broadcast(new SignalStreamNotification(
                1L, List.of(), List.of(), 5L, 3L, 4L));
        int sendsAfterFirstBroadcast = dead.sendCount();

        hub.broadcast(new SignalStreamNotification(
                1L, List.of(), List.of(), 6L, 3L, 4L));

        // Second broadcast must not touch the removed dead emitter again.
        assertThat(dead.sendCount()).isEqualTo(sendsAfterFirstBroadcast);
        assertThat(hub.countUserFarmConnections(USER_ID, 1L)).isZero();
        assertThat(hub.hasSubscribers(1L)).isFalse();
    }

    @Test
    void heartbeatDeadConnectionDoesNotAbortOtherFarms() {
        DeadEmitter deadFarm1 = new DeadEmitter(2);
        RecordingEmitter healthyFarm2 = new RecordingEmitter();
        emitters.add(deadFarm1);
        emitters.add(healthyFarm2);
        stubCursor(1L, 2L, 3L, 4L);
        stubCursor(2L, 4L, 3L, 4L);

        hub.connect(grant(1L), "2:3:4", null, 0);
        hub.connect(grant(2L), "4:3:4", null, 0);

        // The dead farm-1 connection fails its heartbeat; farm 2 must still get its own.
        hub.sendHeartbeats();

        assertThat(healthyFarm2.sendCount()).isEqualTo(2);
        assertThat(deadFarm1.sendCount()).isEqualTo(2);
        assertThat(hub.countUserFarmConnections(USER_ID, 1L)).isZero();
        assertThat(hub.countUserFarmConnections(USER_ID, 2L)).isEqualTo(1);
    }

    @Test
    void connectWithFailingFirstSendReturnsEmitterWithoutThrowing() {
        DeadEmitter dead = new DeadEmitter(1);
        emitters.add(dead);
        stubCursor(1L, 2L, 3L, 4L);

        SseEmitter returned = hub.connect(grant(1L), "2:3:4", null, 0);

        assertThat(returned).isSameAs(dead);
        assertThat(hub.countUserFarmConnections(USER_ID, 1L)).isZero();
        assertThat(hub.hasSubscribers(1L)).isFalse();
        assertThat(dead.sendCount()).isEqualTo(1);
    }

    @Test
    void connectWithCursorTooOldOnDeadEmitterReturnsEmitterWithoutThrowing() {
        DeadEmitter dead = new DeadEmitter(1);
        emitters.add(dead);
        FarmSignalRevision revision = revision(1L, 2L, 3L, 4L);
        when(revisionService.ensureFarm(1L)).thenReturn(revision);
        when(revisionService.validateMapCursor(revision, "2:3:4"))
                .thenThrow(new SignalCursorTooOldException("cursor too old"));

        SseEmitter returned = hub.connect(grant(1L), "2:3:4", null, 0);

        // sendReconnect fell into its catch block; closing the dead emitter must not throw.
        assertThat(returned).isSameAs(dead);
        assertThat(hub.countUserFarmConnections(USER_ID, 1L)).isZero();
        assertThat(dead.sendCount()).isEqualTo(1);
    }

    @Test
    void replacingBrokenStreamConnectionCompletesOldEmitterQuietly() {
        RecordingEmitter brokenOnComplete = new RecordingEmitter(true);
        RecordingEmitter replacement = new RecordingEmitter();
        emitters.add(brokenOnComplete);
        emitters.add(replacement);
        stubCursor(1L, 2L, 3L, 4L);

        TicketGrant grant = grant(1L);
        hub.connect(grant, "2:3:4", null, 0);
        TicketGrant reconnectGrant =
                ticketService.reconnect(grant.streamToken(), USER_ID, TENANT_ID, 1L);

        // Same stream token: connect replaces the old connection, whose emitter
        // rejects complete() (async request already errored) - must not throw.
        SseEmitter returned = hub.connect(reconnectGrant, "2:3:4", null, 0);

        assertThat(returned).isSameAs(replacement);
        assertThat(hub.countUserFarmConnections(USER_ID, 1L)).isEqualTo(1);
        assertThat(brokenOnComplete.sendCount()).isEqualTo(1);
        assertThat(replacement.sendCount()).isEqualTo(1);
    }

    private TicketGrant grant(Long farmId) {
        TicketGrant issued = ticketService.issue(USER_ID, TENANT_ID, farmId);
        return ticketService.consume(
                issued.ticket(), USER_ID, TENANT_ID, farmId, issued.streamToken());
    }

    private void stubCursor(Long farmId, long status, long position, long fence) {
        FarmSignalRevision revision = revision(farmId, status, position, fence);
        when(revisionService.ensureFarm(farmId)).thenReturn(revision);
        when(revisionService.validateMapCursor(revision, cursorString(status, position, fence)))
                .thenReturn(new MapCursor(status, position, fence));
    }

    private FarmSignalRevision revision(Long farmId, long status, long position, long fence) {
        return new FarmSignalRevision(
                farmId, status, position, fence, Instant.parse("2026-09-28T00:00:00Z"));
    }

    private String cursorString(long status, long position, long fence) {
        return status + ":" + position + ":" + fence;
    }

    /**
     * Send always behaves like a broken client pipe from the given send number on
     * (1-based); container lifecycle calls throw because the async request has
     * already errored - this is what the real servlet container does.
     */
    private static final class DeadEmitter extends SseEmitter {

        private final int failFrom;
        private int sends;

        DeadEmitter(int failFrom) {
            super(0L);
            this.failFrom = failFrom;
        }

        @Override
        public void send(SseEventBuilder builder) throws IOException {
            sends++;
            if (sends >= failFrom) {
                throw new IOException("broken pipe");
            }
        }

        @Override
        public void completeWithError(Throwable ex) {
            throw new IllegalStateException("AsyncContext already errored");
        }

        int sendCount() {
            return sends;
        }
    }

    /**
     * Records send attempts without buffering anything, optionally simulating a
     * container that rejects completion of an already-errored async request.
     */
    private static final class RecordingEmitter extends SseEmitter {

        private final boolean throwOnComplete;
        private int sends;

        RecordingEmitter() {
            this(false);
        }

        RecordingEmitter(boolean throwOnComplete) {
            super(0L);
            this.throwOnComplete = throwOnComplete;
        }

        @Override
        public void send(SseEventBuilder builder) throws IOException {
            sends++;
        }

        @Override
        public void complete() {
            if (throwOnComplete) {
                throw new IllegalStateException("AsyncContext already errored");
            }
        }

        int sendCount() {
            return sends;
        }
    }
}
