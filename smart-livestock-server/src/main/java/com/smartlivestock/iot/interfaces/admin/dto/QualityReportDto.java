package com.smartlivestock.iot.interfaces.admin.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.smartlivestock.iot.application.GpsQualityReportService;
import com.smartlivestock.iot.domain.model.QualityGrade;
import com.smartlivestock.iot.domain.port.dto.GpsQualityStats;

import java.util.List;

/**
 * Single-device GPS quality report: computed statistics plus per-point scatter.
 * <p>
 * {@code eP90} is the #141 E-caliber reading (nearest-rank P90, the same
 * percentile calibration sessions clamp into e_static) surfaced at top level
 * for the report page; it mirrors {@code stats.p90}. The p95 grading fields
 * keep their pre-#141 semantics untouched.
 */
public class QualityReportDto {

    private Long testId;
    private Long rtkPointId;
    private String locationName;
    private String label;
    private java.math.BigDecimal rtkLatitude;
    private java.math.BigDecimal rtkLongitude;
    private Long deviceId;
    private String deviceCode;
    private String deviceEui;
    private boolean excludeSuspect;
    private QualityGrade grade;
    /** #141 N4/P2 E caliber: nearest-rank P90 (mirrors {@code stats.p90}). */
    private double eP90;
    private GpsQualityStats stats;
    private List<GpsQualityReportService.ScatterPoint> scatter;

    public QualityReportDto() {
    }

    public static QualityReportDto from(GpsQualityReportService.ReportResult r) {
        QualityReportDto dto = new QualityReportDto();
        dto.testId = r.test().getId();
        dto.rtkPointId = r.rtk().getId();
        dto.locationName = r.rtk().getLocationName();
        dto.label = r.rtk().getPointLabel();
        dto.rtkLatitude = r.rtk().getLatitude();
        dto.rtkLongitude = r.rtk().getLongitude();
        dto.deviceId = r.test().getDeviceId();
        dto.deviceCode = r.deviceCode();
        dto.deviceEui = r.deviceEui();
        dto.excludeSuspect = r.excludeSuspect();
        dto.grade = r.stats().grade();
        dto.eP90 = r.stats().p90();
        dto.stats = r.stats();
        dto.scatter = r.scatter();
        return dto;
    }

    public Long getTestId() { return testId; }
    public void setTestId(Long testId) { this.testId = testId; }

    public Long getRtkPointId() { return rtkPointId; }
    public void setRtkPointId(Long rtkPointId) { this.rtkPointId = rtkPointId; }

    public String getLocationName() { return locationName; }
    public void setLocationName(String locationName) { this.locationName = locationName; }

    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }

    public java.math.BigDecimal getRtkLatitude() { return rtkLatitude; }
    public void setRtkLatitude(java.math.BigDecimal rtkLatitude) { this.rtkLatitude = rtkLatitude; }

    public java.math.BigDecimal getRtkLongitude() { return rtkLongitude; }
    public void setRtkLongitude(java.math.BigDecimal rtkLongitude) { this.rtkLongitude = rtkLongitude; }

    public Long getDeviceId() { return deviceId; }
    public void setDeviceId(Long deviceId) { this.deviceId = deviceId; }

    public String getDeviceCode() { return deviceCode; }
    public void setDeviceCode(String deviceCode) { this.deviceCode = deviceCode; }
    public String getDeviceEui() { return deviceEui; }
    public void setDeviceEui(String deviceEui) { this.deviceEui = deviceEui; }

    public boolean isExcludeSuspect() { return excludeSuspect; }
    public void setExcludeSuspect(boolean excludeSuspect) { this.excludeSuspect = excludeSuspect; }

    public QualityGrade getGrade() { return grade; }
    public void setGrade(QualityGrade grade) { this.grade = grade; }

    /** Pinned JSON name — {@code getEP90} would decapitalize unpredictably. */
    @JsonProperty("eP90")
    public double getEP90() { return eP90; }
    public void setEP90(double eP90) { this.eP90 = eP90; }

    public GpsQualityStats getStats() { return stats; }
    public void setStats(GpsQualityStats stats) { this.stats = stats; }

    public List<GpsQualityReportService.ScatterPoint> getScatter() { return scatter; }
    public void setScatter(List<GpsQualityReportService.ScatterPoint> scatter) { this.scatter = scatter; }
}
