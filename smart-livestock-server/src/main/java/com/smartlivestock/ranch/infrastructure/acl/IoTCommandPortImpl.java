package com.smartlivestock.ranch.infrastructure.acl;

import com.smartlivestock.iot.domain.model.Installation;
import com.smartlivestock.iot.domain.repository.InstallationRepository;
import com.smartlivestock.ranch.application.service.DeviceAlertLifecycleService;
import com.smartlivestock.ranch.domain.port.IoTCommandPort;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class IoTCommandPortImpl implements IoTCommandPort {

    private final InstallationRepository installationRepository;
    private final DeviceAlertLifecycleService deviceAlertLifecycleService;

    public IoTCommandPortImpl(InstallationRepository installationRepository,
                              DeviceAlertLifecycleService deviceAlertLifecycleService) {
        this.installationRepository = installationRepository;
        this.deviceAlertLifecycleService = deviceAlertLifecycleService;
    }

    @Override
    public void removeAllActiveInstallations(Long livestockId) {
        List<Installation> active = installationRepository.findAllActiveByLivestockId(livestockId);
        for (Installation installation : active) {
            installation.remove();
            installationRepository.save(installation);
            // The device leaves the monitored set with the animal (GitLab issue #125).
            deviceAlertLifecycleService.resolveDeviceAlerts(
                    installation.getDeviceId(), DeviceAlertLifecycleService.RESOLVED_DEVICE_UNBOUND);
        }
    }
}
