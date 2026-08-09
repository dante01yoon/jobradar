package com.jobradar.relay;

import com.jobradar.outbox.OutboxRelayService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class OutboxRelayPoller {

    private final OutboxRelayService relayService;
    private final String instanceId;

    public OutboxRelayPoller(
            OutboxRelayService relayService,
            @Value("${jobradar.outbox.instance-id:${HOSTNAME:local-relay}}") String instanceId) {
        this.relayService = relayService;
        this.instanceId = instanceId;
    }

    @Scheduled(fixedDelayString = "${jobradar.outbox.poll-interval:PT1S}")
    public void relayAvailable() {
        relayService.relayAvailable(instanceId);
    }
}
