package com.jobradar.api;

import com.jobradar.deadletter.DeadLetterReplayPublisher;
import com.jobradar.deadletter.DeadLetterReplayService;
import com.jobradar.deadletter.DeadLetterRepository;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class DeadLetterApiConfiguration {

    @Bean
    DeadLetterReplayService deadLetterReplayService(
            DeadLetterRepository repository,
            DeadLetterReplayPublisher publisher,
            Clock clock) {
        return new DeadLetterReplayService(repository, publisher, clock);
    }
}
