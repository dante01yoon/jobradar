import "server-only";

import { apiFetch, ApiResponseError } from "./http";
import type { JobPostingView, PostingSearchResult } from "./types";

/** Elasticsearch's default `max_result_window`. `from + size` may not exceed it. */
export const MAX_SEARCH_WINDOW = 10_000;

/** `PostingSearchQuery` rejects anything outside this range. */
export const MAX_PAGE_SIZE = 100;

export type SearchQuery = {
  query?: string;
  companyId?: number;
  location?: string;
  careerMin?: number;
  careerMax?: number;
  status: string;
  page: number;
  size: number;
};

/** `GET /api/v1/job-postings` — Elasticsearch + Nori, Redis cache-aside. */
export function searchPostings(query: SearchQuery): Promise<PostingSearchResult> {
  return apiFetch<PostingSearchResult>({
    path: "/api/v1/job-postings",
    query: {
      query: query.query,
      companyId: query.companyId,
      location: query.location,
      careerMin: query.careerMin,
      careerMax: query.careerMax,
      status: query.status,
      page: query.page,
      size: query.size,
    },
  });
}

/**
 * `GET /api/postings` — the MySQL cursor list.
 *
 * Used as the degraded path when Elasticsearch answers `SEARCH_UNAVAILABLE`:
 * MySQL is the canonical store, so the site can still show postings when the
 * search index cannot be reached.
 */
export function listPostings(afterId: number, size: number): Promise<JobPostingView[]> {
  return apiFetch<JobPostingView[]>({
    path: "/api/postings",
    query: { afterId, size },
  });
}

/** `GET /api/v1/job-postings/{id}` — reads MySQL, not the index. */
export async function getPosting(id: number): Promise<JobPostingView | null> {
  try {
    return await apiFetch<JobPostingView>({ path: `/api/v1/job-postings/${id}` });
  } catch (error) {
    if (error instanceof ApiResponseError && error.status === 404) {
      return null;
    }
    throw error;
  }
}
