package com.jobradar.api;

import com.jobradar.company.SourceType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.Map;

public record CreateJobSourceRequest(
        @Positive long companyId,
        @NotNull SourceType sourceType,
        @NotBlank @Size(max = 200) String externalCompanyKey,
        @NotNull Map<String, Object> configuration,
        @Positive long crawlIntervalSeconds) {}
