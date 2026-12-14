package com.smartlivestock.ranch.interfaces;

import com.smartlivestock.ranch.application.SiteApplicationService;
import com.smartlivestock.ranch.application.service.ZoneClipService;
import com.smartlivestock.ranch.application.command.CreateSiteCommand;
import com.smartlivestock.ranch.application.dto.SiteDetailDto;
import com.smartlivestock.ranch.domain.port.IdentityQueryPort;
import com.smartlivestock.ranch.domain.port.dto.FarmInfo;
import com.smartlivestock.ranch.domain.repository.AlertRepository;
import com.smartlivestock.ranch.domain.repository.FenceRepository;
import com.smartlivestock.ranch.domain.repository.LivestockRepository;
import com.smartlivestock.ranch.domain.repository.SiteRepository;
import com.smartlivestock.ranch.interfaces.support.AppOwnershipGuard;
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
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.Set;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * P4 controller contract: nested payload parsing, malformed JSON and the
 * closed zone-mode set. Services are mocks; no database or filter chain.
 */
@ExtendWith(MockitoExtension.class)
class SiteControllerTest {

    private static final Long FARM_ID = 7L;
    private static final String BASE = "/api/v1/farms/" + FARM_ID + "/sites";

    @Mock private SiteApplicationService siteApplicationService;
    @Mock private ZoneClipService zoneClipService;
    @Mock private IdentityQueryPort identityQueryPort;
    @Mock private LivestockRepository livestockRepository;
    @Mock private FenceRepository fenceRepository;
    @Mock private AlertRepository alertRepository;
    @Mock private SiteRepository siteRepository;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.ENGLISH);
        AppOwnershipGuard guard = new AppOwnershipGuard(
                livestockRepository, fenceRepository, alertRepository, siteRepository);
        SiteController controller = new SiteController(
                siteApplicationService, zoneClipService, identityQueryPort, guard);
        mvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(
                        new P4RequestBodyAdvice(new MessageResolver(testMessageSource())),
                        new GlobalExceptionHandler(new MessageResolver(testMessageSource())))
                .build();
    }

    @AfterEach
    void tearDown() {
        LocaleContextHolder.setLocale(null);
    }

    /** GET endpoints workers may read (#124) — everything else stays owner/b2b. */
    private static final Set<String> WORKER_READ_ENDPOINTS =
            Set.of("listSites", "getSite", "listAdjacency");

    @Test
    void everySiteEndpointMatchesTheWorkerReadPolicy() {
        for (var method : SiteController.class.getDeclaredMethods()) {
            boolean mapped = method.isAnnotationPresent(GetMapping.class)
                    || method.isAnnotationPresent(PostMapping.class)
                    || method.isAnnotationPresent(PutMapping.class)
                    || method.isAnnotationPresent(DeleteMapping.class);
            if (!mapped) continue;
            PreAuthorize guard = method.getAnnotation(PreAuthorize.class);
            assertNotNull(guard, () -> method.getName() + " is missing @PreAuthorize");
            assertTrue(guard.value().contains("OWNER"));
            assertTrue(guard.value().contains("B2B_ADMIN"));
            if (WORKER_READ_ENDPOINTS.contains(method.getName())) {
                assertTrue(guard.value().contains("WORKER"),
                        () -> method.getName() + " must allow WORKER reads (#124)");
            } else {
                assertFalse(guard.value().contains("WORKER"),
                        () -> method.getName() + " must stay owner/b2b (#124)");
            }
        }
    }

    @Test
    void listSitesReturnsTheServicePayload() throws Exception {
        givenFarmOwned();
        when(siteApplicationService.listSites(FARM_ID)).thenReturn(List.of());

        mvc.perform(get(BASE)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray());
    }

    @Test
    void createSiteRejectsBoundaryWithoutVertices() throws Exception {
        givenFarmOwned();

        mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"A\",\"boundary\":{}}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message", containsString("3")));

        verify(siteApplicationService, never()).createSite(any());
    }

    @Test
    void createSiteRejectsVertexMissingLongitude() throws Exception {
        givenFarmOwned();

        mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"A\",\"boundary\":{\"vertices\":["
                                + "{\"lat\":28.1},{\"lat\":28.2,\"lng\":112.9},"
                                + "{\"lat\":28.3,\"lng\":112.8}]}}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message", containsString("geometry")));

        verify(siteApplicationService, never()).createSite(any());
    }

    @Test
    void createSiteRejectsUnknownNestedZoneMode() throws Exception {
        givenFarmOwned();

        mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"A\",\"zones\":[{\"name\":\"Z\",\"mode\":\"BOGUS\","
                                + "\"vertices\":[{\"lat\":28.1,\"lng\":112.9},"
                                + "{\"lat\":28.2,\"lng\":112.9},{\"lat\":28.2,\"lng\":113.0}]}]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message", containsString("participation")));

        verify(siteApplicationService, never()).createSite(any());
    }

    @Test
    void createSiteKeepsGeometrySourceAndOffMode() throws Exception {
        givenFarmOwned();
        when(siteApplicationService.createSite(any())).thenReturn((SiteDetailDto) null);

        mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"A\",\"boundary\":{\"source\":\"TRACK\",\"vertices\":["
                                + "{\"lat\":28.0,\"lng\":112.0},{\"lat\":28.0,\"lng\":112.2},"
                                + "{\"lat\":28.2,\"lng\":112.2},{\"lat\":28.2,\"lng\":112.0}]},"
                                + "\"zones\":[{\"name\":\"Z\",\"source\":\"MANUAL\",\"mode\":\"OFF\","
                                + "\"vertices\":[{\"lat\":28.05,\"lng\":112.05},"
                                + "{\"lat\":28.05,\"lng\":112.1},{\"lat\":28.1,\"lng\":112.1}]}]}"))
                .andExpect(status().isCreated());

        ArgumentCaptor<CreateSiteCommand> captor = ArgumentCaptor.forClass(CreateSiteCommand.class);
        verify(siteApplicationService).createSite(captor.capture());
        assertEquals("TRACK", captor.getValue().boundary().source());
        assertEquals("MANUAL", captor.getValue().zones().get(0).source());
        assertEquals("OFF", captor.getValue().zones().get(0).mode());
    }

    @Test
    void createSiteRejectsMalformedJson() throws Exception {
        mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content("{\"name\":"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    private void givenFarmOwned() {
        when(identityQueryPort.findFarmById(FARM_ID))
                .thenReturn(Optional.of(new FarmInfo(FARM_ID, 42L, "farm", null, null)));
    }

    private static ReloadableResourceBundleMessageSource testMessageSource() {
        ReloadableResourceBundleMessageSource source = new ReloadableResourceBundleMessageSource();
        source.setBasename("classpath:messages");
        source.setDefaultEncoding("UTF-8");
        source.setUseCodeAsDefaultMessage(true);
        return source;
    }
}
