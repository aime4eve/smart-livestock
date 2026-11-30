package com.smartlivestock.iot.domain.port.dto;

/**
 * DTO for livestock data needed by IoT context.
 * Only includes fields that IoT actually uses.
 *
 * @param species speed-ceiling profile code (CATTLE / SHEEP / HORSE / CAMEL)
 *                 used by the segment distance derivation; null means CATTLE
 */
public record LivestockInfo(Long id, Long farmId, String livestockCode, String gender,
                            java.math.BigDecimal lastLatitude, java.math.BigDecimal lastLongitude,
                            String species) {

    public LivestockInfo {
        species = com.smartlivestock.shared.domain.LivestockSpecies.fromCode(species).name();
    }

    /** Pre-species shape (issue #23): callers without a species get the CATTLE profile. */
    public LivestockInfo(Long id, Long farmId, String livestockCode, String gender,
                         java.math.BigDecimal lastLatitude, java.math.BigDecimal lastLongitude) {
        this(id, farmId, livestockCode, gender, lastLatitude, lastLongitude, null);
    }
}
