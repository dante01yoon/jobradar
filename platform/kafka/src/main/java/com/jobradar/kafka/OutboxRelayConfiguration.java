package com.jobradar.kafka;

import com.jobradar.outbox.EventPublisher;
import com.jobradar.outbox.OutboxRelayService;
import com.jobradar.outbox.OutboxRepository;
import java.time.Clock;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OutboxRelayConfiguration {

    @Bean
    OutboxRelayService outboxRelayService(
            OutboxRepository repository,
            EventPublisher publisher,
            Clock clock,
            @Value("${jobradar.outbox.batch-size:100}") int batchSize,
            @Value("${jobradar.outbox.claim-lease:PT30S}") Duration claimLease,
            @Value("${jobradar.outbox.initial-backoff:PT1S}") Duration initialBackoff,
            @Value("${jobradar.outbox.maximum-backoff:PT5M}") Duration maximumBackoff) {
        return new OutboxRelayService(
                repository,
                publisher,
                clock,
                batchSize,
                claimLease,
                initialBackoff,
                maximumBackoff);
    }
}
