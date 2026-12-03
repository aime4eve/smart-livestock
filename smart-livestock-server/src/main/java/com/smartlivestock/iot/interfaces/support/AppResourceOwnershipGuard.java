package com.smartlivestock.iot.interfaces.support;

import com.smartlivestock.iot.domain.model.Device;
import com.smartlivestock.iot.domain.model.DeviceLicense;
import com.smartlivestock.iot.domain.model.Installation;
import com.smartlivestock.iot.domain.port.RanchQueryPort;
import com.smartlivestock.iot.domain.repository.DeviceLicenseRepository;
import com.smartlivestock.iot.domain.repository.DeviceRepository;
import com.smartlivestock.iot.domain.repository.InstallationRepository;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ErrorCode;
import com.smartlivestock.shared.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * App-side ownership checks for IoT resources (GitLab #60 batch 1). Devices,
 * installations and device licenses carry no farm id, so their ownership is
 * tenant-scoped; an installation is additionally tied to one livestock whose
 * farm must match the path farm. Cross-tenant / cross-farm and unknown ids
 * all answer 404 so the response never reveals that the id exists elsewhere
 * (same semantics as {@code OpenOwnershipGuard}, NIX-333 / #60).
 *
 * <p>Platform admins with a directly-issued token carry no tenant
 * ({@code TenantContext.getCurrentTenant() == null}) and are skipped by
 * design; switched-context tokens carry the target tenant and are validated
 * like any other user.</p>
 */
@Component
@RequiredArgsConstructor
public class AppResourceOwnershipGuard {

    private final DeviceRepository deviceRepository;
    private final InstallationRepository installationRepository;
    private final DeviceLicenseRepository deviceLicenseRepository;
    private final RanchQueryPort ranchQueryPort;

    /**
     * Proves {@code deviceId} belongs to the current tenant; 404 otherwise.
     * Skipped entirely when the current tenant is empty (platform admin).
     */
    public void requireDeviceInTenant(Long deviceId) {
        Long tenantId = TenantContext.getCurrentTenant();
        if (tenantId == null) {
            return;
        }
        Device device = deviceRepository.findById(deviceId)
                .orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND,
                        "设备不存在: " + deviceId));
        if (device.getTenantId() == null || !tenantId.equals(device.getTenantId())) {
            throw new ApiException(ErrorCode.RESOURCE_NOT_FOUND,
                    "设备不存在于该租户: " + deviceId);
        }
    }

    /**
     * Proves {@code installationId} belongs to {@code farmId} by resolving
     * the installed livestock's farm; 404 otherwise. Skipped entirely when
     * the current tenant is empty (platform admin).
     */
    public void requireInstallationInFarm(Long installationId, Long farmId) {
        Long tenantId = TenantContext.getCurrentTenant();
        if (tenantId == null) {
            return;
        }
        Installation installation = installationRepository.findById(installationId)
                .orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND,
                        "安装绑定不存在: " + installationId));
        // Installations carry only deviceId + livestockId; the owning farm is
        // derived from the installed livestock. A dangling livestock reference
        // is treated like "not in this farm" — it cannot be proven to belong.
        Long livestockFarmId = ranchQueryPort.findLivestockById(installation.getLivestockId())
                .map(info -> info.farmId())
                .orElse(null);
        if (!farmId.equals(livestockFarmId)) {
            throw new ApiException(ErrorCode.RESOURCE_NOT_FOUND,
                    "安装绑定不存在于该牧场: " + installationId);
        }
    }

    /**
     * Proves {@code licenseId} belongs to the current tenant; 404 otherwise.
     * Skipped entirely when the current tenant is empty (platform admin).
     */
    public void requireLicenseInTenant(Long licenseId) {
        Long tenantId = TenantContext.getCurrentTenant();
        if (tenantId == null) {
            return;
        }
        DeviceLicense license = deviceLicenseRepository.findById(licenseId)
                .orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND,
                        "设备授权不存在: " + licenseId));
        if (license.getTenantId() == null || !tenantId.equals(license.getTenantId())) {
            throw new ApiException(ErrorCode.RESOURCE_NOT_FOUND,
                    "设备授权不存在于该租户: " + licenseId);
        }
    }
}
