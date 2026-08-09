package com.jobradar.scheduling;

public record CrawlPrioritySignals(
        long recentPostings,
        long interestedUsers,
        long maximumRecentPostings,
        long maximumInterestedUsers) {

    public CrawlPrioritySignals {
        if (recentPostings < 0
                || interestedUsers < 0
                || maximumRecentPostings < 0
                || maximumInterestedUsers < 0
                || recentPostings > maximumRecentPostings
                || interestedUsers > maximumInterestedUsers) {
            throw new IllegalArgumentException("Crawl priority signals are invalid");
        }
    }

    public static CrawlPrioritySignals empty() {
        return new CrawlPrioritySignals(0, 0, 0, 0);
    }
}
