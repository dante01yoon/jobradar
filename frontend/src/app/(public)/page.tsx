import { useTranslations } from "next-intl";

import { regions } from "@/lib/api/analytics";
import { listCompanies, type CompanyOption } from "@/lib/api/companies";
import { describeApiError, type ErrorNotice } from "@/lib/api/describe-error";
import { ApiResponseError } from "@/lib/api/http";
import { listPostings, searchPostings, type SearchQuery } from "@/lib/api/postings";
import type { JobPostingView, PostingSearchResult } from "@/lib/api/types";
import { parseSearchQuery, readInteger, type RawSearchParams } from "@/lib/search-params";

import { FilterNavigationProvider, PendingRegion } from "@/components/filter-navigation";
import { Notice } from "@/components/notice";
import { Pagination } from "@/components/pagination";
import { PostingCard, toSummary } from "@/components/posting-card";
import { SearchFilters } from "@/components/search-filters";

export const dynamic = "force-dynamic";

type SearchOutcome =
  | { kind: "ok"; result: PostingSearchResult }
  | {
      kind: "fallback";
      notice: ErrorNotice;
      postings: JobPostingView[];
      nextAfterId: number | null;
    }
  | { kind: "error"; notice: ErrorNotice };

export default async function SearchPage({
  searchParams,
}: {
  searchParams: Promise<RawSearchParams>;
}) {
  const params = await searchParams;
  const query = parseSearchQuery(params);
  const afterId = readInteger(params, "afterId") ?? 0;

  const [locations, companies, outcome] = await Promise.all([
    loadLocations(),
    listCompanies(),
    runSearch(query, afterId),
  ]);

  return (
    <FilterNavigationProvider>
      <div className="mx-auto flex max-w-6xl flex-col gap-4 px-4 py-6 sm:py-8">
        <Header />

        <SearchFilters query={query} locations={locations} companies={companies} />

        <PendingRegion className="flex flex-col gap-4">
          <Results outcome={outcome} query={query} companies={companies} />
        </PendingRegion>
      </div>
    </FilterNavigationProvider>
  );
}

function Header() {
  const t = useTranslations("Search");
  return (
    <header className="flex flex-col gap-1">
      <h1 className="text-xl font-semibold tracking-tight text-ink sm:text-2xl">{t("title")}</h1>
      <p className="text-sm text-ink-secondary">{t("subtitle")}</p>
    </header>
  );
}

function Results({
  outcome,
  query,
  companies,
}: {
  outcome: SearchOutcome;
  query: SearchQuery;
  companies: CompanyOption[];
}) {
  const t = useTranslations("Search");

  if (outcome.kind === "error") {
    return <ErrorPanel notice={outcome.notice} />;
  }

  if (outcome.kind === "fallback") {
    return (
      <>
        <Notice tone={outcome.notice.tone} title={outcome.notice.title}>
          <p>{outcome.notice.detail}</p>
          <p className="mt-1">{t("fallbackDetail")}</p>
          <CorrelationId value={outcome.notice.correlationId} />
        </Notice>
        {outcome.postings.length === 0 ? (
          <EmptyPanel title={t("fallbackEmptyTitle")} description={t("fallbackEmptyDetail")} />
        ) : (
          <>
            <ul className="flex flex-col gap-3">
              {outcome.postings.map((posting) => (
                <PostingCard key={posting.id} posting={toSummary(posting)} companies={companies} />
              ))}
            </ul>
            {outcome.nextAfterId !== null ? (
              <div className="flex justify-center pt-2">
                <a
                  href={`/?afterId=${outcome.nextAfterId}`}
                  className="rounded-lg border border-hairline px-4 py-2 text-sm text-ink-secondary transition-colors hover:bg-inset hover:text-ink"
                >
                  {t("nextBatch", { size: query.size })}
                </a>
              </div>
            ) : null}
          </>
        )}
      </>
    );
  }

  const { result } = outcome;
  if (result.total === 0) {
    return <EmptyPanel title={t("noResultsTitle")} description={t("noResultsDetail")} />;
  }

  return (
    <>
      <p className="text-sm text-ink-secondary">
        {t.rich("total", {
          total: result.total,
          page: result.page + 1,
          strong: (chunks) => <strong className="font-semibold text-ink">{chunks}</strong>,
        })}
      </p>
      <ul className="flex flex-col gap-3">
        {result.items.map((hit) => (
          <PostingCard key={hit.id} posting={toSummary(hit)} companies={companies} />
        ))}
      </ul>
      <Pagination query={query} total={result.total} />
    </>
  );
}

function ErrorPanel({ notice }: { notice: ErrorNotice }) {
  return (
    <Notice tone={notice.tone} title={notice.title}>
      <p>{notice.detail}</p>
      <CorrelationId value={notice.correlationId} />
    </Notice>
  );
}

function CorrelationId({ value }: { value: string | null }) {
  const t = useTranslations("Common");
  if (!value) return null;
  return (
    <p className="mt-1 text-xs text-ink-muted">
      {t("correlationId")} <code className="tabular-nums">{value}</code>
    </p>
  );
}

function EmptyPanel({ title, description }: { title: string; description: string }) {
  return (
    <div className="jr-card flex flex-col items-center gap-1 px-6 py-14 text-center">
      <p className="text-sm font-medium text-ink">{title}</p>
      <p className="text-sm text-ink-muted">{description}</p>
    </div>
  );
}

/**
 * The index filters `location.keyword` by exact term, so the picker is built from
 * the analytics regions — the same trimmed `location` values the postings carry.
 * `UNKNOWN` is the aggregate's placeholder for a blank location, not a place.
 */
async function loadLocations(): Promise<string[]> {
  try {
    const counts = await regions(100);
    return counts.map((entry) => entry.region).filter((region) => region !== "UNKNOWN");
  } catch {
    // A missing picker degrades one filter; it must never take down the page.
    return [];
  }
}

async function runSearch(query: SearchQuery, afterId: number): Promise<SearchOutcome> {
  try {
    return { kind: "ok", result: await searchPostings(query) };
  } catch (error) {
    const notice = await describeApiError(error);
    const searchDown = error instanceof ApiResponseError && error.code === "SEARCH_UNAVAILABLE";
    if (!searchDown) {
      return { kind: "error", notice };
    }
    // MySQL is the canonical store, so the site can still list postings while the
    // search index is unreachable.
    try {
      const postings = await listPostings(afterId, query.size);
      const lastId = postings.at(-1)?.id ?? null;
      const hasMore =
        postings.length === query.size && lastId !== null && (await hasPostingAfter(lastId));
      return { kind: "fallback", notice, postings, nextAfterId: hasMore ? lastId : null };
    } catch (fallbackError) {
      return { kind: "error", notice: await describeApiError(fallbackError) };
    }
  }
}

/** Cursor lists have no total, so "is there a next page" is one extra lookup. */
async function hasPostingAfter(afterId: number): Promise<boolean> {
  try {
    return (await listPostings(afterId, 1)).length > 0;
  } catch {
    return false;
  }
}
