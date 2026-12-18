package com.smartlivestock.iot.application;

import com.smartlivestock.iot.domain.model.DeviceType;
import com.smartlivestock.iot.infrastructure.client.agenticplatform.dto.ReportRecordPageResp;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class AgenticPlatformReportDataTest {

    @Test
    void toReadings_capsule_decodesRawRumenTlvFrameAndMergesMetadata() {
        ReportRecordPageResp.ReportRecord record = new ReportRecordPageResp.ReportRecord();
        record.setHexData(
                "68 6B 74 00 32 01 10 07 4D 00 8B 0B DA 49 00 00 3F 10 4A DE 4B 02 4C 40 86 00 F0");
        record.setRssi(-89);

        Map<String, Object> readings = AgenticPlatformReportData.toReadings(record, DeviceType.CAPSULE);

        assertEquals(3034, readings.get("batteryVoltage"));
        assertEquals(89, readings.get("battery"));
        assertEquals(16144L, readings.get("gastricMotility"));
        assertEquals(-89, readings.get("rssi"));
    }

    @Test
    void toReadings_trackerWithHexOnly_fillsAccuracyRawFromFirmwareFrame() {
        ReportRecordPageResp.ReportRecord record = new ReportRecordPageResp.ReportRecord();
        record.setHexData(
                "68 6B 74 00 B8 01 04 07 03 63 10 01 AF 06 0F 11 06 B9 FA 2B 15 00 00 "
                        + "0B FF 67 0C FF 67 0D 00 99 39 00 00 00 00 00 00 00 00 00 00 00 00 00 00 0A 63 02 03");

        Map<String, Object> readings = AgenticPlatformReportData.toReadings(record, DeviceType.TRACKER);

        assertEquals(new BigDecimal("28.247567"), readings.get("latitude"));
        assertEquals(new BigDecimal("112.851499"), readings.get("longitude"));
        assertEquals(0, readings.get("stepCount"));
        assertEquals(515, readings.get("accuracyRaw"));
        // Raw 0x63 is 0.1 m: 515 -> 51.5 m.
        assertEquals(new BigDecimal("51.5"), readings.get("accuracy"));
    }

    @Test
    void toReadings_trackerWithDecodedAccuracy_keepsMetresValue() {
        ReportRecordPageResp.ReportRecord record = new ReportRecordPageResp.ReportRecord();
        record.setDecodeData("""
                {"properties":{"properties":{"latitude":28.247567,"longitude":112.851499,"accuracy":5.5}}}
                """);

        Map<String, Object> readings = AgenticPlatformReportData.toReadings(record, DeviceType.TRACKER);

        assertEquals(new BigDecimal("5.5"), readings.get("accuracy"));
    }

    @Test
    void toReadings_bladeAccuracyMatchingRawScale_isKept() {
        ReportRecordPageResp.ReportRecord record = new ReportRecordPageResp.ReportRecord();
        record.setDecodeData("""
                {"properties":{"properties":{"latitude":28.255477,"longitude":112.899988,"accuracy":9.4}}}
                """);
        record.setHexData(
                "68 6B 74 00 3E 01 04 07 03 63 10 01 AF 24 F5 11 06 BA B7 94 15 00 00 "
                        + "0B FF 9A 0C FF 67 0D FF 9A 39 00 00 00 00 00 00 00 00 00 00 00 00 00 00 0A 63 00 5E");

        Map<String, Object> readings = AgenticPlatformReportData.toReadings(record, DeviceType.TRACKER);

        assertEquals(94, readings.get("accuracyRaw"));
        assertEquals(new BigDecimal("9.4"), readings.get("accuracy"));
    }

    @Test
    void toReadings_decodeDataAccuracyIsDroppedWhenHexCarriesZeroX63() {
        ReportRecordPageResp.ReportRecord record = new ReportRecordPageResp.ReportRecord();
        record.setDecodeData("""
                {"properties":{"properties":{"latitude":28.247567,"longitude":112.851499,"accuracy":290}}}
                """);
        record.setHexData(
                "68 6B 74 00 B8 01 04 07 03 63 10 01 AF 06 0F 11 06 B9 FA 2B 15 00 00 "
                        + "0B FF 67 0C FF 67 0D 00 99 39 00 00 00 00 00 00 00 00 00 00 00 00 00 00 0A 63 01 22");

        Map<String, Object> readings = AgenticPlatformReportData.toReadings(record, DeviceType.TRACKER);

        assertEquals(290, readings.get("accuracyRaw"));
        assertFalse(readings.containsKey("accuracy"));
    }

    @Test
    void toReadings_rawZeroX63Value_isNotMistakenForMetres() {
        ReportRecordPageResp.ReportRecord record = new ReportRecordPageResp.ReportRecord();
        record.setDecodeData("""
                {"properties":{"properties":{"latitude":28.247567,"longitude":112.851499,"accuracy":515}}}
                """);

        Map<String, Object> readings = AgenticPlatformReportData.toReadings(record, DeviceType.TRACKER);

        assertFalse(readings.containsKey("accuracy"));
    }

    @Test
    void toReadings_decodeDataCarriesHdopAndSatelliteNum() {
        ReportRecordPageResp.ReportRecord record = new ReportRecordPageResp.ReportRecord();
        record.setDecodeData("""
                {"properties":{"properties":{"latitude":28.247567,"longitude":112.851499,"hdop":1.8,"satelliteNum":14}}}
                """);

        Map<String, Object> readings = AgenticPlatformReportData.toReadings(record, DeviceType.TRACKER);

        assertEquals(new BigDecimal("1.8"), readings.get("hdop"));
        assertEquals(14, readings.get("satelliteCount"));
    }

    @Test
    void toReadings_implausibleHdopIsDropped() {
        ReportRecordPageResp.ReportRecord record = new ReportRecordPageResp.ReportRecord();
        record.setDecodeData("""
                {"properties":{"properties":{"latitude":28.247567,"longitude":112.851499,"hdop":99}}}
                """);

        Map<String, Object> readings = AgenticPlatformReportData.toReadings(record, DeviceType.TRACKER);

        assertFalse(readings.containsKey("hdop"));
    }

    @Test
    void toReadings_zeroSatelliteNumIsDropped() {
        ReportRecordPageResp.ReportRecord record = new ReportRecordPageResp.ReportRecord();
        record.setDecodeData("""
                {"properties":{"properties":{"latitude":28.247567,"longitude":112.851499,"satelliteNum":0}}}
                """);

        Map<String, Object> readings = AgenticPlatformReportData.toReadings(record, DeviceType.TRACKER);

        assertFalse(readings.containsKey("satelliteCount"));
    }
}
