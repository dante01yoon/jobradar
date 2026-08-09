package com.jobradar.kafka;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.ExponentialBackOffWithMaxRetries;

@Configuration
public class KafkaConsumerErrorConfiguration {

    @Bean
    DefaultErrorHandler jobradarKafkaErrorHandler(
            PersistingDeadLetterRecoverer recoverer,
            @Value("${jobradar.kafka.retry.max-retries:3}") int maxRetries,
            @Value("${jobradar.kafka.retry.initial-interval-ms:1000}") long initialInterval,
            @Value("${jobradar.kafka.retry.max-interval-ms:10000}") long maxInterval) {
        if (maxRetries < 0 || initialInterval < 1 || maxInterval < initialInterval) {
            throw new IllegalArgumentException("Kafka retry configuration is invalid");
        }
        ExponentialBackOffWithMaxRetries backOff =
                new ExponentialBackOffWithMaxRetries(maxRetries);
        backOff.setInitialInterval(initialInterval);
        backOff.setMultiplier(2.0);
        backOff.setMaxInterval(maxInterval);
        DefaultErrorHandler handler = new DefaultErrorHandler(recoverer, backOff);
        handler.setCommitRecovered(true);
        return handler;
    }
}
