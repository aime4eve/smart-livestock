package com.smartlivestock.iot.domain.event;

import com.smartlivestock.shared.domain.DomainEvent;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Domain event fired when a GPS log is recorded.
 * <p>
 * The {@code source} carries the {@code TelemetrySource} name (e.g.
 * AGENTIC_PLATFORM, MANUAL_IMPORT). Consumers must treat a missing/null
 * source as AGENTIC_PLATFORM so in-flight messages published before this
 * field existed keep their original behavior.
 *
 * <p>{@code hdop} / {@code satelliteCount} (#141): per-frame GNSS quality
 * indicators. Null for legacy firmware and for in-flight messages published
 * before these fields existed — consumers must read null as unknown.
 */
public class GpsLogUpdatedEvent extends DomainEvent {

    private final Long deviceId;
    private final BigDecimal latitude;
    private final BigDecimal longitude;
    private final BigDecimal accuracy;
    private final Instant recordedAt;
    private final String source;
    private final BigDecimal hdop;
    private final Integer satelliteCount;

    /** Backward-compatible constructor: pre-accuracy events carry null. */
    public GpsLogUpdatedEvent(Long deviceId, BigDecimal latitude, BigDecimal longitude,
                              Instant recordedAt, String source) {
        this(deviceId, latitude, longitude, null, recordedAt, source);
    }

    /** Backward-compatible constructor: pre-#141 events carry no GNSS quality. */
    public GpsLogUpdatedEvent(Long deviceId, BigDecimal latitude, BigDecimal longitude,
                              BigDecimal accuracy, Instant recordedAt, String source) {
        this(deviceId, latitude, longitude, accuracy, recordedAt, source, null, null);
    }

    public GpsLogUpdatedEvent(Long deviceId, BigDecimal latitude, BigDecimal longitude,
                              BigDecimal accuracy, Instant recordedAt, String source,
                              BigDecimal hdop, Integer satelliteCount) {
        this.deviceId = deviceId;
        this.latitude = latitude;
        this.longitude = longitude;
        this.accuracy = accuracy;
        this.recordedAt = recordedAt;
        this.source = source;
        this.hdop = hdop;
        this.satelliteCount = satelliteCount;
    }

    public Long getDeviceId() { return deviceId; }
    public BigDecimal getLatitude() { return latitude; }
    public BigDecimal getLongitude() { return longitude; }
    /** Metres, only when the upstream decoder supplied a calibrated value. */
    public BigDecimal getAccuracy() { return accuracy; }
    public Instant getRecordedAt() { return recordedAt; }
    public String getSource() { return source; }
    /** Frame GNSS quality (#141); null when the firmware did not report it. */
    public BigDecimal getHdop() { return hdop; }
    /** Frame GNSS quality (#141); null when the firmware did not report it. */
    public Integer getSatelliteCount() { return satelliteCount; }
}
