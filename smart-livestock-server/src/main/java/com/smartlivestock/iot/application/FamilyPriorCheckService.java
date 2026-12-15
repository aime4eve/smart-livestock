package com.smartlivestock.iot.application;

import com.smartlivestock.iot.domain.model.Device;
import com.smartlivestock.iot.domain.model.DeviceType;
import com.smartlivestock.iot.domain.repository.DeviceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Independent-fact cross-check for the rule-mapped device type (issue #130).
 * <p>
 * Both the App-echoed type and the profile-rule-mapped type share the same
 * origin (device_profile_rules), so their agreement proves nothing when the
 * rule has drifted (2026-12-15 test-env incident: rule id=2 flipped to
 * CAPSULE, two trackers provisioned as capsules, GPS silently dropped).
 * The type distribution of already-provisioned devices sharing the EUI
 * family prefix (first 10 chars) is independent evidence of the expected
 * type. Every provisioning path (TB-native {@code TbDeviceProvisioningService}
 * and the gray-rollout {@code DeviceHubProvisioningService}) must funnel
 * through this check, otherwise one rollout path silently bypasses the guard.
 */
@Service
@RequiredArgsConstructor
public class FamilyPriorCheckService {

    /** EUI family prefix length for the prior-type cross-check (issue #130). */
    private static final int FAMILY_PREFIX_LENGTH = 10;
    /** Minimum family size before the prior-type vote is trusted (issue #130). */
    private static final int FAMILY_MIN_SIZE = 3;
    /** Minimum dominant-type share (percent) before the vote is trusted (issue #130). */
    private static final int FAMILY_DOMINANT_MIN_PERCENT = 60;

    private final DeviceRepository deviceRepository;

    /**
     * When the EUI family holds >= {@link #FAMILY_MIN_SIZE} devices, one type
     * covers >= {@link #FAMILY_DOMINANT_MIN_PERCENT}% of them, and that
     * dominant type differs from the rule-mapped type, the dominant type is
     * returned (with its count); otherwise empty.
     */
    public Optional<FamilyPrior> check(String eui, DeviceType mappedType) {
        if (mappedType == null || eui.length() < FAMILY_PREFIX_LENGTH) {
            return Optional.empty();
        }
        String prefix = eui.substring(0, FAMILY_PREFIX_LENGTH);
        List<DeviceType> familyTypes = deviceRepository
                .findAllByDevEuiStartingWithAndDeletedAtIsNull(prefix).stream()
                .filter(device -> !eui.equals(device.getDevEui()))
                .map(Device::getDeviceType)
                .filter(Objects::nonNull)
                .toList();
        if (familyTypes.size() < FAMILY_MIN_SIZE) {
            return Optional.empty();
        }
        Map<DeviceType, Long> distribution = familyTypes.stream()
                .collect(Collectors.groupingBy(type -> type, Collectors.counting()));
        Map.Entry<DeviceType, Long> dominant = distribution.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .orElse(null);
        if (dominant == null
                || dominant.getValue() * 100 < familyTypes.size() * FAMILY_DOMINANT_MIN_PERCENT
                || dominant.getKey() == mappedType) {
            return Optional.empty();
        }
        return Optional.of(new FamilyPrior(dominant.getKey(), dominant.getValue()));
    }

    /** Dominant type of the EUI family prior (issue #130). */
    public record FamilyPrior(DeviceType dominant, long count) {}
}
