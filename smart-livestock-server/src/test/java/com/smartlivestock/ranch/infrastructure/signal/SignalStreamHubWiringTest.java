package com.smartlivestock.ranch.infrastructure.signal;

import com.smartlivestock.ranch.application.signal.SignalRevisionService;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Wiring regression test: {@link SignalStreamHub} is a Spring {@code @Component}
 * with two constructors (public wiring entry point + package-private test seam).
 * With multiple constructors and no {@code @Autowired} marker on either, the
 * container falls back to a no-arg constructor and application startup fails -
 * this test guards the explicit annotation on the wiring constructor by letting
 * the container resolve the bean class for real.
 */
class SignalStreamHubWiringTest {

    @Test
    void hubIsInstantiableThroughSpringContext() {
        try (AnnotationConfigApplicationContext ctx = new AnnotationConfigApplicationContext()) {
            ctx.getEnvironment().getPropertySources().addFirst(new MapPropertySource(
                    "test", Map.of("signal.stream.max-connections-per-user-farm", "5")));
            ctx.registerBean(SignalRevisionService.class, () -> Mockito.mock(SignalRevisionService.class));
            ctx.register(SignalStreamHub.class);
            ctx.refresh();

            SignalStreamHub hub = ctx.getBean(SignalStreamHub.class);
            assertThat(hub).isNotNull();
            // Side-effect-free read to prove the bean is functional, not just present.
            assertThat(hub.countUserFarmConnections(1L, 1L)).isZero();
        }
    }
}
