package com.jobradar.outbox;

public interface EventPublisher {

    void publish(EventEnvelope event);
}
