package com.smartlivestock.iot.application;

import com.smartlivestock.iot.application.dto.DeviceDto;
import com.smartlivestock.iot.domain.model.Device;
import com.smartlivestock.iot.domain.model.DeviceType;
import com.smartlivestock.iot.domain.model.DynamicTestRoute;
import com.smartlivestock.iot.domain.model.GpsQualityTest;
import com.smartlivestock.iot.domain.model.RtkReferencePoint;
import com.smartlivestock.iot.domain.model.TestType;
import com.smartlivestock.iot.domain.port.CalibrationWritebackPort;
import com.smartlivestock.iot.domain.repository.DeviceRepository;
import com.smartlivestock.iot.domain.repository.DynamicTestRouteRepository;
import com.smartlivestock.iot.domain.repository.GpsQualityTestRepository;
import com.smartlivestock.iot.domain.repository.RtkReferencePointRepository;
import com.smartlivestock.iot.interfaces.admin.dto.BatchImportResultDto;
import com.smartlivestock.iot.interfaces.admin.dto.BatchParseResultDto;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Datetime parsing coverage for the batch import startedAt/endedAt columns:
 * multiple text formats plus Excel date-formatted numeric cells.
 * Valid rows land on WARN because the mocked device lookup stays empty;
 * ERROR is reserved for unparseable values.
 */
@ExtendWith(MockitoExtension.class)
class GpsQualityBatchImportServiceTest {

    @Mock private GpsQualityTestRepository testRepository;
    @Mock private DeviceApplicationService deviceApplicationService;
    @Mock private DeviceRepository deviceRepository;
    @Mock private RtkReferencePointRepository rtkPointRepository;
    @Mock private DynamicTestRouteRepository routeRepository;
    @Mock private CalibrationWritebackPort writebackPort;

    @InjectMocks
    private GpsQualityBatchImportService service;

    @BeforeEach
    void setUp() {
        RtkReferencePoint point = new RtkReferencePoint();
        point.setId(11L);
        point.setPointLabel("11号点");
        // Cache preloads are conditional on the caller: importFromExcel
        // preloads once per call, parseExcel always, retryRegistration never.
        lenient().when(rtkPointRepository.findAll()).thenReturn(List.of(point));
        lenient().when(routeRepository.findAll()).thenReturn(List.of());
        lenient().when(deviceRepository.findAllByDevEuiAndTenantIdIncludeDeleted(anyString(), anyLong()))
                .thenReturn(List.of());
    }

    @Test
    void supportsDashFormatWithoutSeconds() throws Exception {
        BatchParseResultDto result = service.parseExcel(excelWith(
                new Object[][]{row("2026-07-18 09:00")}), 1L);

        assertThat(result.getErrorCount()).isZero();
        assertThat(result.getRows().get(0).preStatus()).isEqualTo("WARN");
        assertThat(result.getRows().get(0).startedAt())
                .isEqualTo(Instant.parse("2026-07-18T01:00:00Z"));
    }

    @Test
    void supportsSlashFormatsWithAndWithoutSeconds() throws Exception {
        BatchParseResultDto result = service.parseExcel(excelWith(new Object[][]{
                row("2026/07/18 09:00"),
                row("2026/07/18 09:00:30"),
        }), 1L);

        assertThat(result.getErrorCount()).isZero();
        assertThat(result.getRows().get(0).startedAt())
                .isEqualTo(Instant.parse("2026-07-18T01:00:00Z"));
        assertThat(result.getRows().get(1).startedAt())
                .isEqualTo(Instant.parse("2026-07-18T01:00:30Z"));
    }

    @Test
    void supportsUnpaddedMonthDayHour() throws Exception {
        BatchParseResultDto result = service.parseExcel(excelWith(new Object[][]{
                row("2026/7/8 9:05"),
                row("2026-7-8 9:05"),
        }), 1L);

        assertThat(result.getErrorCount()).isZero();
        assertThat(result.getRows().get(0).startedAt())
                .isEqualTo(Instant.parse("2026-07-08T01:05:00Z"));
        assertThat(result.getRows().get(1).startedAt())
                .isEqualTo(Instant.parse("2026-07-08T01:05:00Z"));
    }

