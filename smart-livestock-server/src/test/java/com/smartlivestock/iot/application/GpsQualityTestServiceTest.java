package com.smartlivestock.iot.application;

import com.smartlivestock.iot.domain.model.GpsQualityTest;
import com.smartlivestock.iot.domain.model.RtkReferencePoint;
import com.smartlivestock.iot.domain.model.TestType;
import com.smartlivestock.iot.domain.port.CalibrationWritebackPort;
import com.smartlivestock.iot.domain.repository.DynamicTestRouteRepository;
import com.smartlivestock.iot.domain.repository.GpsQualityTestRepository;
import com.smartlivestock.iot.domain.repository.RtkReferencePointRepository;
import com.smartlivestock.shared.common.ApiException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Issue #141 Task 9: the manual STATIC check creation triggers the admin
 * writeback exactly when the hook condition holds (STATIC + rtkPointId +
 * endedAt + deviceId), and never lets a writeback failure fail the check.
 */
@ExtendWith(MockitoExtension.class)
class GpsQualityTestServiceTest {

    private static final Long DEVICE_ID = 7L;
    private static final Long RTK_POINT_ID = 11L;
    private static final Instant STARTED_AT = Instant.parse("2026-12-18T02:00:00Z");
    private static final Instant ENDED_AT = Instant.parse("2026-12-18T03:00:00Z");

    @Mock
    private GpsQualityTestRepository testRepository;
    @Mock
    private DynamicTestRouteRepository routeRepository;
    @Mock
    private RtkReferencePointRepository rtkPointRepository;
    @Mock
    private CalibrationWritebackPort writebackPort;

    private GpsQualityTestService service;

    @BeforeEach
    void setUp() {
        service = new GpsQualityTestService(testRepository, routeRepository,
                rtkPointRepository, writebackPort);
    }

    private RtkReferencePoint rtkPoint() {
        RtkReferencePoint point = new RtkReferencePoint();
        point.setId(RTK_POINT_ID);
        point.setPointLabel("11号点");
        point.setLatitude(new BigDecimal("28.2284100"));
        point.setLongitude(new BigDecimal("112.9387600"));
        return point;
    }

    @Test
    void createStatic_withRtkPointAndWindow_triggersWritebackWithRtkCoordinates() {
        when(testRepository.save(any())).thenAnswer(inv -> {
            GpsQualityTest t = inv.getArgument(0);
            t.setId(101L);
            return t;
        });
        when(rtkPointRepository.findById(RTK_POINT_ID))
                .thenReturn(Optional.of(rtkPoint()));

        GpsQualityTest saved = service.create("GPS-001", DEVICE_ID, TestType.STATIC,
                RTK_POINT_ID, null, STARTED_AT, ENDED_AT);

        assertThat(saved.getId()).isEqualTo(101L);
        verify(writebackPort).writeAdminStaticSession(
                DEVICE_ID,
                new BigDecimal("28.2284100"),
                new BigDecimal("112.9387600"),
                STARTED_AT,
                ENDED_AT);
    }

    @Test
    void createDynamic_neverTriggersWriteback() {
        when(routeRepository.existsById(55L)).thenReturn(true);
        when(testRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.create("GPS-001", DEVICE_ID, TestType.DYNAMIC,
                null, 55L, STARTED_AT, ENDED_AT);

        verify(writebackPort, never())
                .writeAdminStaticSession(any(), any(), any(), any(), any());
    }

    @Test
    void createStatic_missingRtkPoint_skipsWritebackButStillCreatesCheck() {
        when(testRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(rtkPointRepository.findById(RTK_POINT_ID)).thenReturn(Optional.empty());

        GpsQualityTest saved = service.create("GPS-001", DEVICE_ID, TestType.STATIC,
                RTK_POINT_ID, null, STARTED_AT, ENDED_AT);

        assertThat(saved).isNotNull();
        verify(writebackPort, never())
                .writeAdminStaticSession(any(), any(), any(), any(), any());
    }

    @Test
    void writebackFailure_doesNotFailCheckCreation() {
        when(testRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(rtkPointRepository.findById(RTK_POINT_ID))
                .thenReturn(Optional.of(rtkPoint()));
        org.mockito.Mockito.doThrow(new IllegalStateException("recompute down"))
                .when(writebackPort)
                .writeAdminStaticSession(anyLong(), any(), any(), any(), any());

        GpsQualityTest saved = service.create("GPS-001", DEVICE_ID, TestType.STATIC,
                RTK_POINT_ID, null, STARTED_AT, ENDED_AT);

        assertThat(saved).isNotNull();
        assertThat(saved.getDeviceId()).isEqualTo(DEVICE_ID);
    }

    @Test
    void createStatic_withoutEndedAt_rejectedByValidation() {
        assertThatThrownBy(() -> service.create("GPS-001", DEVICE_ID, TestType.STATIC,
                RTK_POINT_ID, null, STARTED_AT, null))
                .isInstanceOf(ApiException.class);
        verify(testRepository, never()).save(any());
    }
}
