package com.jobradar.collection;

import com.jobradar.company.SourceType;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class JobSourceAdapterRegistry {

    private final Map<SourceType, JobSourceAdapter> adapters;

    public JobSourceAdapterRegistry(List<JobSourceAdapter> adapters) {
        EnumMap<SourceType, JobSourceAdapter> indexed = new EnumMap<>(SourceType.class);
        for (JobSourceAdapter adapter : adapters) {
            JobSourceAdapter previous = indexed.put(adapter.supports(), adapter);
            if (previous != null) {
                throw new IllegalStateException("Multiple adapters support " + adapter.supports());
            }
        }
        this.adapters = Map.copyOf(indexed);
    }

    public JobSourceAdapter get(SourceType sourceType) {
        JobSourceAdapter adapter = adapters.get(sourceType);
        if (adapter == null) {
            throw new CollectionFailureException(
                    "ADAPTER_NOT_FOUND", "No adapter supports " + sourceType, false);
        }
        return adapter;
    }
}
