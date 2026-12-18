package com.smartlivestock.iot.application;

import com.smartlivestock.iot.domain.model.GpsQualityTest;
import com.smartlivestock.iot.domain.model.RtkReferencePoint;
import com.smartlivestock.iot.domain.model.TestType;
import com.smartlivestock.iot.domain.port.CalibrationWritebackPort;
import com.smartlivestock.iot.domain.repository.DynamicTestRouteRepository;
import com.smartlivestock.iot.domain.repository.GpsQualityTestRepository;
import com.smartlivestock.iot.domain.repository.RtkReferencePointRepository;
import com.smartlivestock.iot.interfaces.admin.dto.GpsQualityTestDto;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Manages GpsQualityTest entities directly (no session indirection).
 */
@Slf4j
@Service("gpsQualityTestService")
@RequiredArgsConstructor
public class GpsQualityTestService {

    private final GpsQualityTestRepository testRepository;
    private final DynamicTestRouteRepository routeRepository;
    private final RtkReferencePointRepository rtkPointRepository;
    private final CalibrationWritebackPort calibrationWritebackPort;

    public GpsQualityTest create(String deviceCode, Long deviceId, TestType testType,
                                  Long rtkPointId, Long routeId,
                                  Instant startedAt, Instant endedAt) {
        if (deviceCode == null || deviceCode.isBlank()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "deviceCode is required");
        }
        if (testType == null) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "testType is required");
        }
        if (startedAt == null) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "startedAt is required");
        }
        // A check window must be bounded: open-ended checks made report queries
        // and payloads grow forever as the device kept syncing new points.
        if (endedAt == null) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "endedAt is required");
        }
        if (!endedAt.isAfter(startedAt)) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "endedAt must be after startedAt");
        }

        // Validate truth reference
        if (testType == TestType.STATIC) {
            if (rtkPointId == null) {
                throw new ApiException(ErrorCode.VALIDATION_ERROR, "rtkPointId is required for STATIC test");
            }
        } else {
            if (routeId == null) {
                throw new ApiException(ErrorCode.VALIDATION_ERROR, "routeId is required for DYNAMIC test");
            }
            if (!routeRepository.existsById(routeId)) {
                throw new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Route not found: " + routeId);
            }
        }

        GpsQualityTest test = new GpsQualityTest(deviceCode, testType, rtkPointId, routeId, startedAt);
        test.setDeviceId(deviceId);
        test.setEndedAt(endedAt);
        GpsQualityTest saved = testRepository.save(test);
        writebackAdminStaticSession(saved);
        return saved;
    }

    /**
     * Task 9 writeback hook (#141): a persisted STATIC check with an RTK
     * truth point and a bounded window becomes a COMPLETED calibration
     * session (source=ADMIN_SESSION) via the ranch-side port, then the device
     * quality row is recomputed. The check creation itself stays successful
     * when the writeback is skipped or fails — it is a side effect, never a
     * precondition.
     */
    private void writebackAdminStaticSession(GpsQualityTest saved) {
        if (saved.getTestType() != TestType.STATIC
                || saved.getRtkPointId() == null
                || saved.getEndedAt() == null
                || saved.getDeviceId() == null) {
            return;
        }
        try {
            RtkReferencePoint point = rtkPointRepository.findById(saved.getRtkPointId())
                    .orElse(null);
            if (point == null) {
                log.info("Admin static writeback skipped: RTK point {} not found "
                        + "(check {})", saved.getRtkPointId(), saved.getId());
                return;
            }
            BigDecimal rtkLat = point.getLatitude();
            BigDecimal rtkLng = point.getLongitude();
            if (rtkLat == null || rtkLng == null) {
                log.info("Admin static writeback skipped: RTK point {} has no "
                        + "coordinates (check {})", saved.getRtkPointId(), saved.getId());
                return;
            }
            calibrationWritebackPort.writeAdminStaticSession(
                    saved.getDeviceId(), rtkLat, rtkLng,
                    saved.getStartedAt(), saved.getEndedAt());
        } catch (Exception e) {
            log.warn("Admin static writeback failed for check {} (device [{}]): {}",
                    saved.getId(), saved.getDeviceId(), e.getMessage());
        }
    }

    public GpsQualityTest findById(Long id) {
        return testRepository.findById(id)
                .orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Test not found: " + id));
    }

    public List<GpsQualityTest> findByDeviceId(Long deviceId) {
        return testRepository.findByDeviceIdOrderByStartedAt(deviceId);
    }

    public void deleteById(Long id) {
        testRepository.deleteById(id);
    }

    /**
     * Delete all quality tests of one device (any status). The device record
     * itself is kept; reports are computed on the fly from gps_logs, so no
     * child-table references need cleanup.
     */
    @Transactional
    public int deleteByDeviceId(Long deviceId) {
        return testRepository.deleteByDeviceId(deviceId);
    }

    /**
     * Paginated check list with optional filters.
     */
    public GpsQualityTestPage findChecks(String status, String eui, Long deviceId,
                                          int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(500, size));
        int offset = safePage * safeSize;
        List<GpsQualityTest> items = testRepository.findFiltered(status, eui, deviceId, offset, safeSize);
        long total = testRepository.countFiltered(status, eui, deviceId);
        return new GpsQualityTestPage(
                items.stream().map(GpsQualityTestDto::from).toList(),
                safePage, safeSize, total);
    }

    public record GpsQualityTestPage(List<GpsQualityTestDto> items, int page, int pageSize, long total) {}
}
