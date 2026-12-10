package com.smartlivestock.identity.interfaces.admin;

import com.smartlivestock.identity.application.ApiKeyApplicationService;
import com.smartlivestock.identity.domain.model.Tenant;
import com.smartlivestock.identity.domain.repository.TenantRepository;
import com.smartlivestock.shared.common.GlobalExceptionHandler;
import com.smartlivestock.shared.common.MessageResolver;
import com.smartlivestock.shared.tenant.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.context.support.ReloadableResourceBundleMessageSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * GitLab #45: a platform admin has no tenant claim, so creating a key without an
 * explicit tenant must answer a readable 400. The first implementation mixed
 * {@code long} and {@code Long} in a ternary, unboxed the null tenant and threw
 * an NPE that surfaced as a 500.
 */
@ExtendWith(MockitoExtension.class)
class ApiKeyAdminControllerTest {

    private static final String BASE = "/api/v1/admin/api-keys";

    @Mock
    private ApiKeyApplicationService apiKeyApplicationService;

    @Mock
    private TenantRepository tenantRepository;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.ENGLISH); // stable message assertions
        GlobalExceptionHandler advice = new GlobalExceptionHandler(
                new MessageResolver(testMessageSource()));
        mvc = MockMvcBuilders.standaloneSetup(
                        new ApiKeyAdminController(apiKeyApplicationService, tenantRepository))
                .setControllerAdvice(advice)
                .build();
        TenantContext.clear();
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
        LocaleContextHolder.setLocale(null);
    }

    private static ReloadableResourceBundleMessageSource testMessageSource() {
        ReloadableResourceBundleMessageSource source = new ReloadableResourceBundleMessageSource();
        source.setBasename("classpath:messages");
        source.setDefaultEncoding("UTF-8");
        source.setUseCodeAsDefaultMessage(true);
        return source;
    }

    @Test
    void createWithoutTenantAnswersValidationError() throws Exception {
        mvc.perform(post(BASE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"验收\",\"scopes\":[\"livestock:read\"]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").value(
                        org.hamcrest.Matchers.containsString("must choose the tenant")));
    }

    @Test
    void createWithUnknownTenantAnswersValidationError() throws Exception {
        when(tenantRepository.findById(99999L)).thenReturn(Optional.empty());

        mvc.perform(post(BASE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"验收\",\"tenantId\":99999,\"scopes\":[\"livestock:read\"]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        org.hamcrest.Matchers.containsString("does not exist")));
    }

    @Test
    void createWithKnownTenantSucceeds() throws Exception {
        when(tenantRepository.findById(1L)).thenReturn(Optional.of(new Tenant()));
        when(apiKeyApplicationService.createApiKey(any(), any(), any(), any()))
                .thenReturn(Map.of("id", 8L, "keyName", "验收", "prefix", "sk_live_x",
                        "role", "admin", "rawKey", "sk_live_x", "scopes", "livestock:read"));

        mvc.perform(post(BASE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"验收\",\"tenantId\":1,\"scopes\":[\"livestock:read\"]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.id").value(8));
    }
}
