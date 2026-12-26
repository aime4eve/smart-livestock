package com.smartlivestock.ranch.interfaces;

import com.smartlivestock.ranch.application.dto.AlertWorkbenchDto.WorkbenchItem;
import com.smartlivestock.ranch.application.dto.AlertWorkbenchDto.WorkbenchResponse;
import com.smartlivestock.ranch.application.dto.AlertWorkbenchDto.WorkbenchSummary;
import com.smartlivestock.ranch.application.service.AlertWorkbenchService;
import com.smartlivestock.shared.common.GlobalExceptionHandler;
import com.smartlivestock.shared.common.MessageResolver;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.context.support.ReloadableResourceBundleMessageSource;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Locale;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Alert-count-unification spec §6 workbench: the optional "types" filter of
 * GET /alerts/workbench parses comma separated alert-type names
 * case-insensitively (the #34 exit entry sends the two presence types);
 * absent/blank = no filter (service receives null), unknown names are a
 * VALIDATION_ERROR and never reach the service. Assembly note (same
 * limitation as {@code AlertControllerTest}): standalone MockMvc does not
 * evaluate {@code @PreAuthorize} role guards; the full context enforces them.
 */
@ExtendWith(MockitoExtension.class)
class AlertWorkbenchControllerTest {

    private static final long FARM_ID = 10L;
    private static final Long USER_ID = 9L;
    private static final String BASE = "/api/v1/farms/" + FARM_ID + "/alerts/workbench";

    @Mock
    private AlertWorkbenchService workbenchService;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.ENGLISH); // stable message assertions
        GlobalExceptionHandler advice = new GlobalExceptionHandler(
                new MessageResolver(testMessageSource()));
        mvc = MockMvcBuilders.standaloneSetup(new AlertWorkbenchController(workbenchService))
                .setControllerAdvice(advice)
                .build();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        LocaleContextHolder.setLocale(null);
    }

    private void loginAs() {
        SecurityContextHolder.getContext().setAuthentication(
                new TestingAuthenticationToken(USER_ID, "n/a", "ROLE_OWNER"));
    }

    private static ReloadableResourceBundleMessageSource testMessageSource() {
        ReloadableResourceBundleMessageSource source = new ReloadableResourceBundleMessageSource();
        source.setBasename("classpath:messages");
        source.setDefaultEncoding("UTF-8");
        source.setUseCodeAsDefaultMessage(true);
        return source;
    }

    private static WorkbenchResponse emptyResponse() {
        return new WorkbenchResponse(
                new WorkbenchSummary(List.of(), List.of()),
                List.<WorkbenchItem>of(), 1, 50, 0);
    }

    @Test
    void absentTypesParamPassesNullToTheService() throws Exception {
        loginAs();
        when(workbenchService.workbench(anyLong(), any(), any(), anyList(),
                any(), any(), anyInt(), anyInt())).thenReturn(emptyResponse());
        ArgumentCaptor<Set<String>> types = ArgumentCaptor.forClass(Set.class);

        mvc.perform(get(BASE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("OK"));

        org.mockito.Mockito.verify(workbenchService).workbench(
                eq(FARM_ID), eq(USER_ID), eq("all"), eq(List.of("all")),
                eq(null), types.capture(), eq(1), eq(50));
        assertThat(types.getValue()).isNull();
    }

    @Test
    void blankTypesParamPassesNullToTheService() throws Exception {
        loginAs();
        when(workbenchService.workbench(anyLong(), any(), any(), anyList(),
                any(), any(), anyInt(), anyInt())).thenReturn(emptyResponse());
        ArgumentCaptor<Set<String>> types = ArgumentCaptor.forClass(Set.class);

        mvc.perform(get(BASE).param("types", "   "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("OK"));

        org.mockito.Mockito.verify(workbenchService).workbench(
                eq(FARM_ID), eq(USER_ID), eq("all"), eq(List.of("all")),
                eq(null), types.capture(), eq(1), eq(50));
        assertThat(types.getValue()).isNull();
    }

    @Test
    void typesParamIsTrimmedAndUpperCasedBeforeFiltering() throws Exception {
        // #34 exit entry: the client sends the two presence types in any case
        // with stray whitespace around the commas.
        loginAs();
        when(workbenchService.workbench(anyLong(), any(), any(), anyList(),
                any(), any(), anyInt(), anyInt())).thenReturn(emptyResponse());
        ArgumentCaptor<Set<String>> types = ArgumentCaptor.forClass(Set.class);

        mvc.perform(get(BASE).param("types", " return_home , outlier "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("OK"));

        org.mockito.Mockito.verify(workbenchService).workbench(
                eq(FARM_ID), eq(USER_ID), eq("all"), eq(List.of("all")),
                eq(null), types.capture(), eq(1), eq(50));
        assertThat(types.getValue()).containsExactlyInAnyOrder("RETURN_HOME", "OUTLIER");
    }

    @Test
    void unknownTypeNameIsAValidationErrorAndNeverReachesTheService() throws Exception {
        loginAs();

        mvc.perform(get(BASE).param("types", "NOT_A_TYPE"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                // The key must resolve to a localized sentence, never leak
                // as the raw key (AGENTS §4.1).
                .andExpect(jsonPath("$.message").value("Invalid type filter"));

        verifyNoInteractions(workbenchService);
    }

    @Test
    void unknownTypeValidationMessageIsLocalizedInChinese() throws Exception {
        loginAs();

        // The request locale drives the message lookup inside the servlet.
        mvc.perform(get(BASE).param("types", "NOT_A_TYPE")
                        .locale(Locale.SIMPLIFIED_CHINESE))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").value("非法类型筛选"));
    }
}
