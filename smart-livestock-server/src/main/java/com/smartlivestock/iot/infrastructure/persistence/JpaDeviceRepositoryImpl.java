package com.smartlivestock.iot.infrastructure.persistence;

import com.smartlivestock.iot.domain.model.Device;
import com.smartlivestock.iot.domain.repository.DeviceRepository;
import com.smartlivestock.iot.infrastructure.persistence.entity.DeviceJpaEntity;
import com.smartlivestock.iot.infrastructure.persistence.mapper.DeviceMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class JpaDeviceRepositoryImpl implements DeviceRepository {

    private final SpringDataDeviceRepository springDataRepo;

   @Override
   public Device save(Device device) {
        DeviceJpaEntity jpaEntity = DeviceMapper.toJpaEntity(device);
        if (device.getId() != null) {
            springDataRepo.findById(device.getId())
                    .ifPresent(existing -> jpaEntity.setCreatedAt(existing.getCreatedAt()));
        }
        return DeviceMapper.toDomain(springDataRepo.save(jpaEntity));
   }

    @Override
    public Optional<Device> findById(Long id) {
        return springDataRepo.findById(id).map(DeviceMapper::toDomain);
    }

   @Override
   public Optional<Device> findByDeviceCode(String deviceCode) {
       return springDataRepo.findByDeviceCode(deviceCode).map(DeviceMapper::toDomain);
   }

   @Override
   public List<Device> findByTenantId(Long tenantId) {
       return springDataRepo.findByTenantId(tenantId).stream()
               .map(DeviceMapper::toDomain)
               .toList();
   }

    @Override
    public long countByTenantIdAndStatus(Long tenantId, String status) {
        return springDataRepo.countByTenantIdAndStatus(tenantId, status);
    }

    @Override
    public long countByTenant(Long tenantId) {
        return springDataRepo.countByTenantIdActive(tenantId);
    }

    @Override
    public long countAll() {
        return springDataRepo.count();
    }

    @Override
    public long countByIdInAndRuntimeStatus(java.util.Collection<Long> deviceIds, String runtimeStatus) {
        if (deviceIds == null || deviceIds.isEmpty()) {
            return 0L;
        }
        return springDataRepo.countByIdInAndRuntimeStatus(deviceIds, runtimeStatus);
    }

    @Override
    public List<Device> findByTenantIdPaged(Long tenantId, int offset, int limit) {
        org.springframework.data.domain.Pageable pageable =
                org.springframework.data.domain.PageRequest.of(offset / limit, limit);
        return springDataRepo.findByTenantIdPaged(tenantId, pageable)
                .stream().map(DeviceMapper::toDomain).toList();
    }

    @Override
    public List<Device> findByTenantIdAndKeyword(Long tenantId, String keyword, int offset, int limit) {
        org.springframework.data.domain.Pageable pageable =
                org.springframework.data.domain.PageRequest.of(offset / limit, limit);
        return springDataRepo.findByTenantIdAndKeyword(tenantId, keyword, pageable)
                .stream().map(DeviceMapper::toDomain).toList();
    }

    @Override
    public long countByTenantIdPaged(Long tenantId) {
        return springDataRepo.countByTenantIdActive(tenantId);
    }

    @Override
    public long countByTenantIdAndKeyword(Long tenantId, String keyword) {
        return springDataRepo.countByTenantIdAndKeyword(tenantId, keyword);
    }

    @Override
    public List<Device> findByTenantIdUnboundPaged(Long tenantId, int offset, int limit) {
        org.springframework.data.domain.Pageable pageable =
                org.springframework.data.domain.PageRequest.of(offset / limit, limit);
        return springDataRepo.findByTenantIdUnboundPaged(tenantId, pageable)
                .stream().map(DeviceMapper::toDomain).toList();
    }

    @Override
    public List<Device> findByTenantIdUnboundAndKeyword(Long tenantId, String keyword, int offset, int limit) {
        org.springframework.data.domain.Pageable pageable =
                org.springframework.data.domain.PageRequest.of(offset / limit, limit);
        return springDataRepo.findByTenantIdUnboundAndKeyword(tenantId, keyword, pageable)
                .stream().map(DeviceMapper::toDomain).toList();
    }

    @Override
    public long countByTenantIdUnbound(Long tenantId) {
        return springDataRepo.countByTenantIdUnbound(tenantId);
    }

    @Override
    public long countByTenantIdUnboundAndKeyword(Long tenantId, String keyword) {
        return springDataRepo.countByTenantIdUnboundAndKeyword(tenantId, keyword);
    }

    @Override
    public List<Device> findAllTrackers() {
        return springDataRepo.findByDeviceTypeOrderById("TRACKER").stream()
                .map(DeviceMapper::toDomain).toList();
    }

    @Override
    public List<Device> findAllByIdIn(java.util.Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return springDataRepo.findAllById(ids).stream().map(DeviceMapper::toDomain).toList();
    }

    @Override
    public List<Long> findActivePlatformDeviceIds(int offset, int limit) {
        org.springframework.data.domain.Pageable pageable =
                org.springframework.data.domain.PageRequest.of(offset / limit, limit);
        return springDataRepo.findActivePlatformDeviceIds(pageable);
    }

    @Override
    public List<Device> findActivePaged(int offset, int limit) {
        org.springframework.data.domain.Pageable pageable =
                org.springframework.data.domain.PageRequest.of(offset / limit, limit);
        return springDataRepo.findActivePaged(pageable).stream()
                .map(DeviceMapper::toDomain)
                .toList();
    }

    @Override
    @Transactional
    public void updateRuntimeStatus(Long deviceId, String runtimeStatus) {
        springDataRepo.updateRuntimeStatus(deviceId, runtimeStatus, java.time.Instant.now());
    }

    @Override
    public List<Device> findAllByDevEuiAndTenantIdIncludeDeleted(String devEui, Long tenantId) {
        return springDataRepo.findAllByDevEuiAndTenantIdIncludeDeleted(devEui, tenantId).stream()
                .map(DeviceMapper::toDomain)
                .toList();
    }

    @Override
    public List<Device> findAllByDevEuiIncludeDeleted(String devEui) {
        return springDataRepo.findAllByDevEuiIncludeDeleted(devEui).stream()
                .map(DeviceMapper::toDomain)
                .toList();
    }

    @Override
    public List<Device> findAllByDevEuiStartingWithAndDeletedAtIsNull(String prefix) {
        return springDataRepo.findAllByDevEuiStartingWithAndDeletedAtIsNull(prefix).stream()
                .map(DeviceMapper::toDomain)
                .toList();
    }

    @Override
    public void restoreById(Long id, String deviceCode) {
        springDataRepo.restoreById(id, deviceCode);
    }
}
