package com.smartlivestock.shared.security;

import org.springframework.boot.autoconfigure.web.ServerProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;

import java.util.List;
import java.util.UUID;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final ApiKeyAuthFilter apiKeyAuthFilter;

    public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter, ApiKeyAuthFilter apiKeyAuthFilter) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        this.apiKeyAuthFilter = apiKeyAuthFilter;
    }

    /**
     * The container renders the error page for an already committed response
     * (SSE, downloads) with an INCLUDE dispatch. Registered for INCLUDE only
     * and ordered ahead of this configuration's filter chain (which Boot
     * registers for every dispatcher type), the filter ends such a dispatch
     * before the chain can reject it for anonymous endpoints and before Spring
     * MVC replays the pending async result, which turned every client
     * disconnect into several ERROR lines (issue #43). The authorization
     * rules themselves are left untouched.
     */
    @Bean
    public FilterRegistrationBean<CommittedResponseErrorPageFilter> committedResponseErrorPageFilter(
            ServerProperties serverProperties) {
        FilterRegistrationBean<CommittedResponseErrorPageFilter> registration = new FilterRegistrationBean<>(
                new CommittedResponseErrorPageFilter(serverProperties.getError().getPath()));
        registration.setDispatcherTypes(DispatcherType.INCLUDE);
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
        registration.addUrlPatterns("/*");
        return registration;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(
                                HttpMethod.POST, "/api/v1/auth/login", "/api/v1/auth/refresh", "/api/v1/auth/logout"
                        ).permitAll()
                        // SSE is authorized by a signed-in ticket exchange; EventSource
                        // cannot send the Authorization header on its reconnect.
                        .requestMatchers(
                                HttpMethod.GET, "/api/v1/farms/*/signals/stream"
                        ).permitAll()
                        .requestMatchers(
                                "/health"
                        ).permitAll()
                        // Prometheus scraping (sp-monitoring stack, NIX-126).
                        // Intranet-only: nginx does not forward /actuator
                        // (static try_files fallback returns 404).
                        .requestMatchers(
                                "/actuator/**"
                        ).permitAll()
                        // Public deployment descriptor for the login screen
                        // (license-mode badge renders before authentication).
                        .requestMatchers(
                                HttpMethod.GET, "/api/v1/deployment-info"
                        ).permitAll()
                        // NIX-191 first-certificate window: a fresh install has
                        // zero accounts, so enrollment and the first import must
                        // be reachable anonymously. The controller gates these
                        // to the window (zero admins + pending activation) and
                        // the Ed25519 signature gatekeeps what can be imported.
                        .requestMatchers(
                                HttpMethod.GET, "/api/v1/admin/deployment-license/enrollment"
                        ).permitAll()
                        .requestMatchers(
                                HttpMethod.POST, "/api/v1/admin/deployment-license"
                        ).permitAll()
                        .requestMatchers(
                                "/api/v1/open/**"
                        ).authenticated()
                        .anyRequest().authenticated()
                )
                .addFilterBefore(jwtAuthenticationFilter,
                        UsernamePasswordAuthenticationFilter.class)
                .addFilterAfter(apiKeyAuthFilter, JwtAuthenticationFilter.class)
                .exceptionHandling(ex -> ex
                    .authenticationEntryPoint((request, response, authException) -> {
                        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                        response.setContentType("application/json;charset=UTF-8");
                        String body = """
                            {"code":"AUTH_INVALID_TOKEN","message":"未认证，请先登录","requestId":"%s","data":null}"""
                            .formatted(UUID.randomUUID().toString());
                        response.getWriter().write(body);
                    })
                )
                .build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOriginPatterns(List.of(
                "http://localhost:*",
                "http://127.0.0.1:*",
                "http://172.22.1.123:*",
                // HTTPS intranet origins (#81 follow-up): the intranet web entry
                // moved to https://172.22.1.123:{18443|19443}; without these the
                // browser login POST is rejected with "Invalid CORS request"
                // (curl probes send no Origin and never caught it).
                "https://localhost:*",
                "https://127.0.0.1:*",
                "https://172.22.1.123:*",
                "https://livestock.hkttech.cn"
        ));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