    @Test
    void supportsExcelDateFormattedNumericCell() throws Exception {
        BatchParseResultDto result = service.parseExcel(excelWith(new Object[][]{
                new Object[]{"A84041CEFE380733", "GPS-001", "静态", "11号点",
                        LocalDateTime.of(2026, 7, 18, 9, 0),
                        LocalDateTime.of(2026, 7, 18, 11, 30)},
        }), 1L);

        assertThat(result.getErrorCount()).isZero();
        assertThat(result.getRows().get(0).preStatus()).isEqualTo("WARN");
        assertThat(result.getRows().get(0).startedAt())
                .isEqualTo(Instant.parse("2026-07-18T01:00:00Z"));
        assertThat(result.getRows().get(0).endedAt())
                .isEqualTo(Instant.parse("2026-07-18T03:30:00Z"));
    }

    @Test
    void keepsSupportingFullAndIsoFormats() throws Exception {
        BatchParseResultDto result = service.parseExcel(excelWith(new Object[][]{
                row("2026-07-18 09:00:00"),
                row("2026-07-18T01:00:00Z"),
        }), 1L);

        assertThat(result.getErrorCount()).isZero();
        assertThat(result.getRows().get(0).startedAt())
                .isEqualTo(Instant.parse("2026-07-18T01:00:00Z"));
        assertThat(result.getRows().get(1).startedAt())
                .isEqualTo(Instant.parse("2026-07-18T01:00:00Z"));
    }

    @Test
    void invalidFormatReportsErrorRow() throws Exception {
        BatchParseResultDto result = service.parseExcel(excelWith(new Object[][]{
                row("18/07/2026 09:00"),
        }), 1L);

        assertThat(result.getErrorCount()).isEqualTo(1);
        assertThat(result.getRows().get(0).preStatus()).isEqualTo("ERROR");
        assertThat(result.getRows().get(0).message()).contains("Invalid datetime format");
    }

    // --- Task 9 writeback (#141) ---

    @Nested
    class AdminStaticWriteback {

        private static final Long DEVICE_ID = 7L;
        private static final Instant STARTED_AT = Instant.parse("2026-07-18T01:00:00Z");
        private static final Instant ENDED_AT = Instant.parse("2026-07-18T02:00:00Z");

        private Device registeredDevice() {
            Device device = new Device(1L, "GPS-001", DeviceType.TRACKER, "A84041CEFE380733");
            device.setId(DEVICE_ID);
            device.setPlatformDeviceId(999L);
            return device;
        }

        private void mockSuccessfulStaticRow() {
            Device device = registeredDevice();
            when(deviceApplicationService.findOrCreateByEui(
                    org.mockito.ArgumentMatchers.eq("A84041CEFE380733"),
                    org.mockito.ArgumentMatchers.any(),
                    org.mockito.ArgumentMatchers.eq(1L)))
                    .thenReturn(DeviceDto.from(device));
            when(testRepository.existsByEuiAndTimeRange(
                    org.mockito.ArgumentMatchers.anyString(),
                    org.mockito.ArgumentMatchers.any(Instant.class),
                    org.mockito.ArgumentMatchers.anyString()))
                    .thenReturn(false);
            when(testRepository.save(org.mockito.ArgumentMatchers.any(GpsQualityTest.class)))
                    .thenAnswer(inv -> {
                        GpsQualityTest t = inv.getArgument(0);
                        t.setId(101L);
                        return t;
                    });
            RtkReferencePoint point = new RtkReferencePoint();
            point.setId(11L);
            point.setPointLabel("11号点");
            point.setLatitude(new BigDecimal("28.2284100"));
            point.setLongitude(new BigDecimal("112.9387600"));
            // Lenient: the no-endedAt row skips the writeback before this
            // lookup, while the other rows resolve the point.
            lenient().when(rtkPointRepository.findById(11L)).thenReturn(Optional.of(point));
        }

