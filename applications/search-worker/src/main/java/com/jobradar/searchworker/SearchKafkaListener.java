package com.jobradar.searchworker;

import com.jobradar.kafka.EventEnvelopeJsonCodec;
import com.jobradar.search.ElasticsearchPostingService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class SearchKafkaListener {

    private final EventEnvelopeJsonCodec codec;
    private final ElasticsearchPostingService search;

    public SearchKafkaListener(EventEnvelopeJsonCodec codec, ElasticsearchPostingService search) {
        this.codec = codec;
        this.search = search;
    }

    @KafkaListener(
            topics = {
                "${jobradar.kafka.topics.posting-created:posting.created.v1}",
                "${jobradar.kafka.topics.posting-updated:posting.updated.v1}",
                "${jobradar.kafka.topics.posting-closed:posting.closed.v1}",
                "${jobradar.kafka.topics.posting-reopened:posting.reopened.v1}"
            },
            groupId = "${jobradar.kafka.consumer.search.group-id:jobradar-search}")
    public void consume(String value) {
        search.project(codec.decode(value));
    }
}
