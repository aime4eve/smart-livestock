package com.smartlivestock.iot.domain.repository;

import com.smartlivestock.iot.domain.model.Device;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface DeviceRepository {
    Device save(Device device);
   Optional<Device> findById(Long id);
   Optional<Device> findByDeviceCode(String deviceCode);
    List<Device> findByTenantId(Long tenantId);
    long countByTenantIdAndStatus(Long tenantId, String status);

    /**
     * Non-deleted device count for one tenant — the device-page caliber
     * ({@code tenant_id = ? AND deleted_at IS NULL}, the restriction being
     * applied globally by {@code @SQLRestriction}).
     */
    long countByTenant(Long tenantId);

    /** Platform-wide non-deleted device count (admin dashboard). */
    long countAll();

    /**
     * Count devices among the given ids whose runtimeStatus matches
     * (e.g. "online") — the online caliber for farm/tenant roll-ups.
     */
    long countByIdInAndRuntimeStatus(Collection<Long> deviceIds, String runtimeStatus);

    List<Device> findByTenantIdPaged(Long tenantId, int offset, int limit);
    List<Device> findByTenantIdAndKeyword(Long tenantId, String keyword, int offset, int limit);
    long countByTenantIdPaged(Long tenantId);
    long countByTenantIdAndKeyword(Long tenantId, String keyword);

    /** Paged devices with no active installation (bindable candidates). */
    java.util.List<Device> findByTenantIdUnboundPaged(Long tenantId, int offset, int limit);
    java.util.List<Device> findByTenantIdUnboundAndKeyword(Long tenantId, String keyword, int offset, int limit);
    long countByTenantIdUnbound(Long tenantId);
    long countByTenantIdUnboundAndKeyword(Long tenantId, String keyword);

    /** Find IDs of ACTIVE devices with platform_device_id set, paginated by offset/limit. */
    List<Long> findActivePlatformDeviceIds(int offset, int limit);

    /**
     * Paged ACTIVE (non-deleted) devices across tenants, ordered by id.
     * Used by runtime-status reconciliation to keep the cached online/offline
     * snapshot aligned with the latest ingest signal.
     */
    List<Device> findActivePaged(int offset, int limit);

    /**
     * Targeted runtime-status write. A full-entity save here would race the
     * telemetry ingest path and could overwrite a newer battery/rssi snapshot
     * with the values read at scan time; this updates only the status column.
     */
    void updateRuntimeStatus(Long deviceId, String runtimeStatus);

    /** All TRACKER devices across tenants (for GPS quality admin). */
    List<Device> findAllTrackers();

    /** Devices matching the given ids (cross-tenant lookup for device codes). */
    List<Device> findAllByIdIn(Collection<Long> ids);

    /** Lookup by devEui including soft-deleted rows (revive detection on re-add paths). */
    List<Device> findAllByDevEuiAndTenantIdIncludeDeleted(String devEui, Long tenantId);

    /**
     * Lookup by devEui across ALL tenants including soft-deleted rows.
     * Device registration/ownership guard (ruling 2026-10-12): an EUI is a
     * globally unique code and maps 1:1 to exactly one tenant, so creation
     * paths must reject an EUI already claimed by another tenant.
     */
    List<Device> findAllByDevEuiIncludeDeleted(String devEui);

    /**
     * All non-deleted devices whose devEui starts with the given prefix,
     * across tenants (issue #130 family-prior cross-check: the type
     * distribution of devices sharing an EUI family prefix is independent
     * evidence against the profile-rule-derived type).
     */
    List<Device> findAllByDevEuiStartingWithAndDeletedAtIsNull(String prefix);

    /**
     * Revive persistence: native UPDATE clearing deleted_at, resetting status to INVENTORY
     * and writing the final deviceCode (must already be checked against the active set).
     * Must run before save() on a soft-deleted row (see Device.restore()).
     */
    void restoreById(Long id, String deviceCode);
}