        @Test
        void staticRowWithEndedAt_triggersWritebackWithRtkCoordinates() throws Exception {
            mockSuccessfulStaticRow();
            MockMultipartFile file = excelWith(new Object[][]{
                    {"A84041CEFE380733", "GPS-001", "静态", "11号点",
                     "2026-07-18 09:00:00", "2026-07-18 10:00:00"},
            });

            BatchImportResultDto result = service.importFromExcel(file, 1L, null);

            assertThat(result.getTotalSuccess()).isEqualTo(1);
            verify(writebackPort).writeAdminStaticSession(
                    org.mockito.ArgumentMatchers.eq(DEVICE_ID),
                    org.mockito.ArgumentMatchers.eq(new BigDecimal("28.2284100")),
                    org.mockito.ArgumentMatchers.eq(new BigDecimal("112.9387600")),
                    org.mockito.ArgumentMatchers.eq(STARTED_AT),
                    org.mockito.ArgumentMatchers.eq(ENDED_AT));
        }

        @Test
        void staticRowWithoutEndedAt_skipsWriteback() throws Exception {
            mockSuccessfulStaticRow();
            MockMultipartFile file = excelWith(new Object[][]{
                    {"A84041CEFE380733", "GPS-001", "静态", "11号点",
                     "2026-07-18 09:00:00", null},
            });

            BatchImportResultDto result = service.importFromExcel(file, 1L, null);

            assertThat(result.getTotalSuccess()).isEqualTo(1);
            verify(writebackPort, never()).writeAdminStaticSession(
                    org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(),
                    org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(),
                    org.mockito.ArgumentMatchers.any());
        }

        @Test
        void dynamicRow_skipsWriteback() throws Exception {
            Device device = registeredDevice();
            when(deviceApplicationService.findOrCreateByEui(
                    org.mockito.ArgumentMatchers.eq("A84041CEFE380733"),
                    org.mockito.ArgumentMatchers.any(),
                    org.mockito.ArgumentMatchers.eq(1L)))
                    .thenReturn(DeviceDto.from(device));
            when(testRepository.existsByEuiAndTimeRange(
                    org.mockito.ArgumentMatchers.anyString(),
                    org.mockito.ArgumentMatchers.any(Instant.class),
                    org.mockito.ArgumentMatchers.anyString()))
                    .thenReturn(false);
            DynamicTestRoute route = new DynamicTestRoute();
            route.setId(55L);
            route.setName("环线");
            when(routeRepository.findAll()).thenReturn(List.of(route));
            when(testRepository.save(org.mockito.ArgumentMatchers.any(GpsQualityTest.class)))
                    .thenAnswer(inv -> inv.getArgument(0));
            MockMultipartFile file = excelWith(new Object[][]{
                    {"A84041CEFE380733", "GPS-001", "动态", "环线",
                     "2026-07-18 09:00:00", "2026-07-18 10:00:00"},
            });

            BatchImportResultDto result = service.importFromExcel(file, 1L, null);

            assertThat(result.getTotalSuccess()).isEqualTo(1);
            verify(writebackPort, never()).writeAdminStaticSession(
                    org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(),
                    org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(),
                    org.mockito.ArgumentMatchers.any());
        }

        @Test
        void writebackFailure_rowStillImportedAsSuccess() throws Exception {
            mockSuccessfulStaticRow();
            org.mockito.Mockito.doThrow(new IllegalStateException("port down"))
                    .when(writebackPort)
                    .writeAdminStaticSession(
                            org.mockito.ArgumentMatchers.anyLong(),
                            org.mockito.ArgumentMatchers.any(),
                            org.mockito.ArgumentMatchers.any(),
                            org.mockito.ArgumentMatchers.any(),
                            org.mockito.ArgumentMatchers.any());
            MockMultipartFile file = excelWith(new Object[][]{
                    {"A84041CEFE380733", "GPS-001", "静态", "11号点",
                     "2026-07-18 09:00:00", "2026-07-18 10:00:00"},
            });

            BatchImportResultDto result = service.importFromExcel(file, 1L, null);

            assertThat(result.getTotalSuccess()).isEqualTo(1);
            assertThat(result.getTotalFailed()).isZero();
        }

