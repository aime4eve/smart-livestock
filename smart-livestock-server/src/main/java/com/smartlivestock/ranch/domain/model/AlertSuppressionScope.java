package com.smartlivestock.ranch.domain.model;

/**
 * Single construction site for suppression scope keys and scene keys
 * (immutable value object). The key formats are load-bearing — they must
 * stay stable because the active unique index on alert_suppressions keys
 * on them:
 * <pre>
 *   device scope      &lt;TYPE&gt;|d&lt;deviceId&gt;                       (scene "D")
 *   needs-on-site     NEEDS_ON_SITE|d&lt;deviceId&gt;                 (scene "D")
 *   fence scope       FENCE|l&lt;livestockId&gt;|f&lt;fenceId&gt;|s&lt;sceneKey&gt; (scene = sceneKey)
 * </pre>
 * The NEEDS_ON_SITE device scope is deliberately keyed differently from
 * the DEVICE_OFFLINE one so that dismissing an active offline alert does
 * not also silence the later needs-on-site escalation (and vice versa).
 */
public final class AlertSuppressionScope {

    /** Fixed scene key for device-scoped suppressions. */
    public static final String DEVICE_SCENE = "D";

    /** Column width of alert_suppressions.scene. */
    private static final int SCENE_MAX_LENGTH = 100;
    /** Column width of alert_suppressions.scope_key. */
    private static final int SCOPE_KEY_MAX_LENGTH = 200;

    private final String scopeKey;
    private final String scene;

    private AlertSuppressionScope(String scopeKey, String scene) {
        this.scopeKey = scopeKey;
        this.scene = scene;
    }

    /** Device-alert scope: {@code <TYPE>|d<deviceId>}, fixed scene "D". */
    public static AlertSuppressionScope device(Long deviceId, AlertType type) {
        requireId(deviceId, "deviceId");
        if (type == null) {
            throw new IllegalArgumentException("alertType must not be null");
        }
        return new AlertSuppressionScope(
                scoped(type.name() + "|d" + deviceId), DEVICE_SCENE);
    }

    /**
     * Needs-on-site escalation scope: {@code NEEDS_ON_SITE|d<deviceId>},
     * scene "D". The underlying alert type is DEVICE_OFFLINE, but the key
     * uses the NEEDS_ON_SITE literal so the two scopes never silence each
     * other.
     */
    public static AlertSuppressionScope needsOnSite(Long deviceId) {
        requireId(deviceId, "deviceId");
        return new AlertSuppressionScope(
                scoped("NEEDS_ON_SITE|d" + deviceId), DEVICE_SCENE);
    }

    /**
     * Fence scope: {@code FENCE|l<livestockId>|f<fenceId>|s<sceneKey>}.
     * The sceneKey is derived from the alert message key by the caller
     * (later task); here it is only validated as non-empty and at most
     * {@value #SCENE_MAX_LENGTH} characters.
     */
    public static AlertSuppressionScope fence(Long livestockId, Long fenceId, String sceneKey) {
        requireId(livestockId, "livestockId");
        requireId(fenceId, "fenceId");
        String scene = requireNonEmpty(sceneKey, "sceneKey");
        if (scene.length() > SCENE_MAX_LENGTH) {
            throw new IllegalArgumentException(
                    "sceneKey must be at most " + SCENE_MAX_LENGTH + " characters");
        }
        return new AlertSuppressionScope(
                scoped("FENCE|l" + livestockId + "|f" + fenceId + "|s" + scene), scene);
    }

    /** Fence phase rank: FenceState declaration order SAFE=0, APPROACHING=1, JUST_LEFT=2, FAR=3. */
    public static int phaseRank(FenceState state) {
        if (state == null) {
            throw new IllegalArgumentException("fenceState must not be null");
        }
        return state.ordinal();
    }

    /** Same rank by phase name (legacy rows carry the phase as a string). */
    public static int phaseRank(String phase) {
        return FenceState.valueOf(requireNonEmpty(phase, "phase")).ordinal();
    }

    public String getScopeKey() {
        return scopeKey;
    }

    public String getScene() {
        return scene;
    }

    private static String scoped(String key) {
        if (key.length() > SCOPE_KEY_MAX_LENGTH) {
            throw new IllegalArgumentException(
                    "scopeKey must be at most " + SCOPE_KEY_MAX_LENGTH + " characters");
        }
        return key;
    }

    private static Long requireId(Long id, String name) {
        if (id == null || id <= 0) {
            throw new IllegalArgumentException(name + " must be a positive id, got: " + id);
        }
        return id;
    }

    private static String requireNonEmpty(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be null or empty");
        }
        return value;
    }
}
