package com.smartlivestock.identity.interfaces;

import com.smartlivestock.identity.application.FarmApplicationService;
import com.smartlivestock.identity.application.FarmRoleGate;
import com.smartlivestock.identity.domain.model.Role;
import com.smartlivestock.identity.domain.model.User;
import com.smartlivestock.identity.domain.repository.UserFarmAssignmentRepository;
import com.smartlivestock.identity.domain.repository.UserRepository;
import com.smartlivestock.identity.infrastructure.persistence.entity.UserFarmAssignmentJpaEntity;
import com.smartlivestock.shared.common.ApiException;
import com.smartlivestock.shared.common.ApiResponse;
import com.smartlivestock.shared.common.ErrorCode;
import com.smartlivestock.shared.tenant.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.MessageSource;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * addMember re-add semantics (#168 item 6): the (user, farm) row is the
 * uniqueness boundary — no row saves fresh, an ACTIVE row stays a 409
 * conflict, and a DISABLED (removed-member) row reactivates in place with
 * the requested role instead of answering the stale 409. The duplicate and
 * not-in-farm branches speak through MessageSource keys; the key assertions
 * below resolve against the real bundle (Spring Boot basename "messages"),
 * so they fail if the property disappears from either locale file.
 */
class FarmControllerAddMemberTest {

    private static final Long TENANT_ID = 2L;
    private static final Long FARM_ID = 1L;
    private static final Long USER_ID = 8L;

    private final FarmApplicationService farmApplicationService = mock(FarmApplicationService.class);
    private final UserRepository userRepository = mock(UserRepository.class);
    private final UserFarmAssignmentRepository assignmentRepository = mock(UserFarmAssignmentRepository.class);
    private final FarmRoleGate farmRoleGate = mock(FarmRoleGate.class);

    private final FarmController controller =
            new FarmController(farmApplicationService, userRepository, assignmentRepository, farmRoleGate);

    private final MessageSource messageSource = messageSource();

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        TenantContext.clear();
    }

    private void authenticateAsOwner() {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                6L, "creds",
                Arrays.stream(new String[]{"ROLE_OWNER"}).map(SimpleGrantedAuthority::new).toList()));
        TenantContext.setCurrentTenant(TENANT_ID);
    }

    private void targetUserInTenant() {
        when(userRepository.findById(USER_ID))
                .thenReturn(Optional.of(new User("hash", "Worker", Role.WORKER, TENANT_ID)));
    }

    private static UserFarmAssignmentJpaEntity assignment(String status) {
        UserFarmAssignmentJpaEntity entity = new UserFarmAssignmentJpaEntity();
        entity.setUserId(USER_ID);
        entity.setFarmId(FARM_ID);
        entity.setRole("WORKER");
        entity.setStatus(status);
        return entity;
    }

    @Test
    void addMember_noExistingRow_savesAndReturns201() {
        authenticateAsOwner();
        targetUserInTenant();
        when(assignmentRepository.findByUserIdAndFarmId(USER_ID, FARM_ID)).thenReturn(Optional.empty());

        ResponseEntity<ApiResponse<Map<String, Object>>> response =
                controller.addMember(FARM_ID, Map.of("userId", USER_ID.toString()));

        assertThat(response.getStatusCode().value()).isEqualTo(201);
        verify(assignmentRepository).save(USER_ID, FARM_ID, "WORKER", "ACTIVE");
        verify(assignmentRepository, never()).updateRoleAndStatus(any(), any(), anyString(), anyString());
    }

    @Test
    void addMember_activeRow_conflictWithoutWrite() {
        authenticateAsOwner();
        targetUserInTenant();
        when(assignmentRepository.findByUserIdAndFarmId(USER_ID, FARM_ID))
                .thenReturn(Optional.of(assignment("ACTIVE")));

        assertThatThrownBy(() -> controller.addMember(FARM_ID, Map.of("userId", USER_ID.toString())))
                .isInstanceOf(ApiException.class)
                .satisfies(e -> {
                    ApiException apiException = (ApiException) e;
                    assertThat(apiException.getCode()).isEqualTo(ErrorCode.DUPLICATE_RESOURCE);
                    // The raw key rides on the exception; the GlobalExceptionHandler
                    // resolves it per Accept-Language, so both bundles must know it.
                    assertThat(apiException.getMessage()).isEqualTo("identity.userAlreadyInFarm");
                    assertThat(messageSource.getMessage(
                                    "identity.userAlreadyInFarm", null, Locale.SIMPLIFIED_CHINESE))
                            .isNotBlank().isNotEqualTo("identity.userAlreadyInFarm");
                    assertThat(messageSource.getMessage(
                                    "identity.userAlreadyInFarm", null, Locale.ENGLISH))
                            .isNotBlank().isNotEqualTo("identity.userAlreadyInFarm");
                });
        verify(assignmentRepository, never()).save(any(), any(), anyString(), anyString());
        verify(assignmentRepository, never()).updateRoleAndStatus(any(), any(), anyString(), anyString());
    }

    @Test
    void addMember_disabledRow_reactivatesWithRequestedRole() {
        authenticateAsOwner();
        targetUserInTenant();
        when(assignmentRepository.findByUserIdAndFarmId(USER_ID, FARM_ID))
                .thenReturn(Optional.of(assignment("DISABLED")));

        ResponseEntity<ApiResponse<Map<String, Object>>> response =
                controller.addMember(FARM_ID, Map.of("userId", USER_ID.toString(), "role", "OWNER"));

        assertThat(response.getStatusCode().value()).isEqualTo(201);
        verify(assignmentRepository).updateRoleAndStatus(USER_ID, FARM_ID, "OWNER", "ACTIVE");
        verify(assignmentRepository, never()).save(any(), any(), anyString(), anyString());
    }

    @Test
    void removeMember_unknownMember_reportsMessageKey() {
        authenticateAsOwner();
        when(assignmentRepository.existsByUserIdAndFarmId(USER_ID, FARM_ID)).thenReturn(false);

        assertThatThrownBy(() -> controller.removeMember(FARM_ID, USER_ID))
                .isInstanceOf(ApiException.class)
                .satisfies(e -> {
                    ApiException apiException = (ApiException) e;
                    assertThat(apiException.getCode()).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
                    assertThat(apiException.getMessage()).isEqualTo("identity.userNotInFarm");
                    assertThat(messageSource.getMessage(
                                    "identity.userNotInFarm", null, Locale.SIMPLIFIED_CHINESE))
                            .isNotBlank().isNotEqualTo("identity.userNotInFarm");
                    assertThat(messageSource.getMessage(
                                    "identity.userNotInFarm", null, Locale.ENGLISH))
                            .isNotBlank().isNotEqualTo("identity.userNotInFarm");
                });
    }

    /**
     * Spring Boot's auto-configured MessageSource equivalent (basename
     * "messages", UTF-8): the very bundle the GlobalExceptionHandler's
     * MessageResolver falls back to, so key equality in the assertions above
     * proves the controller raises exactly that key and the key resolves to
     * real copy rather than falling back to itself.
     */
    private static MessageSource messageSource() {
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasename("messages");
        source.setDefaultEncoding("UTF-8");
        return source;
    }
}
