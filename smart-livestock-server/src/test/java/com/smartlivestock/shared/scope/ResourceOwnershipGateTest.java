package com.smartlivestock.shared.scope;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Gatekeeper for GitLab #60 (cross-tenant resource access). The farm-scope
 * interceptor only proves the PATH farm belongs to the tenant; every mapping
 * that also addresses a SECOND resource id in its path must either carry an
 * ownership check or be explicitly registered here with a reason. This test
 * does not start a Spring context: it scans {@code com.smartlivestock} for
 * {@code @RestController} beans with
 * {@link ClassPathScanningCandidateComponentProvider} and reads merged
 * mapping annotations via {@link AnnotatedElementUtils}.
 *
 * <p>Rules:</p>
 * <ol>
 *   <li>Every mapping whose template contains {@code {farmId}} plus another
 *   path variable must appear in ENFORCED (ownership check wired), EXEMPT
 *   (safe without one — reason required) or DEFERRED (#60 batch 2). An
 *   unregistered mapping fails with a hint to wire the check and register
 *   it.</li>
 *   <li>Mappings that carry {@code {licenseId}} without a {@code {farmId}}
 *   are tenant-scoped and must be registered too (same three groups).</li>
 *   <li>Resource ids living in the request BODY or QUERY string cannot be
 *   caught by a path template — those endpoints live in an informational
 *   ledger and are wired/audited individually.</li>
 *   <li>ENFORCED entries must exist in the current scan so the list cannot
 *   rot after endpoints are removed.</li>
 * </ol>
 */
class ResourceOwnershipGateTest {

    private static final String SCAN_BASE_PACKAGE = "com.smartlivestock";

    private static final Pattern PATH_VARIABLE = Pattern.compile("\\{([^/}:]+)(?::[^}]*)?\\}");

    /** One scanned mapping: HTTP methods + full path template + declaring code location. */
    record MappedEndpoint(Set<RequestMethod> methods, String template,
                          String className, String methodName) {

        /** "GET /api/v1/farms/{farmId}/fences/{fenceId}" — the registry key. */
        String key() {
            String joined = methods.isEmpty() ? "ANY"
                    : methods.stream().map(Enum::name).sorted().collect(Collectors.joining("+"));
            return joined + " " + template;
        }

        String location() {
            return className + "#" + methodName;
        }
    }

    // ── Registries ────────────────────────────────────────────────────
    //
    // Every entry: template key → short reason. Keys must match the scan
    // exactly ("METHOD /full/template"). Reasons cite the guard wiring or
    // the service-layer check that makes the mapping safe.

    /** Ownership checks wired in #60 batch 1 (Tasks 1–4). */
    private static final Map<String, String> ENFORCED = Map.ofEntries(
            // #141 device static calibration — sessions (CalibrationSessionService farm check)
            Map.entry("GET /api/v1/farms/{farmId}/calibration/sessions/{sessionId}",
                    "CalibrationSessionService farm-id match (#141 T7)"),
            Map.entry("POST /api/v1/farms/{farmId}/calibration/sessions/{sessionId}/finish",
                    "CalibrationSessionService farm-id match (#141 T7)"),
            Map.entry("POST /api/v1/farms/{farmId}/calibration/sessions/{sessionId}/abandon",
                    "CalibrationSessionService farm-id match (#141 T7)"),
            // #141 — threshold override (ThresholdOverrideService device-on-farm check)
            Map.entry("PUT /api/v1/farms/{farmId}/devices/{deviceId}/threshold-override",
                    "ThresholdOverrideService device-on-farm (#141 T8)"),
            Map.entry("DELETE /api/v1/farms/{farmId}/devices/{deviceId}/threshold-override",
                    "ThresholdOverrideService device-on-farm (#141 T8)"),
            // #141 — quality layers (QualityLayersService device-on-farm check)
            Map.entry("GET /api/v1/farms/{farmId}/devices/{deviceId}/quality",
                    "QualityLayersService device-on-farm (#141 T10)"),
            // Task 1 — fences (AppOwnershipGuard.requireFenceInFarm, after verifyFarmOwnership)
            Map.entry("GET /api/v1/farms/{farmId}/fences/{fenceId}",
                    "AppOwnershipGuard.requireFenceInFarm (Task 1)"),
            Map.entry("PUT /api/v1/farms/{farmId}/fences/{fenceId}",
                    "AppOwnershipGuard.requireFenceInFarm (Task 1)"),
            Map.entry("DELETE /api/v1/farms/{farmId}/fences/{fenceId}",
                    "AppOwnershipGuard.requireFenceInFarm (Task 1)"),
            // Task 1 — livestock (AppOwnershipGuard.requireLivestockInFarm)
            Map.entry("GET /api/v1/farms/{farmId}/livestock/{livestockId}",
                    "AppOwnershipGuard.requireLivestockInFarm (Task 1)"),
            Map.entry("PUT /api/v1/farms/{farmId}/livestock/{livestockId}",
                    "AppOwnershipGuard.requireLivestockInFarm (Task 1)"),
            Map.entry("DELETE /api/v1/farms/{farmId}/livestock/{livestockId}",
                    "AppOwnershipGuard.requireLivestockInFarm (Task 1)"),
            Map.entry("GET /api/v1/farms/{farmId}/livestock/{livestockId}/movement-summary",
                    "AppOwnershipGuard.requireLivestockInFarm (Task 1)"),
            // Task 2 — alerts (AppOwnershipGuard.requireAlertInFarm; acknowledge/handle delegate)
            Map.entry("GET /api/v1/farms/{farmId}/alerts/{alertId}",
                    "AppOwnershipGuard.requireAlertInFarm (Task 2)"),
            Map.entry("POST /api/v1/farms/{farmId}/alerts/{alertId}/read",
                    "AppOwnershipGuard.requireAlertInFarm (Task 2)"),
            Map.entry("POST /api/v1/farms/{farmId}/alerts/{alertId}/dismiss",
                    "AppOwnershipGuard.requireAlertInFarm (Task 2)"),
            Map.entry("POST /api/v1/farms/{farmId}/alerts/{alertId}/acknowledge",
                    "delegates to markRead (guard inside, Task 2)"),
            Map.entry("POST /api/v1/farms/{farmId}/alerts/{alertId}/handle",
                    "delegates to dismissAlert (guard inside, Task 2)"),
            Map.entry("POST /api/v1/farms/{farmId}/alerts/{alertId}/archive",
                    "AppOwnershipGuard.requireAlertInFarm (Task 2)"),
            // Task 3 — devices (AppResourceOwnershipGuard.requireDeviceInTenant)
            Map.entry("GET /api/v1/farms/{farmId}/devices/{deviceId}",
                    "AppResourceOwnershipGuard.requireDeviceInTenant (Task 3)"),
            Map.entry("PUT /api/v1/farms/{farmId}/devices/{deviceId}",
                    "AppResourceOwnershipGuard.requireDeviceInTenant (Task 3)"),
            Map.entry("DELETE /api/v1/farms/{farmId}/devices/{deviceId}",
                    "AppResourceOwnershipGuard.requireDeviceInTenant (Task 3)"),
            Map.entry("PUT /api/v1/farms/{farmId}/devices/{deviceId}/activate",
                    "AppResourceOwnershipGuard.requireDeviceInTenant (Task 3)"),
            Map.entry("GET /api/v1/farms/{farmId}/devices/{deviceId}/health",
                    "AppResourceOwnershipGuard.requireDeviceInTenant (Task 3)"),
            Map.entry("POST /api/v1/farms/{farmId}/devices/{deviceId}/register-platform",
                    "AppResourceOwnershipGuard.requireDeviceInTenant (Task 3)"),
            Map.entry("PUT /api/v1/farms/{farmId}/devices/{deviceId}/decommission",
                    "AppResourceOwnershipGuard.requireDeviceInTenant (Task 3)"),
            // Task 3 — installations (requireInstallationInFarm via RanchQueryPort)
            Map.entry("GET /api/v1/farms/{farmId}/installations/{installationId}",
                    "AppResourceOwnershipGuard.requireInstallationInFarm (Task 3)"),
            Map.entry("PUT /api/v1/farms/{farmId}/installations/{installationId}/uninstall",
                    "AppResourceOwnershipGuard.requireInstallationInFarm (Task 3)"),
            // Task 3 — device licenses ({licenseId} rule, tenant-scoped, no farm in path)
            Map.entry("GET /api/v1/device-licenses/{licenseId}",
                    "AppResourceOwnershipGuard.requireLicenseInTenant (Task 3)"),
            Map.entry("PUT /api/v1/device-licenses/{licenseId}/revoke",
                    "AppResourceOwnershipGuard.requireLicenseInTenant (Task 3)"),
            // Task 4 — epidemic unmark (AppOwnershipGuard.requireLivestockInFarm)
            Map.entry("DELETE /api/v1/farms/{farmId}/health/epidemic/mark/{livestockId}",
                    "AppOwnershipGuard.requireLivestockInFarm (Task 4)"),
            // Task 4 — gateway marking (discovery-window visibility, ruled 2026-12-03)
            Map.entry("PUT /api/v1/farms/{farmId}/gateways/{gatewayId}/position",
                    "GatewayRegistryService.isGatewayVisibleFromFarm (Task 4)"),
            // P4 — sites (AppOwnershipGuard.requireSiteInFarm, after verifyFarmOwnership)
            Map.entry("GET /api/v1/farms/{farmId}/sites/{siteId}",
                    "AppOwnershipGuard.requireSiteInFarm (P4)"),
            Map.entry("PUT /api/v1/farms/{farmId}/sites/{siteId}",
                    "AppOwnershipGuard.requireSiteInFarm (P4)"),
            Map.entry("DELETE /api/v1/farms/{farmId}/sites/{siteId}",
                    "AppOwnershipGuard.requireSiteInFarm (P4)"),
            Map.entry("PUT /api/v1/farms/{farmId}/sites/{siteId}/status",
                    "AppOwnershipGuard.requireSiteInFarm (P4)"),
            Map.entry("GET /api/v1/farms/{farmId}/sites/{siteId}/adjacency",
                    "AppOwnershipGuard.requireSiteInFarm (P4)"),
            Map.entry("POST /api/v1/farms/{farmId}/sites/{siteId}/adjacency",
                    "AppOwnershipGuard.requireSiteInFarm (P4)"),
            Map.entry("DELETE /api/v1/farms/{farmId}/sites/{siteId}/adjacency/{otherSiteId}",
                    "AppOwnershipGuard.requireSiteInFarm for both sites (P4)"),
            Map.entry("POST /api/v1/farms/{farmId}/fences/{fenceId}/remove-boundary",
                    "AppOwnershipGuard.requireFenceInFarm (P4)"),
            Map.entry("POST /api/v1/farms/{farmId}/alerts/{alertId}/feedback",
                    "AppOwnershipGuard.requireAlertInFarm (P5)"),
            Map.entry("PUT /api/v1/farms/{farmId}/fences/{fenceId}/participation",
                    "AppOwnershipGuard.requireFenceInFarm (P4)"),
            Map.entry("PUT /api/v1/farms/{farmId}/fences/{fenceId}/site",
                    "AppOwnershipGuard.requireFenceInFarm + requireSiteInFarm (P4)")
    );

    /** Safe without a #60 ownership check — each with the concrete reason. */
    private static final Map<String, String> EXEMPT = Map.ofEntries(
            // Platform-admin-only ops endpoint, cross-tenant by design.
            Map.entry("PUT /api/v1/farms/{farmId}/fences/{fenceId}/force",
                    "PLATFORM_ADMIN only (@PreAuthorize) — ops endpoint, cross-tenant by design"),
            // Fence validation chain: every session access goes through the
            // service-level requireSession = findByIdAndFarmId; events are
            // additionally bound to session.id.
            Map.entry("GET /api/v1/farms/{farmId}/fence-validation/sessions/{sessionId}",
                    "service requireSession = findByIdAndFarmId (FenceValidationApplicationService)"),
            Map.entry("PATCH /api/v1/farms/{farmId}/fence-validation/sessions/{sessionId}",
                    "service requireSession = findByIdAndFarmId (FenceValidationApplicationService)"),
            Map.entry("POST /api/v1/farms/{farmId}/fence-validation/sessions/{sessionId}/start",
                    "service requireSession = findByIdAndFarmId"),
            Map.entry("POST /api/v1/farms/{farmId}/fence-validation/sessions/{sessionId}/complete",
                    "service requireSession = findByIdAndFarmId"),
            Map.entry("POST /api/v1/farms/{farmId}/fence-validation/sessions/{sessionId}/abort",
                    "service requireSession = findByIdAndFarmId"),
            Map.entry("POST /api/v1/farms/{farmId}/fence-validation/sessions/{sessionId}/enter-natural",
                    "service requireSession = findByIdAndFarmId"),
            Map.entry("POST /api/v1/farms/{farmId}/fence-validation/sessions/{sessionId}/readiness-check",
                    "service requireSession = findByIdAndFarmId"),
            Map.entry("POST /api/v1/farms/{farmId}/fence-validation/sessions/{sessionId}/events",
                    "service requireSession = findByIdAndFarmId"),
            Map.entry("POST /api/v1/farms/{farmId}/fence-validation/sessions/{sessionId}/events/{eventId}/void",
                    "service requireSession + event.sessionId==session.id binding"),
            Map.entry("PATCH /api/v1/farms/{farmId}/fence-validation/sessions/{sessionId}/events/{eventId}/l3",
                    "service requireSession + event.sessionId==session.id binding"),
            Map.entry("GET /api/v1/farms/{farmId}/fence-validation/sessions/{sessionId}/events",
                    "service requireSession + event.sessionId==session.id binding"),
            Map.entry("GET /api/v1/farms/{farmId}/fence-validation/sessions/{sessionId}/alerts",
                    "service requireSession + alert.validationSessionId==session.id binding"),
            Map.entry("POST /api/v1/farms/{farmId}/fence-validation/sessions/{sessionId}/alert-reviews",
                    "service requireSession + alert.validationSessionId==session.id binding"),
            Map.entry("GET /api/v1/farms/{farmId}/fence-validation/sessions/{sessionId}/report",
                    "service requireSession = findByIdAndFarmId"),
            Map.entry("GET /api/v1/farms/{farmId}/fence-validation/sessions/{sessionId}/report.csv",
                    "service requireSession = findByIdAndFarmId"),
            Map.entry("GET /api/v1/farms/{farmId}/fence-validation/compare",
                    "compare validates BOTH session ids via findByIdAndFarmId"),
            // Estrus feedback: service compares alert.farmId with the path farm.
            Map.entry("POST /api/v1/farms/{farmId}/alerts/{alertId}/estrus-feedback",
                    "EstrusFeedbackService compares alert.farmId with path farm"),
            // Gateway distances / roam radius: verifyDeviceInFarm via active installation.
            Map.entry("GET /api/v1/farms/{farmId}/devices/{deviceId}/gateway-distances",
                    "GatewayDistanceController.verifyDeviceInFarm (installation→livestock→farm)"),
            Map.entry("GET /api/v1/farms/{farmId}/devices/{deviceId}/roam-radius",
                    "LivestockRoamController.verifyDeviceInFarm (installation→livestock→farm)"),
            // Drinking events: chained ownership in the service.
            Map.entry("GET /api/v1/farms/{farmId}/livestock/{livestockId}/drinking-events",
                    "DrinkingEventService.requireLivestockInFarm"),
            Map.entry("GET /api/v1/farms/{farmId}/livestock/{livestockId}/drinking-summary",
                    "DrinkingSummaryService.requireLivestockInFarm"),
            Map.entry("GET /api/v1/farms/{farmId}/livestock/{livestockId}/drinking-peer-comparison",
                    "DrinkingSummaryService.requireLivestockInFarm"),
            Map.entry("PATCH /api/v1/farms/{farmId}/livestock/{livestockId}/drinking-events/{eventId}/label",
                    "requireLivestockInFarm + event.livestockId binding (chained)"),
            Map.entry("POST /api/v1/farms/{farmId}/livestock/{livestockId}/drinking-events/manual",
                    "requireLivestockInFarm on the path livestockId"),
            // Physiology events: chained ownership in the service.
            Map.entry("GET /api/v1/farms/{farmId}/livestock/{livestockId}/physiology-events",
                    "PhysiologyEventService.requireLivestockInFarm"),
            Map.entry("POST /api/v1/farms/{farmId}/livestock/{livestockId}/physiology-events",
                    "PhysiologyEventService.requireLivestockInFarm"),
            Map.entry("PUT /api/v1/farms/{farmId}/livestock/{livestockId}/physiology-events/{eventId}",
                    "requireLivestockInFarm + requireEvent chaining"),
            Map.entry("DELETE /api/v1/farms/{farmId}/livestock/{livestockId}/physiology-events/{eventId}",
                    "requireLivestockInFarm + requireEvent chaining"),
            // Anomaly read: farm+livestock composite query — foreign rows unreachable.
            Map.entry("GET /api/v1/farms/{farmId}/health/anomaly/{livestockId}",
                    "findLatestByFarmIdAndLivestockId composite (cross-farm unreachable)"),
            Map.entry("GET /api/v1/farms/{farmId}/health/anomaly/{livestockId}/history",
                    "findLatestByFarmIdAndLivestockId composite (cross-farm unreachable)"),
            // Epidemic dispositions: dispositionId filtered by farm in service.
            Map.entry("POST /api/v1/farms/{farmId}/health/epidemic/dispositions/{dispositionId}/complete",
                    "EpidemicWorkbenchService filters disposition by farmId"),
            Map.entry("POST /api/v1/farms/{farmId}/health/epidemic/dispositions/{dispositionId}/cancel",
                    "EpidemicWorkbenchService filters disposition by farmId"),
            // Open API (/api/v1/open/**): fixed in NIX-333 — every open
            // controller validates farm access and the resource itself via
            // OpenOwnershipGuard / tenant checks. Registered here so the
            // scan of open controllers is accounted for, not enforced again.
            Map.entry("GET /api/v1/open/farms/{farmId}/alerts/{alertId}",
                    "OpenOwnershipGuard.requireAlertInFarm (NIX-333)"),
            Map.entry("GET /api/v1/open/farms/{farmId}/fences/{fenceId}",
                    "OpenOwnershipGuard.requireFenceInFarm (NIX-333)"),
            Map.entry("GET /api/v1/open/farms/{farmId}/livestock/{livestockId}",
                    "OpenOwnershipGuard.requireLivestockInFarm (NIX-333)"),
            Map.entry("GET /api/v1/open/farms/{farmId}/livestock/{livestockId}/gps-logs",
                    "OpenOwnershipGuard.requireLivestockInFarm (NIX-333)"),
            Map.entry("GET /api/v1/open/farms/{farmId}/devices/{deviceId}",
                    "OpenDeviceController.requireDeviceInTenant (NIX-333)"),
            Map.entry("GET /api/v1/open/farms/{farmId}/devices/{deviceId}/telemetry",
                    "OpenTelemetryController device-in-tenant + farm scoping (NIX-333)"),
            Map.entry("GET /api/v1/open/farms/{farmId}/livestock/{livestockId}/telemetry",
                    "OpenTelemetryController livestock-in-farm scoping (NIX-333)"),
            // B2B worker removal: farm ∈ tenant + worker tenant comparison in B2bController.
            Map.entry("DELETE /api/v1/b2b/farms/{farmId}/workers/{workerId}",
                    "B2bController verifies farm ∈ tenant + worker ∈ tenant"),
            // Farm workers: USER resources belong to the tenant, not the farm;
            // tenant membership already validated (findTenantWorker). Role-gate
            // gaps are the 3rd-tier findings of the audit, out of #60 scope.
            Map.entry("PUT /api/v1/farms/{farmId}/workers/{userId}",
                    "findTenantWorker validates user ∈ tenant (3rd-tier role gap tracked separately)"),
            Map.entry("DELETE /api/v1/farms/{farmId}/members/{userId}",
                    "user resource is tenant-scoped; tenant membership validated (3rd-tier role gap tracked separately)"),
            Map.entry("PUT /api/v1/farms/{farmId}/workers/{userId}/status",
                    "findTenantWorker validates user ∈ tenant (3rd-tier role gap tracked separately)"),
            Map.entry("PUT /api/v1/farms/{farmId}/workers/{userId}/reset-password",
                    "findTenantWorker validates user ∈ tenant (3rd-tier role gap tracked separately)")
    );

    /** #60 batch 2 (read-path deferrals) — each must say "batch 2". */
    private static final Map<String, String> DEFERRED = Map.ofEntries(
            Map.entry("GET /api/v1/farms/{farmId}/livestock/{livestockId}/gps-logs",
                    "batch 2 (GPS trail read)"),
            Map.entry("GET /api/v1/farms/{farmId}/devices/{deviceId}/gps-logs",
                    "batch 2 (GPS trail read)"),
            Map.entry("GET /api/v1/farms/{farmId}/health/fever/{livestockId}",
                    "batch 2 (health detail read)"),
            Map.entry("GET /api/v1/farms/{farmId}/health/fever/{livestockId}/duration",
                    "batch 2 (health detail read)"),
            Map.entry("GET /api/v1/farms/{farmId}/health/estrus/{livestockId}",
                    "batch 2 (health detail read)"),
            Map.entry("GET /api/v1/farms/{farmId}/health/estrus/{livestockId}/activity",
                    "batch 2 (health detail read)"),
            Map.entry("GET /api/v1/farms/{farmId}/health/digestive/{livestockId}",
                    "batch 2 (health detail read)"),
            Map.entry("GET /api/v1/farms/{farmId}/health/digestive/{livestockId}/heatmap",
                    "batch 2 (health detail read)"),
            Map.entry("GET /api/v1/farms/{farmId}/health/devices/{deviceId}",
                    "batch 2 (device health series read)"),
            Map.entry("GET /api/v1/farms/{farmId}/health/epidemic/contacts/{livestockId}",
                    "batch 2 (contact network read)")
    );

    /**
     * Rule 2 ledger: endpoints whose RESOURCE ids live in the BODY or QUERY
     * string (path templates cannot catch them). Format:
     * {@code <METHOD> <template or template+query> — where the id lives; how it is covered}.
     * Informational: the assertions below pin the known entries so the list
     * cannot silently shrink.
     */
    private static final List<String> BODY_RESOURCE_LEDGER = List.of(
            "POST /api/v1/farms/{farmId}/installations — body deviceId+livestockId; WIRED: requireDeviceInTenant + requireLivestockInFarm before service (Task 3)",
            "POST /api/v1/farms/{farmId}/telemetry — body deviceId; WIRED: requireDeviceInTenant after 400 validation (Task 3)",
            "POST /api/v1/farms/{farmId}/health/epidemic/mark — body livestockId; WIRED: requireLivestockInFarm before service (Task 4)",
            "POST /api/v1/farms/{farmId}/fence-zones — body fenceId; WIRED: requireFenceInFarm before create (Task 4)",
            "POST /api/v1/farms/{farmId}/fences/track-draft/source — body deviceIds; SAFE: FenceTrackDraftService validates each deviceId ∈ farm before use",
            "POST /api/v1/farms/{farmId}/alerts/batch-read — body alertIds; WIRED: all-or-nothing requireAlertInFarm, whole batch 404 (Task 2)",
            "POST /api/v1/farms/{farmId}/alerts/batch-dismiss — body alertIds; WIRED: all-or-nothing requireAlertInFarm, whole batch 404 (Task 2)",
            "POST /api/v1/farms/{farmId}/alerts/batch-handle — body alertIds; WIRED: all-or-nothing requireAlertInFarm, whole batch 404 (Task 2)",
            "POST /api/v1/device-licenses — body deviceId; WIRED: requireDeviceInTenant before activation ( guards the globally-unique device_id slot, #60 review round 3)",
            "POST /api/v1/farms/{farmId}/health/epidemic/dispositions — body livestockId/sourceLivestockId; EXEMPT: EpidemicWorkbenchService resolves the animal through the farm-scoped workbench (request.livestockId must exist in workbench(farmId, …) entries, else 404 'error.epidemicLivestockNotFound')",
            "POST /api/v1/farms/{farmId}/tile-download-log — body farmTileTaskId/userId; UNWIRED: ids are not validated, only one download-log row is written (log pollution) — batch 2 evaluation",
            "POST /api/v1/farms/{farmId}/members — body userId; UNWIRED: userId is not tenant-checked — #62 role-gate scope",
            "GET /api/v1/farms/{farmId}/installations?livestockId= — query livestockId; DEFERRED batch 2 (unvalidated foreign id lists foreign bindings)",
            "GET /api/v1/farms/{farmId}/signals/livestock?livestockIds= — query livestockIds; SAFE: SignalQueryService intersects with the farm's full livestock set"
    );

    /** Alert batch endpoints (no second path variable — registered BY METHOD NAME). */
    private static final Set<String> ALERT_BATCH_METHODS = Set.of(
            "batchRead", "batchDismissAlerts", "batchHandleAlerts");

    // ── Scan ──────────────────────────────────────────────────────────

    private static List<MappedEndpoint> scannedEndpoints() {
        ClassPathScanningCandidateComponentProvider provider =
                new ClassPathScanningCandidateComponentProvider(false);
        provider.addIncludeFilter(new AnnotationTypeFilter(RestController.class));
        List<MappedEndpoint> endpoints = new ArrayList<>();
        try {
            for (BeanDefinition bd : provider.findCandidateComponents(SCAN_BASE_PACKAGE)) {
                Class<?> controller = Class.forName(bd.getBeanClassName());
                RequestMapping classMapping = AnnotatedElementUtils.findMergedAnnotation(
                        controller, RequestMapping.class);
                String classPath = classMapping != null ? firstPath(classMapping) : "";
                for (Method method : controller.getDeclaredMethods()) {
                    RequestMapping mapping = AnnotatedElementUtils.findMergedAnnotation(
                            method, RequestMapping.class);
                    if (mapping == null) {
                        continue;
                    }
                    endpoints.add(new MappedEndpoint(
                            Set.of(mapping.method()),
                            joinPaths(classPath, firstPath(mapping)),
                            controller.getSimpleName(),
                            method.getName()));
                }
            }
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("controller scan failed", e);
        }
        return endpoints;
    }

    private static String firstPath(RequestMapping mapping) {
        String[] paths = mapping.path().length > 0 ? mapping.path() : mapping.value();
        return paths.length > 0 ? paths[0] : "";
    }

    private static String joinPaths(String classPath, String methodPath) {
        if (classPath.isEmpty()) return methodPath.isEmpty() ? "/" : methodPath;
        if (methodPath.isEmpty()) return classPath;
        return classPath + (methodPath.startsWith("/") ? methodPath : "/" + methodPath);
    }

    private static Set<String> pathVariables(String template) {
        Set<String> variables = new LinkedHashSet<>();
        Matcher matcher = PATH_VARIABLE.matcher(template);
        while (matcher.find()) {
            variables.add(matcher.group(1));
        }
        return variables;
    }

    /** Mappings addressing {farmId} plus a second path variable — rule 1 scope. */
    private static List<MappedEndpoint> farmScopedResourceMappings(List<MappedEndpoint> all) {
        return all.stream()
                .filter(e -> {
                    Set<String> vars = pathVariables(e.template());
                    return vars.contains("farmId") && vars.size() >= 2;
                })
                .sorted(Comparator.comparing(MappedEndpoint::key))
                .toList();
    }

    /** Mappings carrying {licenseId} (no {farmId} in the path) — the extra rule 1 clause. */
    private static List<MappedEndpoint> licenseScopedMappings(List<MappedEndpoint> all) {
        return all.stream()
                .filter(e -> pathVariables(e.template()).contains("licenseId"))
                .sorted(Comparator.comparing(MappedEndpoint::key))
                .toList();
    }

    private static Optional<MappedEndpoint> find(List<MappedEndpoint> all, String key) {
        return all.stream().filter(e -> e.key().equals(key)).findFirst();
    }

    // ── Rule 1: every farm-scoped second-id mapping is registered ─────

    @Test
    @DisplayName("rule 1: {farmId}+second-id mappings must be ENFORCED / EXEMPT / DEFERRED")
    void everyFarmScopedResourceMappingIsRegistered() {
        List<MappedEndpoint> unregistered = farmScopedResourceMappings(scannedEndpoints()).stream()
                .filter(e -> !ENFORCED.containsKey(e.key())
                        && !EXEMPT.containsKey(e.key())
                        && !DEFERRED.containsKey(e.key()))
                .toList();

        assertThat(unregistered)
                .as("unregistered {farmId}+second-id mappings — wire an ownership check "
                        + "(AppOwnershipGuard / AppResourceOwnershipGuard / service-level) and "
                        + "register the mapping in ENFORCED, or justify it in EXEMPT/DEFERRED")
                .isEmpty();
    }

    @Test
    @DisplayName("rule 1b: {licenseId}-only mappings must be registered (tenant-scoped)")
    void licenseMappingsAreRegistered() {
        List<MappedEndpoint> unregistered = licenseScopedMappings(scannedEndpoints()).stream()
                .filter(e -> !ENFORCED.containsKey(e.key())
                        && !EXEMPT.containsKey(e.key())
                        && !DEFERRED.containsKey(e.key()))
                .toList();

        assertThat(unregistered)
                .as("unregistered {licenseId} mappings — tenant-scoped resources need "
                        + "requireLicenseInTenant (or an EXEMPT/DEFERRED entry)")
                .isEmpty();
    }

    /** Alert batch endpoints carry ids in the BODY — pinned by method name instead. */
    @Test
    @DisplayName("rule 1c: alert batch endpoints (body ids) must still exist and stay registered")
    void alertBatchEndpointsAreRegistered() {
        List<MappedEndpoint> alertBatch = scannedEndpoints().stream()
                .filter(e -> e.className().equals("AlertController")
                        && ALERT_BATCH_METHODS.contains(e.methodName()))
                .toList();

        assertThat(alertBatch)
                .as("AlertController batch endpoints (ids in body → see BODY_RESOURCE_LEDGER)")
                .extracting(MappedEndpoint::methodName)
                .containsExactlyInAnyOrderElementsOf(ALERT_BATCH_METHODS);
    }

    // ── Rule 3: ENFORCED entries must exist in the current scan ───────

    @Test
    @DisplayName("rule 3: ENFORCED entries must still exist in the scanned mappings")
    void enforcedEntriesExistInScan() {
        List<MappedEndpoint> all = scannedEndpoints();
        Map<String, Optional<MappedEndpoint>> missing = ENFORCED.keySet().stream()
                .filter(key -> find(all, key).isEmpty())
                .collect(Collectors.toMap(key -> key, key -> Optional.<MappedEndpoint>empty(),
                        (a, b) -> a, LinkedHashMap::new));

        assertThat(missing)
                .as("ENFORCED entries no longer present in the scan — remove them or "
                        + "update the endpoint they point to")
                .isEmpty();
    }

    // ── Rule 2: body/query resource-id ledger (informational) ─────────

    @Test
    @DisplayName("rule 2: body/query resource-id ledger is pinned (informational)")
    void bodyResourceIdEndpointsAreLedgered() {
        assertThat(BODY_RESOURCE_LEDGER).isNotEmpty();
        for (String required : List.of(
                "POST /api/v1/farms/{farmId}/installations",
                "POST /api/v1/farms/{farmId}/telemetry",
                "POST /api/v1/farms/{farmId}/health/epidemic/mark",
                "POST /api/v1/farms/{farmId}/fence-zones",
                "POST /api/v1/farms/{farmId}/fences/track-draft/source",
                "POST /api/v1/farms/{farmId}/alerts/batch-read",
                "POST /api/v1/farms/{farmId}/alerts/batch-dismiss",
                "POST /api/v1/farms/{farmId}/alerts/batch-handle",
                "POST /api/v1/device-licenses",
                "GET /api/v1/farms/{farmId}/installations?livestockId=")) {
            assertThat(BODY_RESOURCE_LEDGER.stream().anyMatch(e -> e.startsWith(required)))
                    .as("ledger entry missing: %s", required)
                    .isTrue();
        }
    }
}
