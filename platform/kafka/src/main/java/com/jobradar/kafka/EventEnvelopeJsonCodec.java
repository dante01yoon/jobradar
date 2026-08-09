package com.jobradar.kafka;

import com.jobradar.outbox.EventEnvelope;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Component
public class EventEnvelopeJsonCodec {

    private final ObjectMapper objectMapper;

    public EventEnvelopeJsonCodec(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public String encode(EventEnvelope event) {
        try {
            return objectMapper.writeValueAsString(event);
        } catch (JacksonException exception) {
            throw new IllegalArgumentException("Event cannot be serialized", exception);
        }
    }

    public EventEnvelope decode(String value) {
        try {
            return objectMapper.readValue(value, EventEnvelope.class);
        } catch (JacksonException exception) {
            throw new IllegalArgumentException("Event cannot be deserialized", exception);
        }
    }
}
