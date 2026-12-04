package com.smartlivestock.datagen.application;

import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import java.lang.reflect.Method;
import java.util.Properties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.ClassPathResource;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.util.PropertyPlaceholderHelper;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class DataRetentionServiceTest {
    @Mock
    private EntityManager entityManager;

    private DataRetentionService service;

    @BeforeEach
    void setUp() {
        service = new DataRetentionService(entityManager);
        ReflectionTestUtils.setField(service, "retentionDays", 30);
    }

    @Test
    void purgeOldData_dropsAllTimeSeriesPartitionsAndDeletesLegacyRows() {
        when(entityManager.createNativeQuery(anyString())).thenAnswer(invocation -> {
            Query query = mock(Query.class);
            when(query.setParameter(anyString(), any())).thenReturn(query);
            when(query.executeUpdate()).thenReturn(0);
            return query;
        });

        service.purgeOldData();

        // One lookup per partitioned table on the purge list (the list grew
        // with livestock_movement_logs, issue #23): derive, never hardcode.
        verify(entityManager, times(DataRetentionService.PURGE_PARTITIONED_TABLES.length))
                .createNativeQuery(contains("pg_inherits"));
        assertThat(DataRetentionService.PURGE_PARTITIONED_TABLES).contains("livestock_movement_logs");
        verify(entityManager).createNativeQuery(contains("DELETE FROM gps_logs"));
        verify(entityManager).createNativeQuery(contains("DELETE FROM alert_read_status"));
        verify(entityManager).createNativeQuery(contains("DELETE FROM alerts"));
    }

    /**
     * Under the test profile the purge must stay off the scheduler: seed rows
     * are dated 2026-04-08, outside the retention window, so a scheduler-driven
     * purge deletes them mid-suite (master 44987c9f went red at 03:00:18 UTC on
     * 2026-12-04 with "farm 1 has seeded installations" empty).
     */
    @Test
    void purgeOldData_cronIsDisabledUnderTheTestProfile() throws NoSuchMethodException {
        YamlPropertiesFactoryBean yaml = new YamlPropertiesFactoryBean();
        yaml.setResources(new ClassPathResource("application-test.yml"));
        Properties testProfile = yaml.getObject();

        Method purge = DataRetentionService.class.getMethod("purgeOldData");
        String template = purge.getAnnotation(Scheduled.class).cron();

        String resolved = new PropertyPlaceholderHelper("${", "}", ":", true)
                .replacePlaceholders(template, testProfile::getProperty);

        assertThat(resolved).isEqualTo(Scheduled.CRON_DISABLED);
    }
}
