package com.smartlivestock.iot.infrastructure.persistence;

import com.smartlivestock.iot.infrastructure.persistence.entity.GpsLogJpaEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface SpringDataGpsLogRepository extends JpaRepository<GpsLogJpaEntity, Long> {
    /**
     * Idempotent upsert guarded by the unique (device_id, recorded_at) index.
     * Re-syncs from the agentic-platform re-ingest the same frame; this collapses
     * it to a single row instead of stacking duplicates.
     */
    @Modifying
    @Query(value = """
           INSERT INTO gps_logs (device_id, latitude, longitude, accuracy, hdop, satellite_count,
                                 recorded_at, source, created_at)
           VALUES (:deviceId, :latitude, :longitude, :accuracy, :hdop, :satelliteCount,
                   :recordedAt, :source, NOW())
           ON CONFLICT (device_id, recorded_at) DO UPDATE
           SET latitude = EXCLUDED.latitude,
               longitude = EXCLUDED.longitude,
               accuracy = EXCLUDED.accuracy,
               hdop = EXCLUDED.hdop,
               satellite_count = EXCLUDED.satellite_count,
               source = EXCLUDED.source
           """, nativeQuery = true)
    void upsertByDeviceAndRecordedAt(@Param("deviceId") Long deviceId,
                                     @Param("latitude") BigDecimal latitude,
                                     @Param("longitude") BigDecimal longitude,
                                     @Param("accuracy") BigDecimal accuracy,
                                     @Param("hdop") BigDecimal hdop,
                                     @Param("satelliteCount") Integer satelliteCount,
                                     @Param("recordedAt") Instant recordedAt,
                                     @Param("source") String source);

    @Query("SELECT g FROM GpsLogJpaEntity g WHERE g.deviceId = :deviceId AND (g.latitude <> 0 OR g.longitude <> 0) ORDER BY g.recordedAt DESC")
    List<GpsLogJpaEntity> findByDeviceId(@Param("deviceId") Long deviceId);

    @Query("SELECT COUNT(g) FROM GpsLogJpaEntity g WHERE g.deviceId = :deviceId AND (g.recordedAt BETWEEN :startTime AND :endTime) AND (g.latitude <> 0 OR g.longitude <> 0)")
    long countByDeviceIdAndRecordedAtBetween(@Param("deviceId") Long deviceId, @Param("startTime") Instant startTime, @Param("endTime") Instant endTime);

    /**
     * T2: same device, ±2 s window, OTHER source among the two dual-track
     * writers (THINGSBOARD/AGENTIC_PLATFORM), exact same coordinates.
     * MANUAL_IMPORT/DATAGEN rows neither match nor suppress.
     */
    @Query("""
           SELECT COUNT(g) FROM GpsLogJpaEntity g
           WHERE g.deviceId = :deviceId
             AND g.recordedAt BETWEEN :from AND :to
             AND g.source IN ('THINGSBOARD', 'AGENTIC_PLATFORM')
             AND g.source <> :source
             AND g.latitude = :latitude
             AND g.longitude = :longitude
           """)
    long countCrossSourceNearDuplicates(@Param("deviceId") Long deviceId,
                                        @Param("from") Instant from,
                                        @Param("to") Instant to,
                                        @Param("source") String source,
                                        @Param("latitude") BigDecimal latitude,
                                        @Param("longitude") BigDecimal longitude);

    @Query("SELECT g FROM GpsLogJpaEntity g WHERE g.deviceId = :deviceId AND (g.recordedAt BETWEEN :startTime AND :endTime) AND (g.latitude <> 0 OR g.longitude <> 0) ORDER BY g.recordedAt DESC")
    List<GpsLogJpaEntity> findByDeviceIdAndRecordedAtBetween(@Param("deviceId") Long deviceId, @Param("startTime") Instant startTime, @Param("endTime") Instant endTime);

    // GitLab issue #29: stride sampling must keep the first (rn = 1) and the
    // last (rn = total) fix of the window — the old MOD(rn, stride) dropped
    // rn = 1 whenever stride > 1 and kept the last fix only when total was a
    // multiple of stride, so sampled trajectories lost their endpoints.
    @Query(value = """
           SELECT id FROM (
               SELECT id, ROW_NUMBER() OVER (ORDER BY recorded_at ASC) AS rn,
                      COUNT(*) OVER () AS total
               FROM gps_logs
               WHERE device_id = :deviceId
                 AND recorded_at BETWEEN :startTime AND :endTime
                 AND (latitude <> 0 OR longitude <> 0)
           ) numbered
           WHERE MOD(rn - 1, :stride) = 0 OR rn = total
           """, nativeQuery = true)
    List<Long> sampleIdsByDeviceIdAndTimeRange(@Param("deviceId") Long deviceId,
                                               @Param("startTime") Instant startTime,
                                               @Param("endTime") Instant endTime,
                                               @Param("stride") long stride);

    @Query("SELECT g FROM GpsLogJpaEntity g WHERE g.id IN :ids ORDER BY g.recordedAt ASC")
    List<GpsLogJpaEntity> findAllByIdInOrderByRecordedAt(@Param("ids") List<Long> ids);

    // GitLab issue #122: window-less trajectory requests take the newest fixes
    // (idx_gps_logs_device_time backward scan) instead of the oldest page of
    // the device's whole history. The page only carries the limit.
    @Query("SELECT g FROM GpsLogJpaEntity g WHERE g.deviceId = :deviceId AND (g.latitude <> 0 OR g.longitude <> 0) ORDER BY g.recordedAt DESC")
    List<GpsLogJpaEntity> findRecentByDeviceId(@Param("deviceId") Long deviceId, Pageable pageable);

    Optional<GpsLogJpaEntity> findFirstByDeviceIdAndRecordedAtGreaterThanEqualOrderByRecordedAtDesc(
            Long deviceId, Instant recordedAt);

  @Query(value = """
         SELECT gl.latitude, gl.longitude, gl.accuracy, gl.recorded_at,
                dtl.step_number, dtl.motion_intensity, dtl.activity_class
        FROM (
             -- DISTINCT ON collapses any duplicate (device_id, recorded_at) frames
             -- in gps_logs (a re-sync can stack thousands of copies of one frame
             -- before the unique index existed). Keeps exactly one row per frame.
             SELECT DISTINCT ON (device_id, recorded_at)
                    device_id, latitude, longitude, accuracy, recorded_at
             FROM gps_logs
             WHERE device_id = :deviceId
               AND recorded_at BETWEEN :startTime AND :endTime
               AND latitude <> 0 AND longitude <> 0
             ORDER BY device_id, recorded_at, id
        ) gl
          LEFT JOIN (
              -- DISTINCT ON collapses exact-duplicate telemetry rows that would
              -- otherwise explode this join (a single duplicate report_time can
              -- multiply gps_logs rows thousands-fold). Same report_time for a
              -- device always carries identical payload, so this loses nothing.
              SELECT DISTINCT ON (device_id, report_time)
                    device_id, report_time, step_number, motion_intensity, activity_class
             FROM device_telemetry_logs
             WHERE device_id = :deviceId
               AND report_time BETWEEN :startTime AND :endTime
             ORDER BY device_id, report_time, id
         ) dtl
           ON dtl.report_time = gl.recorded_at
        ORDER BY gl.recorded_at
         """, nativeQuery = true)
  List<Object[]> findGpsWithTelemetryByDeviceIdAndTimeRange(
          @Param("deviceId") Long deviceId,
          @Param("startTime") Instant startTime,
          @Param("endTime") Instant endTime);

    /** Paged read for full-farm data export (NIX-325); keeps memory bounded. */
    Page<GpsLogJpaEntity> findByDeviceId(Long deviceId, Pageable pageable);

    @Query("SELECT g.accuracy FROM GpsLogJpaEntity g "
            + "WHERE g.deviceId IN :deviceIds "
            + "AND g.recordedAt BETWEEN :from AND :to "
            + "AND g.accuracy IS NOT NULL")
    List<BigDecimal> findAccuraciesByDeviceIds(
            @Param("deviceIds") List<Long> deviceIds,
            @Param("from") Instant from,
            @Param("to") Instant to);

    /**
     * GNSS-only flavor of {@link #findAccuraciesByDeviceIds} (lifecycle spec
     * §2.4, plan Task 11): hdop presence gate so a GNSS-tier device's P6
     * sample cannot be polluted by old-link frames claiming accuracies they
     * never deliver (512@{@code 0fb98e}: claimed 15–37 m, scattered 89–184 m).
     * The accuracy projection carries no hdop, so the gate must live in the
     * query — the unfiltered method stays byte-for-byte the pre-Task-11 one.
     */
    @Query("SELECT g.accuracy FROM GpsLogJpaEntity g "
            + "WHERE g.deviceId IN :deviceIds "
            + "AND g.recordedAt BETWEEN :from AND :to "
            + "AND g.accuracy IS NOT NULL "
            + "AND g.hdop IS NOT NULL")
    List<BigDecimal> findAccuraciesByDeviceIdsGnssOnly(
            @Param("deviceIds") List<Long> deviceIds,
            @Param("from") Instant from,
            @Param("to") Instant to);

    /**
     * Positive GNSS-link evidence counter (lifecycle spec §2.4, plan Task
     * 11): gps_logs frames with hdop present inside the BETWEEN window —
     * the exact window shape of {@code findByDeviceIdAndRecordedAtBetween}
     * and the accuracy query above. Presence only; feeds the device-tier
     * verdict ({@code GnssLinkTierService}), never a numeric HDOP gate.
     */
    @Query("SELECT COUNT(g) FROM GpsLogJpaEntity g "
            + "WHERE g.deviceId = :deviceId "
            + "AND g.recordedAt BETWEEN :from AND :to "
            + "AND g.hdop IS NOT NULL")
    long countHdopFrames(
            @Param("deviceId") Long deviceId,
            @Param("from") Instant from,
            @Param("to") Instant to);

    /**
     * Issue #140 location-evidence prefilter: fixes of one device inside the
     * [from, to] closed window and the lat/lng box, MANUAL_IMPORT excluded —
     * its frames never move the animal's trusted position. Null coordinates
     * fall out of BETWEEN naturally; (0, 0) no-fix frames are dropped with
     * the same clause as the sibling queries above.
     */
    @Query("SELECT g FROM GpsLogJpaEntity g "
            + "WHERE g.deviceId = :deviceId "
            + "AND g.recordedAt BETWEEN :from AND :to "
            + "AND g.source <> 'MANUAL_IMPORT' "
            + "AND g.latitude BETWEEN :latMin AND :latMax "
            + "AND g.longitude BETWEEN :lngMin AND :lngMax "
            + "AND (g.latitude <> 0 OR g.longitude <> 0) "
            + "ORDER BY g.recordedAt ASC")
    List<GpsLogJpaEntity> findByDeviceIdAndRecordedAtBetweenInBox(
            @Param("deviceId") Long deviceId,
            @Param("from") Instant from,
            @Param("to") Instant to,
            @Param("latMin") BigDecimal latMin,
            @Param("latMax") BigDecimal latMax,
            @Param("lngMin") BigDecimal lngMin,
            @Param("lngMax") BigDecimal lngMax);
}
