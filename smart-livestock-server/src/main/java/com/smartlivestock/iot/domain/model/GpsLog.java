package com.smartlivestock.iot.domain.model;

import com.smartlivestock.shared.domain.Entity;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * GpsLog entity representing a single GPS position record from a device.
 * <p>
 * Simple value object / entity for GPS telemetry data.
 */
public class GpsLog extends Entity {

    private Long deviceId;
    private BigDecimal latitude;
    private BigDecimal longitude;
    private BigDecimal accuracy;
    // GNSS quality indicators (#141 P0): null when the firmware (or the
    // platform decodeData) did not provide them.
    private BigDecimal hdop;
    private Integer satelliteCount;
    private Instant recordedAt;
    private TelemetrySource source;

    public GpsLog() {
    }

    public GpsLog(Long deviceId, BigDecimal latitude, BigDecimal longitude,
                  BigDecimal accuracy, Instant recordedAt) {
        this(deviceId, latitude, longitude, accuracy, recordedAt, TelemetrySource.AGENTIC_PLATFORM);
    }

    public GpsLog(Long deviceId, BigDecimal latitude, BigDecimal longitude,
                  BigDecimal accuracy, Instant recordedAt, TelemetrySource source) {
        this(deviceId, latitude, longitude, accuracy, null, null, recordedAt, source);
    }

    public GpsLog(Long deviceId, BigDecimal latitude, BigDecimal longitude,
                  BigDecimal accuracy, BigDecimal hdop, Integer satelliteCount,
                  Instant recordedAt, TelemetrySource source) {
        this.deviceId = deviceId;
        this.latitude = latitude;
        this.longitude = longitude;
        this.accuracy = accuracy;
        this.hdop = hdop;
        this.satelliteCount = satelliteCount;
        this.recordedAt = recordedAt;
        this.source = source;
    }

    // --- Getters and Setters ---

    public Long getDeviceId() { return deviceId; }
    public void setDeviceId(Long deviceId) { this.deviceId = deviceId; }

    public BigDecimal getLatitude() { return latitude; }
    public void setLatitude(BigDecimal latitude) { this.latitude = latitude; }

    public BigDecimal getLongitude() { return longitude; }
    public void setLongitude(BigDecimal longitude) { this.longitude = longitude; }

    public BigDecimal getAccuracy() { return accuracy; }
    public void setAccuracy(BigDecimal accuracy) { this.accuracy = accuracy; }

    public BigDecimal getHdop() { return hdop; }
    public void setHdop(BigDecimal hdop) { this.hdop = hdop; }

    public Integer getSatelliteCount() { return satelliteCount; }
    public void setSatelliteCount(Integer satelliteCount) { this.satelliteCount = satelliteCount; }

    public Instant getRecordedAt() { return recordedAt; }
    public void setRecordedAt(Instant recordedAt) { this.recordedAt = recordedAt; }

    public TelemetrySource getSource() { return source; }
    public void setSource(TelemetrySource source) { this.source = source; }
}
