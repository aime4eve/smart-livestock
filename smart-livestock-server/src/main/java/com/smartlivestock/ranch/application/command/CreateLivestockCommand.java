package com.smartlivestock.ranch.application.command;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CreateLivestockCommand(
        Long farmId,
        String livestockCode,
        String breed,
        String gender,
        LocalDate birthDate,
        BigDecimal weight,
        /** Speed-ceiling profile code (CATTLE / SHEEP / HORSE / CAMEL); null or unknown = CATTLE. */
        String species
) {
    /** Pre-species shape (issue #23): cattle by default. */
    public CreateLivestockCommand(Long farmId, String livestockCode, String breed, String gender,
                                  LocalDate birthDate, BigDecimal weight) {
        this(farmId, livestockCode, breed, gender, birthDate, weight, null);
    }
}
