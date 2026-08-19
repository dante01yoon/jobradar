import type { SearchQuery } from "@/lib/api/postings";

/** Next hands route params in as `string | string[] | undefined`. */
export type RawSearchParams = Record<string, string | string[] | undefined>;

/** Elasticsearch's default `max_result_window`: `from + size` may not exceed it. */
export const MAX_SEARCH_WINDOW = 10_000;

export const PAGE_SIZE_OPTIONS = [10, 20, 50] as const;
export const DEFAULT_PAGE_SIZE = 20;

/**
 * The status filter values, in display order. The empty string is "any status",
 * which the API expresses by omitting the parameter. Labels live in the `Status`
 * message namespace — `""` reads as `ALL` there, since a key cannot be empty.
 */
export const STATUS_OPTIONS = ["OPEN", "CLOSED", ""] as const;

export type StatusOption = (typeof STATUS_OPTIONS)[number];

export function statusLabelKey(status: StatusOption): "OPEN" | "CLOSED" | "ALL" {
  return status === "" ? "ALL" : status;
}

function first(params: RawSearchParams, key: string): string | undefined {
  const value = params[key];
  const single = Array.isArray(value) ? value[0] : value;
  const trimmed = single?.trim();
  return trimmed === "" ? undefined : trimmed;
}

export function readText(params: RawSearchParams, key: string): string | undefined {
  return first(params, key);
}

/** Returns undefined for anything that is not a non-negative integer. */
export function readInteger(params: RawSearchParams, key: string): number | undefined {
  const raw = first(params, key);
  if (raw === undefined) return undefined;
  const parsed = Number(raw);
  return Number.isInteger(parsed) && parsed >= 0 ? parsed : undefined;
}

/**
 * Builds the query the API will accept. Everything is clamped here rather than
 * trusted, because `PostingSearchQuery` throws (400) on out-of-range values and a
 * hand-edited URL should degrade to a sane page, not an error screen.
 */
export function parseSearchQuery(params: RawSearchParams): SearchQuery {
  const sizeCandidate = readInteger(params, "size") ?? DEFAULT_PAGE_SIZE;
  const size = PAGE_SIZE_OPTIONS.includes(sizeCandidate as (typeof PAGE_SIZE_OPTIONS)[number])
    ? sizeCandidate
    : DEFAULT_PAGE_SIZE;

  const statusRaw = params["status"];
  const statusValue = Array.isArray(statusRaw) ? statusRaw[0] : statusRaw;
  const status =
    statusValue !== undefined && STATUS_OPTIONS.some((option) => option === statusValue)
      ? statusValue
      : "OPEN";

  const careerMin = readInteger(params, "careerMin");
  const careerMax = readInteger(params, "careerMax");

  return {
    query: readText(params, "q"),
    companyId: readInteger(params, "companyId") || undefined,
    location: readText(params, "location"),
    // A reversed range returns nothing at all; swap it instead of showing zero hits.
    careerMin: careerMin !== undefined && careerMax !== undefined ? Math.min(careerMin, careerMax) : careerMin,
    careerMax: careerMin !== undefined && careerMax !== undefined ? Math.max(careerMin, careerMax) : careerMax,
    status,
    page: clampPage(readInteger(params, "page") ?? 0, size),
    size,
  };
}

/** Keeps `from + size` inside the index window so deep links cannot 500. */
export function clampPage(page: number, size: number): number {
  return Math.min(page, Math.max(0, Math.floor(MAX_SEARCH_WINDOW / size) - 1));
}

export function lastReachablePage(total: number, size: number): number {
  return clampPage(Math.max(0, Math.ceil(total / size) - 1), size);
}

/** Serialises a query back into a URL, dropping defaults so links stay readable. */
export function searchHref(query: SearchQuery, overrides: Partial<SearchQuery> = {}): string {
  const merged = { ...query, ...overrides };
  const params = new URLSearchParams();
  if (merged.query) params.set("q", merged.query);
  if (merged.companyId) params.set("companyId", String(merged.companyId));
  if (merged.location) params.set("location", merged.location);
  if (merged.careerMin !== undefined) params.set("careerMin", String(merged.careerMin));
  if (merged.careerMax !== undefined) params.set("careerMax", String(merged.careerMax));
  if (merged.status !== "OPEN") params.set("status", merged.status);
  if (merged.size !== DEFAULT_PAGE_SIZE) params.set("size", String(merged.size));
  if (merged.page > 0) params.set("page", String(merged.page));
  const queryString = params.toString();
  return queryString === "" ? "/" : `/?${queryString}`;
}

export function hasActiveFilters(query: SearchQuery): boolean {
  return Boolean(
    query.query ||
      query.companyId ||
      query.location ||
      query.careerMin !== undefined ||
      query.careerMax !== undefined ||
      query.status !== "OPEN",
  );
}
