package com.smartlivestock.iot.application;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartlivestock.iot.domain.model.DeviceType;
import com.smartlivestock.iot.domain.service.DecodedTrackerFrame;
import com.smartlivestock.iot.domain.service.RumenPayloadDecoder;
import com.smartlivestock.iot.domain.service.TrackerPayloadDecoder;
import com.smartlivestock.iot.infrastructure.client.agenticplatform.dto.ReportRecordPageResp;
import com.smartlivestock.iot.infrastructure.client.agenticplatform.util.AccelerometerConverter;
import lombok.extern.slf4j.Slf4j;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;

/**
 * Parses agentic-middle-platform decodeData (nested JSON string) into a standard readings Map.
 * Also reads top-level report-record fields (rssi, snr, reportGateway).
 */
@Slf4j
public class AgenticPlatformReportData {

    private static final ObjectMapper objectMapper = new ObjectMapper();
    private static final DateTimeFormatter[] TIME_FORMATS = {
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss"),
            DateTimeFormatter.ofPattern("MM/dd/yyyy HH:mm:ss"),
            DateTimeFormatter.ISO_INSTANT
    };

    /**
     * Parse reportTime string from platform into Instant.
     * <p>
     * The platform reportTime has no timezone designator. We use the raw time
     * value as-is (format only, no timezone conversion) so the entire system
     * shares one consistent time basis with the platform.
     */
    public static Instant parseReportTime(String reportTime) {
        if (reportTime == null || reportTime.isBlank()) return Instant.now();
        for (DateTimeFormatter fmt : TIME_FORMATS) {
            try {
                if (fmt == DateTimeFormatter.ISO_INSTANT) {
                    return Instant.parse(reportTime);
                }
                LocalDateTime ldt = LocalDateTime.parse(reportTime, fmt);
                return ldt.toInstant(ZoneOffset.UTC);
            } catch (Exception ignored) {}
        }
        log.warn("Could not parse reportTime: {}", reportTime);
        return Instant.now();
    }

    /**
     * Convert a single report record into a standard readings Map (spec §6.2 keys).
     * Reads both top-level fields and nested decodeData.properties.properties.
     */
    public static Map<String, Object> toReadings(ReportRecordPageResp.ReportRecord record) {
        return toReadings(record, DeviceType.TRACKER);
    }

    /**
     * Convert a report record into standard readings for the reporting device type.
     * Capsule frames are decoded from raw hexData because blade currently has no
     * rumen-specific decodeData mapping.
     */
    public static Map<String, Object> toReadings(
            ReportRecordPageResp.ReportRecord record, DeviceType deviceType) {
        Map<String, Object> readings = new HashMap<>();

        if (deviceType == DeviceType.CAPSULE && record.getHexData() != null) {
            RumenPayloadDecoder.decode(parseHex(record.getHexData()))
                    .ifPresent(frame -> readings.putAll(frame.toReadings()));
        }

        // Top-level fields
        if (record.getRssi() != null) readings.put("rssi", record.getRssi());
        if (record.getSnr() != null) readings.put("snr", record.getSnr());
        if (record.getReportGateway() != null) readings.put("gatewayId", record.getReportGateway());

        // Parse decodeData
        if (record.getDecodeData() != null && !record.getDecodeData().isBlank()) {
            try {
                JsonNode root = objectMapper.readTree(record.getDecodeData());
                JsonNode props = root.path("properties").path("properties");

                putIfPresent(readings, props, "battery");
                putIfPresent(readings, props, "latitude");
                putIfPresent(readings, props, "longitude");
                putIfPresent(readings, props, "stepNumber");
                putIfPresent(readings, props, "workMode");
                putIfPresent(readings, props, "antiDisassemblyStatus");
                putAccuracyIfPlausible(readings, props, "accuracy");
                putAccuracyIfPlausible(readings, props, "gpsAccuracy");
                putHdopIfPlausible(readings, props);
                putSatelliteCountIfPlausible(readings, props);

                // Accelerometer raw values
                Integer accelX = getNullableInt(props, "xAxisDirectionAccelerationValue");
                Integer accelY = getNullableInt(props, "yAxisDirectionAccelerationValue");
                Integer accelZ = getNullableInt(props, "zAxisDirectionAccelerationValue");
                if (accelX != null) readings.put("accelXRaw", accelX);
                if (accelY != null) readings.put("accelYRaw", accelY);
                if (accelZ != null) readings.put("accelZRaw", accelZ);
            } catch (Exception e) {
                log.warn("Failed to parse decodeData for record {}: {}", record.getId(), e.getMessage());
            }
        }

        // Tracker hex fallback: the platform's decoder may lag the firmware
        // (SW7 adds 0x63 accuracy). Decode the raw frame ourselves and fill
        // only the fields the decoded properties did not provide.
        if (deviceType == DeviceType.TRACKER && record.getHexData() != null
                && !record.getHexData().isBlank()) {
            TrackerPayloadDecoder.decode(parseHex(record.getHexData()))
                    .map(DecodedTrackerFrame::toReadings)
                    .ifPresent(hexReadings -> hexReadings.forEach(readings::putIfAbsent));
        }

        // Firmware SW7 sends 0x63. Blade decodes it as accuracy = raw / 10
        // (confirmed on 200 consecutive 319 records). Keep Blade's metres
        // when they agree with that scale; drop an unscaled value such as
        // raw 290 exposed as 290; fill from raw only when Blade omitted it.
        Object rawValue = readings.get("accuracyRaw");
        if (rawValue instanceof Number rawNumber) {
            int raw = rawNumber.intValue();
            BigDecimal expected = raw > 0
                    ? BigDecimal.valueOf(raw, 1) : null;
            Object decodedValue = readings.get("accuracy");
            BigDecimal decoded = decodedValue instanceof BigDecimal bd ? bd
                    : decodedValue instanceof Number n ? BigDecimal.valueOf(n.doubleValue()) : null;
            if (raw <= 0) {
                // No usable raw value: keep whatever Blade supplied.
            } else if (decoded == null) {
                readings.put("accuracy", expected);
            } else if (decoded.subtract(expected).abs()
                    .compareTo(BigDecimal.valueOf(0.5)) > 0) {
                readings.remove("accuracy");
            }
        }

        return readings;
    }

