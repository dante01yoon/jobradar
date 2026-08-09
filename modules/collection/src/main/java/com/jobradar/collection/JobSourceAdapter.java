package com.jobradar.collection;

import com.jobradar.company.SourceType;

public interface JobSourceAdapter {

    SourceType supports();

    CollectionResult collect(CollectionRequest request);
}
