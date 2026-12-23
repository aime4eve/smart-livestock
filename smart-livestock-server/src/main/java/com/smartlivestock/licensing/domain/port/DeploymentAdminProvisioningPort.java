package com.smartlivestock.licensing.domain.port;

/**
 * NIX-191: provisioning of the deployment administrator whose account is
 * born together with the first accepted activation certificate. Implemented
 * by the identity module (ACL adapter) — licensing never touches user tables
 * directly.
 */
public interface DeploymentAdminProvisioningPort {

    /**
     * True when at least one active deployment administrator exists. Since
     * the empty-baseline delivery ruling (2026-12-23) the certificate-born
     * administrator is a SUPER_ADMIN; deployments provisioned earlier carry
     * an active PLATFORM_ADMIN — both close the first-certificate window.
     */
    boolean hasAnyActiveDeploymentAdmin();

    /** Id of the single seeded tenant (ONPREM deployments are single-tenant). */
    Long firstTenantId();

    /**
     * Idempotent provisioning: create the deployment administrator
     * (SUPER_ADMIN — root-login-only, enters business contexts via
     * switch-context) when the phone is unknown, otherwise return the
     * existing account untouched. Returns the account id.
     *
     * @param phone           login phone of the deployment administrator
     * @param bcryptHash      bcrypt hash of the one-time initial password
     * @param mustChangePassword force a password change on first login
     */
    Long provisionAdmin(String phone, String bcryptHash, boolean mustChangePassword);
}
