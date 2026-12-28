package com.smartlivestock.iot.infrastructure.persistence;

import com.smartlivestock.iot.domain.model.GpsLog;
import com.smartlivestock.iot.domain.model.TelemetrySource;
import com.smartlivestock.iot.domain.port.dto.GpsPointWithTelemetry;
import com.smartlivestock.iot.domain.repository.GpsLogRepository;
import com.smartlivestock.iot.infrastructure.persistence.entity.GpsLogJpaEntity;
import com.smartlivestock.iot.infrastructure.persistence.mapper.GpsLogMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

@Repository
@RequiredArgsConstructor
public class JpaGpsLogRepositoryImpl implements GpsLogRepository {

    private final SpringDataGpsLogRepository springDataRepo;

    @Override
    public com.smartlivestock.shared.domain.TelemetryPage<GpsLog> findPageByDeviceId(Long deviceId, int page, int pageSize) {
        var result = springDataRepo.findByDeviceId(deviceId,
                org.springframework.data.domain.PageRequest.of(Math.max(0, page - 1), pageSize));
        return new com.smartlivestock.shared.domain.TelemetryPage<>(
                result.getContent().stream().map(GpsLogMapper::toDomain).toList(),
                page, pageSize, result.getTotalElements());
    }


    @Override
    public GpsLog save(GpsLog gpsLog) {
        // Idempotent upsert on (device_id, recorded_at): re-syncs from the
        // agentic-platform no longer stack duplicate rows. Then re-read the
        // canonical row so callers keep getting back the persisted entity.
        springDataRepo.upsertByDeviceAndRecordedAt(
                gpsLog.getDeviceId(),
                gpsLog.getLatitude(),
                gpsLog.getLongitude(),
                gpsLog.getAccuracy(),
                gpsLog.getHdop(),
                gpsLog.getSatelliteCount(),
                gpsLog.getRecordedAt(),
                gpsLog.getSource() != null ? gpsLog.getSource().name()
                        : TelemetrySource.AGENTIC_PLATFORM.name());
        springDataRepo.flush();
        List<GpsLogJpaEntity> rows = springDataRepo.findByDeviceIdAndRecordedAtBetween(
                gpsLog.getDeviceId(), gpsLog.getRecordedAt(), gpsLog.getRecordedAt());
        return rows.isEmpty() ? gpsLog : GpsLogMapper.toDomain(rows.get(0));
    }

    @Override
    public List<GpsLog> findByDeviceId(Long deviceId) {
        return springDataRepo.findByDeviceId(deviceId).stream()
                .map(GpsLogMapper::toDomain)
                .toList();
    }

    @Override
    public List<GpsLog> findByDeviceIdAndRecordedAtBetween(Long deviceId, Instant from, Instant to) {
        return springDataRepo.findByDeviceIdAndRecordedAtBetween(deviceId, from, to).stream()
                .map(GpsLogMapper::toDomain)
                .toList();
    }

    @Override
    public long countByDeviceIdAndRecordedAtBetween(Long deviceId, Instant from, Instant to) {
        return springDataRepo.countByDeviceIdAndRecordedAtBetween(deviceId, from, to);
    }

    @Override
    public boolean existsCrossSourceNearDuplicate(Long deviceId, Instant from, Instant to,
            TelemetrySource source, BigDecimal latitude, BigDecimal longitude) {
        if (deviceId == null || from == null || to == null || source == null
                || latitude == null || longitude == null) {
            return false;
        }
        return springDataRepo.countCrossSourceNearDuplicates(
                deviceId, from, to, source.name(), latitude, longitude) > 0;
    }

    @Override
    public List<GpsLog> sampleByDeviceIdAndTimeRange(Long deviceId, Instant from, Instant to, long stride) {
        List<Long> ids = springDataRepo.sampleIdsByDeviceIdAndTimeRange(deviceId, from, to, stride);
        if (ids.isEmpty()) {
            return List.of();
        }
        return springDataRepo.findAllByIdInOrderByRecordedAt(ids).stream()
                .map(GpsLogMapper::toDomain)
                .toList();
    }

    @Override
    public List<GpsLog> findRecentByDeviceId(Long deviceId, int limit) {
        return springDataRepo.findRecentByDeviceId(deviceId, PageRequest.of(0, Math.max(1, limit)))
                .stream()
                .map(GpsLogMapper::toDomain)
                .toList();
    }

    @Override
    public List<GpsPointWithTelemetry> findByDeviceIdAndTimeRangeWithTelemetry(Long deviceId, Instant from, Instant to) {
        List<Object[]> rows = springDataRepo.findGpsWithTelemetryByDeviceIdAndTimeRange(deviceId, from, to);
        List<GpsPointWithTelemetry> result = new ArrayList<>(rows.size());
        for (Object[] row : rows) {
            result.add(new GpsPointWithTelemetry(
                    toBigDecimal(row[0]),
                    toBigDecimal(row[1]),
                    toBigDecimal(row[2]),
                    toInstant(row[3]),
                    row[4] != null ? ((Number) row[4]).intValue() : null,
                    toBigDecimal(row[5]),
                    row[6] != null ? row[6].toString() : null
            ));
        }
        return result;
    }

    @Override
    public java.util.Optional<Instant> findLastRecordedAtAtOrAfter(Long deviceId, Instant from) {
        return springDataRepo
                .findFirstByDeviceIdAndRecordedAtGreaterThanEqualOrderByRecordedAtDesc(deviceId, from)
                .map(GpsLogJpaEntity::getRecordedAt);
    }

    @Override
    public List<BigDecimal> findAccuraciesByDeviceIds(
            List<Long> deviceIds, Instant from, Instant to) {
        if (deviceIds == null || deviceIds.isEmpty()) {
            return List.of();
        }
        return springDataRepo.findAccuraciesByDeviceIds(deviceIds, from, to);
    }

    @Override
    public List<BigDecimal> findAccuraciesByDeviceIdsGnssOnly(
            List<Long> deviceIds, Instant from, Instant to) {
        if (deviceIds == null || deviceIds.isEmpty()) {
            return List.of();
        }
        return springDataRepo.findAccuraciesByDeviceIdsGnssOnly(deviceIds, from, to);
    }

    @Override
    public long countHdopFrames(Long deviceId, Instant from, Instant to) {
        return springDataRepo.countHdopFrames(deviceId, from, to);
    }

    @Override
    public List<GpsLog> findByDeviceIdAndRecordedAtBetweenInBox(Long deviceId, Instant from, Instant to,
            BigDecimal latMin, BigDecimal latMax, BigDecimal lngMin, BigDecimal lngMax) {
        return springDataRepo
                .findByDeviceIdAndRecordedAtBetweenInBox(deviceId, from, to, latMin, latMax, lngMin, lngMax)
                .stream()
                .map(GpsLogMapper::toDomain)
                .toList();
    }

    private static BigDecimal toBigDecimal(Object o) {
        if (o == null) return null;
        if (o instanceof BigDecimal bd) return bd;
        if (o instanceof Number n) return BigDecimal.valueOf(n.doubleValue());
        return new BigDecimal(o.toString());
    }

    private static Instant toInstant(Object o) {
        if (o == null) return null;
        if (o instanceof Instant inst) return inst;
        if (o instanceof java.sql.Timestamp ts) return ts.toInstant();
        if (o instanceof Date d) return d.toInstant();
        if (o instanceof java.time.OffsetDateTime odt) return odt.toInstant();
        throw new IllegalStateException("Cannot convert to Instant: " + o.getClass());
    }
}
