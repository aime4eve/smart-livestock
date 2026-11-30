package com.smartlivestock.ranch.domain.service;

import com.smartlivestock.ranch.domain.model.FenceValidationEvent;
import com.smartlivestock.ranch.domain.model.FenceValidationSession;
import com.smartlivestock.ranch.domain.model.L3Verdict;
import com.smartlivestock.ranch.domain.repository.FenceValidationEventRepository;
import com.smartlivestock.ranch.domain.repository.FenceValidationSessionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Timeout judging for controlled events (spec §6.4).
 *
 * <p>Expired PENDING events are marked MISS with a conditional update, so an
 * alert that pairs while the scanner is running always wins. Before giving
 * up on an event the sweeper asks {@link StructuralMissDetector} whether the
 * animal was inside another active fence; those misses are attributed to
 * {@link L3Verdict#STRUCTURAL_MISS} and excluded from the algorithm recall
 * denominator (spec §6.5).</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FenceValidationTimeoutSweeper {

    /** Spec §9: one scanner round marks at most 200 events. */
    public static final int MAX_PER_ROUND = 200;

    private final FenceValidationEventRepository eventRepository;
    private final FenceValidationSessionRepository sessionRepository;
    private final StructuralMissDetector structuralMissDetector;

    /**
     * One scheduled round over RUNNING sessions.
     *
     * @return number of events actually flipped to MISS
     */
    @Transactional
    public int sweep(int limit) {
        int capped = Math.min(Math.max(limit, 1), MAX_PER_ROUND);
        List<FenceValidationEvent> expired = eventRepository.findTimedOutPending(Instant.now(), capped);
        return markMisses(expired);
    }

    /**
     * Session-scoped forced sweep, invoked before RUNNING -> NATURAL and
     * before aborting so no PENDING event survives a status transition.
     *
     * @return number of events actually flipped to MISS
     */
    @Transactional
    public int sweepSession(Long sessionId) {
        if (sessionId == null) {
            return 0;
        }
        List<FenceValidationEvent> expired =
                eventRepository.findTimedOutPendingBySession(sessionId, Instant.now());
        return markMisses(expired);
    }

    private int markMisses(List<FenceValidationEvent> events) {
        if (events == null || events.isEmpty()) {
            return 0;
        }
        Map<Long, FenceValidationSession> sessions = new HashMap<>();
        int marked = 0;
        for (FenceValidationEvent event : events) {
            if (event == null || event.getId() == null) {
                continue;
            }
            FenceValidationSession session = sessions.computeIfAbsent(
                    event.getSessionId(), id -> sessionRepository.findById(id).orElse(null));
            if (session == null) {
                continue;
            }
            boolean structural = structuralMissDetector.isStructuralMiss(session, event);
            L3Verdict verdict = structural ? L3Verdict.STRUCTURAL_MISS : L3Verdict.NONE;
            int updated = eventRepository.markMissIfPending(event.getId(), verdict, null);
            if (updated > 0) {
                marked++;
                if (structural) {
                    log.debug("Event {} timed out inside another fence -> STRUCTURAL_MISS", event.getId());
                }
            }
        }
        return marked;
    }
}
