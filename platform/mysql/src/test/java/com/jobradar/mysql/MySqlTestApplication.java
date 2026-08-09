package com.jobradar.mysql;

import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@SpringBootConfiguration
@EnableAutoConfiguration
@EntityScan(basePackages = "com.jobradar.mysql")
@EnableJpaRepositories(basePackages = "com.jobradar.mysql")
@ComponentScan(basePackages = "com.jobradar.mysql")
class MySqlTestApplication {}