        @Test
        void retryRegistration_readyStaticCheck_triggersWriteback() {
            GpsQualityTest pending = new GpsQualityTest(
                    "GPS-001", TestType.STATIC, 11L, null, STARTED_AT);
            pending.setId(101L);
            pending.setDeviceId(DEVICE_ID);
            pending.setEndedAt(ENDED_AT);
            pending.setStatus("DEVICE_PENDING");
            when(testRepository.findByStatusAndTenantId("DEVICE_PENDING", 1L))
                    .thenReturn(List.of(pending));
            when(deviceRepository.findById(DEVICE_ID))
                    .thenReturn(Optional.of(registeredDevice()));
            DeviceDto registered = DeviceDto.from(registeredDevice());
            when(deviceApplicationService.registerWithPlatform(DEVICE_ID))
                    .thenReturn(registered);
            when(testRepository.save(org.mockito.ArgumentMatchers.any(GpsQualityTest.class)))
                    .thenAnswer(inv -> inv.getArgument(0));
            RtkReferencePoint point = new RtkReferencePoint();
            point.setId(11L);
            point.setPointLabel("11号点");
            point.setLatitude(new BigDecimal("28.2284100"));
            point.setLongitude(new BigDecimal("112.9387600"));
            when(rtkPointRepository.findById(11L)).thenReturn(Optional.of(point));

            List<BatchImportResultDto.RowResult> results = service.retryRegistration(null, 1L);

            assertThat(results).hasSize(1);
            assertThat(results.get(0).status()).isEqualTo("READY");
            verify(writebackPort).writeAdminStaticSession(
                    org.mockito.ArgumentMatchers.eq(DEVICE_ID),
                    org.mockito.ArgumentMatchers.eq(new BigDecimal("28.2284100")),
                    org.mockito.ArgumentMatchers.eq(new BigDecimal("112.9387600")),
                    org.mockito.ArgumentMatchers.eq(STARTED_AT),
                    org.mockito.ArgumentMatchers.eq(ENDED_AT));
        }
    }

    // --- helpers ---

    private Object[] row(String startedAt) {
        return new Object[]{"A84041CEFE380733", "GPS-001", "静态", "11号点", startedAt, null};
    }

    /** Builds a real .xlsx upload; LocalDateTime values become date-formatted numeric cells. */
    private MockMultipartFile excelWith(Object[][] rows) throws Exception {
        try (Workbook wb = new XSSFWorkbook()) {
            Sheet sheet = wb.createSheet();
            Row header = sheet.createRow(0);
            String[] headers = {"EUI", "设备编号(可选)", "检验类型(静态/动态)", "真值参考", "开始时间", "结束时间(可选)"};
            for (int i = 0; i < headers.length; i++) {
                header.createCell(i).setCellValue(headers[i]);
            }
            CellStyle dateStyle = wb.createCellStyle();
            dateStyle.setDataFormat(wb.createDataFormat().getFormat("yyyy-mm-dd h:mm"));
            for (int i = 0; i < rows.length; i++) {
                Row r = sheet.createRow(i + 1);
                for (int j = 0; j < rows[i].length; j++) {
                    Object v = rows[i][j];
                    if (v == null) continue;
                    if (v instanceof LocalDateTime ldt) {
                        var cell = r.createCell(j);
                        cell.setCellValue(ldt);
                        cell.setCellStyle(dateStyle);
                    } else {
                        r.createCell(j).setCellValue(v.toString());
                    }
                }
            }
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            wb.write(bos);
            return new MockMultipartFile("file", "import.xlsx",
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    bos.toByteArray());
        }
    }
}
