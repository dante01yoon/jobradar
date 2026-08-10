import "server-only";

import { apiFetch, ApiResponseError } from "@/lib/api/http";
import type {
  CompanyView,
  CrawlRunView,
  DeadLetterEvent,
  JobSourceView,
  SearchReindexResult,
  SourceType,
} from "@/lib/api/types";
import type { AdminSession } from "@/lib/admin/session";
import { AdminAuthError } from "@/lib/api/admin-error";

export { AdminAuthError };

async function callAdmin<T>(
  session: AdminSession,
  request: Parameters<typeof apiFetch>[0],
): Promise<T> {
  try {
    return await apiFetch<T>({ ...request, accessToken: session.accessToken });
  } catch (error) {
    if (error instanceof ApiResponseError && (error.status === 401 || error.status === 403)) {
      throw new AdminAuthError(error.status);
    }
    throw error;
  }
}

export function listAdminCompanies(session: AdminSession): Promise<CompanyView[]> {
  return callAdmin(session, { path: "/api/admin/companies" });
}

export function createCompany(session: AdminSession, name: string): Promise<CompanyView> {
  return callAdmin(session, {
    path: "/api/admin/companies",
    method: "POST",
    body: { name },
  });
}

export function listJobSources(session: AdminSession): Promise<JobSourceView[]> {
  return callAdmin(session, { path: "/api/admin/job-sources" });
}

export function createJobSource(
  session: AdminSession,
  input: {
    companyId: number;
    sourceType: SourceType;
    externalCompanyKey: string;
    configuration: Record<string, unknown>;
    crawlIntervalSeconds: number;
  },
): Promise<JobSourceView> {
  return callAdmin(session, {
    path: "/api/admin/job-sources",
    method: "POST",
    body: input,
  });
}

/** Queues a run now. The scheduler may already hold a newer generation. */
export function requestCrawl(session: AdminSession, sourceId: number): Promise<CrawlRunView> {
  return callAdmin(session, {
    path: `/api/admin/job-sources/${sourceId}/crawl`,
    method: "POST",
  });
}

export function listCrawlRuns(session: AdminSession): Promise<CrawlRunView[]> {
  return callAdmin(session, { path: "/api/admin/crawl-runs" });
}

export function listDeadLetters(session: AdminSession, limit: number): Promise<DeadLetterEvent[]> {
  return callAdmin(session, {
    path: "/api/v1/admin/dead-letters",
    query: { limit },
  });
}

/** Idempotent per event id — the backend leases the claim before publishing. */
export function replayDeadLetter(session: AdminSession, id: number): Promise<DeadLetterEvent> {
  return callAdmin(session, {
    path: `/api/v1/admin/dead-letters/${id}/replay`,
    method: "POST",
  });
}

/** Builds a new index and swaps the alias. Long-running; no partial reads. */
export function reindexSearch(session: AdminSession): Promise<SearchReindexResult> {
  return callAdmin(session, {
    path: "/api/v1/admin/search/reindex",
    method: "POST",
  });
}
