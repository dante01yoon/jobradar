package com.jobradar.collectorworker;

import static org.assertj.core.api.Assertions.assertThat;

import com.jobradar.CollectorWorkerApplication;
import com.jobradar.collection.JobSourceAdapterRegistry;
import com.jobradar.company.SourceType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(
        classes = CollectorWorkerApplication.class,
        properties = "spring.kafka.listener.auto-startup=false")
class CollectorWorkerContextIntegrationTest {

    @Container
    static final MySQLContainer MYSQL = new MySQLContainer("mysql:8.4.10")
            .withDatabaseName("jobradar")
            .withUsername("jobradar")
            .withPassword("jobradar-test");

    @DynamicPropertySource
    static void mysqlProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
        registry.add("spring.datasource.driver-class-name", MYSQL::getDriverClassName);
    }

    @Autowired
    JobSourceAdapterRegistry adapters;

    @Test
    void wiresAllImplementedAdaptersAndPersistence() {
        assertThat(adapters.get(SourceType.FIXTURE)).isNotNull();
        assertThat(adapters.get(SourceType.API)).isNotNull();
        assertThat(adapters.get(SourceType.RSS)).isNotNull();
        assertThat(adapters.get(SourceType.HTML)).isNotNull();
    }
}
