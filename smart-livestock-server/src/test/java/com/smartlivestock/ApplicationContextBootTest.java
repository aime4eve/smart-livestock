package com.smartlivestock;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.annotation.DirtiesContext;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Boots the whole application context against a fresh database. The test
 * profile's {@code jdbc:tc:} datasource starts a PostgreSQL container and
 * runs the full Flyway chain, so a green run proves that every migration
 * applies on an empty database and that every bean wires — the failure
 * mode unit tests cannot see (a constructor dependency that is not a bean,
 * or a mapping Hibernate rejects at startup).
 * <p>
 * Lives outside the {@code integration} package on purpose: the CI-equivalent
 * remote test set runs every Testcontainers class outside that package, so
 * this is the per-change context-startup evidence required by AGENTS §5b.
 * Machines without Docker skip it.
 * <p>
 * The context is closed as soon as this class is done ({@link DirtiesContext}
 * AFTER_CLASS). Left in the context cache it kept every scheduler and
 * connection pool of the live application alive until the worker exited,
 * which exhausted the default 512 MB test-worker heap during a full run
 * (2026-12-26: OutOfMemoryError across the Hikari and scheduler threads).
 */
// A web environment is required (some controllers inject the request-scoped
// HttpServletRequest) but no server is started: MOCK keeps Tomcat out of the
// test worker.
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class ApplicationContextBootTest {

    // Same Redis sidecar as the journey tests: login throttling and the rate
    // limiter are Redis-backed since #51.
    @Container
    static GenericContainer<?> redis = new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);

    @DynamicPropertySource
    static void redisProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.data.redis.host", redis::getHost);
        registry.add("spring.data.redis.port", () -> redis.getMappedPort(6379));
        registry.add("spring.data.redis.password", () -> "");
    }

    @Test
    void applicationContextBoots(@Autowired ApplicationContext context) {
        assertThat(context).isNotNull();
    }
}
