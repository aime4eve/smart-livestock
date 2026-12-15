package com.smartlivestock.iot.infrastructure.persistence;

import com.smartlivestock.iot.infrastructure.persistence.entity.DeviceJpaEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SpringDataDeviceRepository extends JpaRepository<DeviceJpaEntity, Long> {
   Optional<DeviceJpaEntity> findByDeviceCode(String deviceCode);
   List<DeviceJpaEntity> findByTenantId(Long tenantId);
    long countByTenantIdAndStatus(Long tenantId, String status);

    @Query("SELECT d FROM DeviceJpaEntity d WHERE d.tenantId = :tenantId ORDER BY d.id")
    Page<DeviceJpaEntity> findByTenantIdPaged(@Param("tenantId") Long tenantId, Pageable pageable);

    @Query("SELECT d FROM DeviceJpaEntity d WHERE d.tenantId = :tenantId " +
           "AND (LOWER(d.deviceCode) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
           "OR LOWER(d.serialNo) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
           "OR LOWER(d.devEui) LIKE LOWER(CONCAT('%', :keyword, '%'))) ORDER BY d.id")
    Page<DeviceJpaEntity> findByTenantIdAndKeyword(@Param("tenantId") Long tenantId,
                                                   @Param("keyword") String keyword,
                                                   Pageable pageable);

    String KEYWORD_MATCH = "(LOWER(d.deviceCode) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "OR LOWER(d.serialNo) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "OR LOWER(d.devEui) LIKE LOWER(CONCAT('%', :keyword, '%')))";

    String UNBOUND = "NOT EXISTS (SELECT i FROM InstallationJpaEntity i " +
            "WHERE i.deviceId = d.id AND i.removedAt IS NULL)";

    @Query("SELECT d FROM DeviceJpaEntity d WHERE d.tenantId = :tenantId " +
           "AND " + UNBOUND + " ORDER BY d.id")
    Page<DeviceJpaEntity> findByTenantIdUnboundPaged(@Param("tenantId") Long tenantId,
                                                     Pageable pageable);

    @Query("SELECT d FROM DeviceJpaEntity d WHERE d.tenantId = :tenantId " +
           "AND " + UNBOUND + " AND " + KEYWORD_MATCH + " ORDER BY d.id")
    Page<DeviceJpaEntity> findByTenantIdUnboundAndKeyword(@Param("tenantId") Long tenantId,
                                                          @Param("keyword") String keyword,
                                                          Pageable pageable);

    @Query("SELECT COUNT(d) FROM DeviceJpaEntity d WHERE d.tenantId = :tenantId AND " + UNBOUND)
    long countByTenantIdUnbound(@Param("tenantId") Long tenantId);

    @Query("SELECT COUNT(d) FROM DeviceJpaEntity d WHERE d.tenantId = :tenantId " +
           "AND " + UNBOUND + " AND " + KEYWORD_MATCH)
    long countByTenantIdUnboundAndKeyword(@Param("tenantId") Long tenantId, @Param("keyword") String keyword);

    @Query("SELECT COUNT(d) FROM DeviceJpaEntity d WHERE d.tenantId = :tenantId")
    long countByTenantIdActive(@Param("tenantId") Long tenantId);

    /**
     * Online caliber (NIX-202): count devices among the given ids whose
     * runtimeStatus matches (e.g. "online"). DISTINCT is a guard — a device
     * id can only appear once per table row.
     */
    @Query("SELECT COUNT(DISTINCT d.id) FROM DeviceJpaEntity d " +
           "WHERE d.id IN :deviceIds AND d.runtimeStatus = :runtimeStatus")
    long countByIdInAndRuntimeStatus(@Param("deviceIds") java.util.Collection<Long> deviceIds,
                                     @Param("runtimeStatus") String runtimeStatus);

    @Query("SELECT COUNT(d) FROM DeviceJpaEntity d WHERE d.tenantId = :tenantId " +
           "AND (LOWER(d.deviceCode) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
           "OR LOWER(d.serialNo) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
           "OR LOWER(d.devEui) LIKE LOWER(CONCAT('%', :keyword, '%')))")
    long countByTenantIdAndKeyword(@Param("tenantId") Long tenantId, @Param("keyword") String keyword);

    @Query("SELECT d.id FROM DeviceJpaEntity d WHERE d.status = 'ACTIVE' AND d.platformDeviceId IS NOT NULL ORDER BY d.id")
    List<Long> findActivePlatformDeviceIds(Pageable pageable);

    /**
     * ACTIVE devices for runtime-status reconciliation. Ordered by id so
     * offset paging stays stable while rows are updated in place.
     */
    @Query("SELECT d FROM DeviceJpaEntity d WHERE d.status = 'ACTIVE' ORDER BY d.id")
    Page<DeviceJpaEntity> findActivePaged(Pageable pageable);

    /**
     * Targeted runtime-status update (see DeviceRepository.updateRuntimeStatus).
     * updated_at is written explicitly because a bulk JPQL update bypasses
     * {@code @PreUpdate}.
     */
    @Modifying(clearAutomatically = false, flushAutomatically = true)
    @Query("UPDATE DeviceJpaEntity d SET d.runtimeStatus = :runtimeStatus, d.updatedAt = :updatedAt " +
           "WHERE d.id = :id")
    int updateRuntimeStatus(@Param("id") Long id,
                            @Param("runtimeStatus") String runtimeStatus,
                            @Param("updatedAt") java.time.Instant updatedAt);

    List<DeviceJpaEntity> findByDeviceTypeOrderById(@Param("deviceType") String deviceType);

    /**
     * All non-deleted devices whose devEui starts with the given prefix
     * (issue #130 family-prior cross-check: devices sharing an EUI family
     * prefix are independent evidence of the expected device type).
     */
    List<DeviceJpaEntity> findAllByDevEuiStartingWithAndDeletedAtIsNull(String prefix);

    /**
     * Lookup by devEui including soft-deleted rows (native query bypasses @SQLRestriction).
     * Used for revive detection on the re-add paths.
     */
    @Query(value = "SELECT * FROM devices WHERE lower(dev_eui) = lower(:devEui) AND tenant_id = :tenantId",
           nativeQuery = true)
    List<DeviceJpaEntity> findAllByDevEuiAndTenantIdIncludeDeleted(@Param("devEui") String devEui,
                                                                   @Param("tenantId") Long tenantId);

    /**
     * Cross-tenant lookup by devEui including soft-deleted rows (native query
     * bypasses @SQLRestriction). Ownership guard for the creation paths: an
     * EUI maps 1:1 to exactly one tenant (global unique index uq_devices_eui_global).
     */
    @Query(value = "SELECT * FROM devices WHERE lower(dev_eui) = lower(:devEui)",
           nativeQuery = true)
    List<DeviceJpaEntity> findAllByDevEuiIncludeDeleted(@Param("devEui") String devEui);

    /**
     * Revive persistence: native UPDATE to clear deleted_at and reset status to INVENTORY.
     * Semantics must stay consistent with {@code Device.restore()} (both reset to INVENTORY).
     * Must run before save() so the merge-internal SELECT can load the row again.
     * device_code is written in the same statement with the FINAL code (already checked
     * against the active set by the caller): the soft-deleted row's own old code may
     * collide with another active row, and clearing deleted_at alone would violate
     * uq_devices_code_active before save() could update the code.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = "UPDATE devices SET deleted_at = NULL, status = 'INVENTORY', device_code = :deviceCode WHERE id = :id",
           nativeQuery = true)
    int restoreById(@Param("id") Long id, @Param("deviceCode") String deviceCode);
}
