package com.jobradar.mysql;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@SpringBootConfiguration
@EnableAutoConfiguration
@EntityScan(basePackages = "com.jobradar.mysql")
@EnableJpaRepositories(basePackages = "com.jobradar.mysql")
@ComponentScan(
        basePackages = {
            "com.jobradar.mysql",
            "com.jobradar.identity",
            "com.jobradar.scheduling",
            "com.jobradar.collection",
            "com.jobradar.posting",
            "com.jobradar.analytics",
            "com.jobradar.subscription",
            "com.jobradar.notification"
        })
class MySqlTestApplication {

    @Bean
    Clock testClock() {
        return Clock.fixed(Instant.parse("2026-08-09T12:00:00Z"), ZoneOffset.UTC);
    }
}