    private static byte[] parseHex(String value) {
        String clean = value.replace(" ", "").replace("\n", "");
        if (clean.length() % 2 != 0) {
            return new byte[0];
        }
        try {
            byte[] bytes = new byte[clean.length() / 2];
            for (int i = 0; i < bytes.length; i++) {
                bytes[i] = (byte) Integer.parseInt(clean.substring(i * 2, i * 2 + 2), 16);
            }
            return bytes;
        } catch (NumberFormatException e) {
            return new byte[0];
        }
    }

    /**
     * Apply LIS3DH accelerometer conversion (方案 B: data-entry boundary).
     * Converts raw uint16 values to g values + derived metrics, adds them to the readings Map.
     */
    public static void applyAccelerometerConversion(Map<String, Object> readings) {
        Integer axRaw = getInteger(readings, "accelXRaw");
        Integer ayRaw = getInteger(readings, "accelYRaw");
        Integer azRaw = getInteger(readings, "accelZRaw");
        if (axRaw == null || ayRaw == null || azRaw == null) return;

        double axG = AccelerometerConverter.toG(axRaw);
        double ayG = AccelerometerConverter.toG(ayRaw);
        double azG = AccelerometerConverter.toG(azRaw);
        double magG = AccelerometerConverter.magnitudeG(axRaw, ayRaw, azRaw);

        readings.put("accelXG", axG);
        readings.put("accelYG", ayG);
        readings.put("accelZG", azG);
        readings.put("accelMagnitudeG", magG);
        readings.put("motionIntensity", AccelerometerConverter.motionIntensity(axRaw, ayRaw, azRaw));
        readings.put("activityClass", AccelerometerConverter.classifyActivity(magG));
        readings.put("rollDegrees", AccelerometerConverter.rollDegrees(axRaw, ayRaw, azRaw));
        readings.put("pitchDegrees", AccelerometerConverter.pitchDegrees(axRaw, ayRaw, azRaw));
    }

    // --- Helpers ---

    private static void putIfPresent(Map<String, Object> readings, JsonNode props, String key) {
        JsonNode node = props.path(key);
        if (!node.isMissingNode() && !node.isNull()) {
            if (key.equals("latitude") || key.equals("longitude")) {
                readings.put(key, node.decimalValue());
            } else {
                readings.put(key, node.asInt());
            }
        }
    }

    /**
     * Metres-valued accuracy only. A raw 0x63 value such as 515 must not be
     * mistaken for 515 m, so implausible magnitudes are dropped instead of
     * poisoning gps_logs.accuracy.
     */
    private static void putAccuracyIfPlausible(Map<String, Object> readings, JsonNode props,
                                               String propertyKey) {
        if (readings.containsKey("accuracy")) return;
        JsonNode node = props.path(propertyKey);
        if (node.isMissingNode() || node.isNull() || !node.isNumber()) {
            return;
        }
        BigDecimal value = node.decimalValue();
        if (value.signum() > 0 && value.compareTo(BigDecimal.valueOf(500)) <= 0) {
            readings.put("accuracy", value);
        }
    }

    /**
     * Dimensionless HDOP from decodeData ({@code hdop}, camelCase on new
     * firmware). No unit-scale trap like accuracy's raw 0x63 counter, but an
     * implausible magnitude means the platform mapped a non-HDOP property
     * into the key — drop it instead of poisoning gps_logs.hdop (#141 P0).
     */
    private static void putHdopIfPlausible(Map<String, Object> readings, JsonNode props) {
        if (readings.containsKey("hdop")) return;
        JsonNode node = props.path("hdop");
        if (node.isMissingNode() || node.isNull() || !node.isNumber()) {
            return;
        }
        BigDecimal value = node.decimalValue();
        if (value.signum() > 0 && value.compareTo(BigDecimal.valueOf(50)) < 0) {
            readings.put("hdop", value);
        } else {
            log.debug("Dropped implausible hdop {} (expected 0 < hdop < 50)", value);
        }
    }

    /**
     * Satellite count from decodeData ({@code satelliteNum}) mapped to the
     * standard readings key {@code satelliteCount} (#141 P0). A fix cannot
     * plausibly carry more than 60 satellites; zero means no fix.
     */
    private static void putSatelliteCountIfPlausible(Map<String, Object> readings, JsonNode props) {
        if (readings.containsKey("satelliteCount")) return;
        JsonNode node = props.path("satelliteNum");
        if (node.isMissingNode() || node.isNull() || !node.isNumber()) {
            return;
        }
        int value = node.asInt();
        if (value > 0 && value < 60) {
            readings.put("satelliteCount", value);
        } else {
            log.debug("Dropped implausible satelliteNum {} (expected 0 < satelliteNum < 60)", value);
        }
    }

    private static Integer getNullableInt(JsonNode props, String key) {
        JsonNode node = props.path(key);
        if (node.isMissingNode() || node.isNull()) return null;
        return node.asInt();
    }

    private static Integer getInteger(Map<String, Object> readings, String key) {
        Object val = readings.get(key);
        if (val == null) return null;
        if (val instanceof Integer i) return i;
        if (val instanceof Number n) return n.intValue();
        return Integer.parseInt(val.toString());
    }
}
