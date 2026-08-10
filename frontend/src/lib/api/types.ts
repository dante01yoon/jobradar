/**
 * Mirrors of the Spring API response records. Each type names the Java record it
 * comes from so a backend contract change has an obvious landing point here.
 */

/** `com.jobradar.api.ApiError` */
export type ApiErrorBody = {
  timestamp: string;
  status: number;
  code: string;
  message: string;
  path: string;
  correlationId: string;
};

/** `com.jobradar.posting.JobPostingStatus` */
export type JobPostingStatus = "OPEN" | "CLOSED";

/** `com.jobradar.api.JobPostingView` — MySQL canonical record */
export type JobPostingView = {
  id: number;
  companyId: number;
  title: string;
  description: string | null;
  location: string | null;
  careerMin: number | null;
  careerMax: number | null;
  employmentType: string | null;
  publishedAt: string | null;
  expiresAt: string | null;
  status: JobPostingStatus;
  postingVersion: number;
  createdAt: string;
  updatedAt: string;
};

/** `com.jobradar.search.PostingSearchHit` — Elasticsearch document */
export type PostingSearchHit = {
  id: number;
  companyId: number;
  title: string;
  description: string | null;
  location: string | null;
  careerMin: number | null;
  careerMax: number | null;
  employmentType: string | null;
  publishedAt: string | null;
  expiresAt: string | null;
  status: string;
  postingVersion: number;
  score: number;
};

/** `com.jobradar.search.PostingSearchResult` */
export type PostingSearchResult = {
  total: number;
  page: number;
  size: number;
  items: PostingSearchHit[];
};

/** `com.jobradar.api.CompanyView` */
export type CompanyView = {
  id: number;
  name: string;
  createdAt: string;
};

/** `com.jobradar.company.SourceType` */
export type SourceType = "FIXTURE" | "API" | "RSS" | "HTML" | "BROWSER";

/** `com.jobradar.api.JobSourceView` */
export type JobSourceView = {
  id: number;
  companyId: number;
  sourceType: SourceType;
  externalCompanyKey: string;
  configuration: Record<string, unknown>;
  enabled: boolean;
  crawlIntervalSeconds: number;
  nextCrawlAt: string | null;
  lastScheduledGeneration: number;
  lastAppliedGeneration: number;
  consecutiveFailures: number;
};

/** `com.jobradar.scheduling.CrawlRunStatus` */
export type CrawlRunStatus =
  | "REQUESTED"
  | "COLLECTING"
  | "COLLECTED_FULL"
  | "COLLECTED_PARTIAL"
  | "PROCESSING"
  | "PROCESSED"
  | "FAILED"
  | "STALE";

/** `com.jobradar.scheduling.CrawlResult` */
export type CrawlResult = "FULL_SUCCESS" | "PARTIAL_SUCCESS";

/** `com.jobradar.api.CrawlRunView` */
export type CrawlRunView = {
  id: number;
  jobSourceId: number;
  generation: number;
  correlationId: string | null;
  status: CrawlRunStatus;
  result: CrawlResult | null;
  itemCount: number;
  stagingCount: number;
  adapterVersion: string | null;
  errorCode: string | null;
  errorMessage: string | null;
  requestedAt: string | null;
  collectedAt: string | null;
  processedAt: string | null;
  updatedAt: string | null;
};

/** `com.jobradar.deadletter.DeadLetterStatus` */
export type DeadLetterStatus = "PENDING" | "REPLAYING" | "REPLAYED";

/** `com.jobradar.deadletter.DeadLetterEvent` */
export type DeadLetterEvent = {
  id: number;
  originalTopic: string;
  originalPartition: number;
  originalOffset: number;
  consumerGroup: string;
  eventId: string | null;
  messageKey: string | null;
  payload: string;
  exceptionClass: string;
  failureMessage: string | null;
  retryCount: number;
  status: DeadLetterStatus;
  replayClaimUntil: string | null;
  createdAt: string;
  replayedAt: string | null;
  version: number;
};

/** `com.jobradar.search.SearchReindexResult` */
export type SearchReindexResult = { targetIndex: string; indexedPostings: number };

/** `com.jobradar.analytics.SkillCount` */
export type SkillCount = { skill: string; count: number };

/** `com.jobradar.analytics.CareerLevelCount` — ENTRY | MID | SENIOR | MIXED | UNKNOWN */
export type CareerLevelCount = { level: string; count: number };

/** `com.jobradar.analytics.RegionCount` */
export type RegionCount = { region: string; count: number };

/** `com.jobradar.analytics.CompanyTrendPoint` — `date` is an ISO local date */
export type CompanyTrendPoint = {
  date: string;
  created: number;
  closed: number;
  reopened: number;
};
