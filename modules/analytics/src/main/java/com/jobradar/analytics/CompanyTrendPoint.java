package com.jobradar.analytics;

import java.time.LocalDate;

public record CompanyTrendPoint(
        LocalDate date, long created, long closed, long reopened) {}
