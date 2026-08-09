package com.jobradar.deadletter;

public interface DeadLetterReplayPublisher {

    void publish(String topic, String key, String payload);
}
