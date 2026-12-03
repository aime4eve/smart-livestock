package com.smartlivestock.shared.security;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.FilterRegistration;
import jakarta.servlet.ServletContext;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.web.ServerProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.core.Ordered;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.EnumSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests for {@link CommittedResponseErrorPageFilter}: only the container's
 * error-page INCLUDE on an already committed response is ended; every other
 * dispatch, including other includes, goes through untouched. Plus the
 * registration that makes it run ahead of the security chain (issue #43).
 */
class CommittedResponseErrorPageFilterTest {

    private final CommittedResponseErrorPageFilter filter = new CommittedResponseErrorPageFilter("/error");
    private final FilterChain chain = mock(FilterChain.class);

    @Test
    void endsTheErrorPageIncludeOfACommittedResponse() throws Exception {
        MockHttpServletRequest request = includeOf("/error");
        MockHttpServletResponse response = new MockHttpServletResponse();
        response.setCommitted(true);

        filter.doFilter(request, response, chain);

        verify(chain, never()).doFilter(any(), any());
        assertTrue(response.isCommitted());
        assertEquals(200, response.getStatus(), "the filter must neither reset nor write the response");
    }

    @Test
    void passesTheErrorPageIncludeThroughWhileTheResponseIsNotCommitted() throws Exception {
        filter.doFilter(includeOf("/error"), new MockHttpServletResponse(), chain);

        verify(chain).doFilter(any(), any());
    }

    @Test
    void passesOtherIncludesThroughEvenWhenCommitted() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        response.setCommitted(true);

        filter.doFilter(includeOf("/WEB-INF/jsps/part.jsp"), response, chain);

        verify(chain).doFilter(any(), any());
    }

    @Test
    void passesNonIncludeDispatchesToTheErrorPageThrough() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/error");
        request.setDispatcherType(DispatcherType.ERROR);
        MockHttpServletResponse response = new MockHttpServletResponse();
        response.setCommitted(true);

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(any(), any());
    }

    @Test
    void matchesTheConfiguredErrorPageBehindAContextPath() throws Exception {
        MockHttpServletRequest request = includeOf("/app/oops");
        request.setContextPath("/app");
        MockHttpServletResponse response = new MockHttpServletResponse();
        response.setCommitted(true);

        new CommittedResponseErrorPageFilter("oops").doFilter(request, response, chain);

        verify(chain, never()).doFilter(any(), any());
    }

    @Test
    void registrationCoversOnlyIncludeDispatchesAndRunsAheadOfTheSecurityChain() throws Exception {
        ServerProperties serverProperties = new ServerProperties();
        serverProperties.getError().setPath("/error");
        FilterRegistrationBean<CommittedResponseErrorPageFilter> registration = securityConfig()
                .committedResponseErrorPageFilter(serverProperties);
        ServletContext servletContext = mock(ServletContext.class);
        FilterRegistration.Dynamic dynamic = mock(FilterRegistration.Dynamic.class);
        when(servletContext.addFilter(anyString(), any(Filter.class))).thenReturn(dynamic);

        registration.onStartup(servletContext);

        verify(dynamic).addMappingForUrlPatterns(EnumSet.of(DispatcherType.INCLUDE), false, "/*");
        assertEquals(Ordered.HIGHEST_PRECEDENCE, registration.getOrder());
        assertTrue(registration.getFilter() instanceof CommittedResponseErrorPageFilter);
    }

    private static SecurityConfig securityConfig() {
        return new SecurityConfig(mock(JwtAuthenticationFilter.class), mock(ApiKeyAuthFilter.class));
    }

    private static MockHttpServletRequest includeOf(String targetUri) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/farms/1/signals/stream");
        request.setDispatcherType(DispatcherType.INCLUDE);
        request.setAttribute(CommittedResponseErrorPageFilter.INCLUDE_REQUEST_URI_ATTRIBUTE, targetUri);
        return request;
    }
}
