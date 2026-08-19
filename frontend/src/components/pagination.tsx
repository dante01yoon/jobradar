import { useFormatter, useTranslations } from "next-intl";

import { FilterLink } from "@/components/filter-link";
import type { SearchQuery } from "@/lib/api/postings";
import { MAX_SEARCH_WINDOW, lastReachablePage, searchHref } from "@/lib/search-params";

const WINDOW = 2;

export function Pagination({ query, total }: { query: SearchQuery; total: number }) {
  const t = useTranslations("Pagination");
  const format = useFormatter();

  const lastPage = lastReachablePage(total, query.size);
  if (lastPage <= 0) {
    return null;
  }

  const pages = pageWindow(query.page, lastPage);
  const truncated = Math.ceil(total / query.size) - 1 > lastPage;

  return (
    <nav aria-label={t("label")} className="flex flex-col items-center gap-2 pt-2">
      <ul className="flex flex-wrap items-center justify-center gap-1">
        <li>
          <Step
            query={query}
            page={query.page - 1}
            disabled={query.page === 0}
            label={t("previousPage")}
          >
            {t("previous")}
          </Step>
        </li>
        {pages.map((page, index) =>
          page === null ? (
            <li key={`gap-${index}`} aria-hidden="true" className="px-1 text-sm text-ink-muted">
              …
            </li>
          ) : (
            <li key={page}>
              <FilterLink
                href={searchHref(query, { page })}
                aria-label={t("page", { page: page + 1 })}
                aria-current={page === query.page ? "page" : undefined}
                className={`flex h-9 min-w-9 items-center justify-center rounded-lg px-2 text-sm tabular-nums transition-colors ${
                  page === query.page
                    ? "bg-accent font-semibold text-accent-ink"
                    : "border border-hairline text-ink-secondary hover:bg-inset hover:text-ink"
                }`}
              >
                {format.number(page + 1)}
              </FilterLink>
            </li>
          ),
        )}
        <li>
          <Step
            query={query}
            page={query.page + 1}
            disabled={query.page >= lastPage}
            label={t("nextPage")}
          >
            {t("next")}
          </Step>
        </li>
      </ul>
      {truncated ? (
        <p className="text-xs text-ink-muted">{t("truncated", { limit: MAX_SEARCH_WINDOW })}</p>
      ) : null}
    </nav>
  );
}

function Step({
  query,
  page,
  disabled,
  label,
  children,
}: {
  query: SearchQuery;
  page: number;
  disabled: boolean;
  label: string;
  children: React.ReactNode;
}) {
  const className =
    "flex h-9 items-center justify-center rounded-lg border border-hairline px-3 text-sm transition-colors";
  if (disabled) {
    return (
      <span aria-disabled="true" className={`${className} text-ink-muted opacity-50`}>
        {children}
      </span>
    );
  }
  return (
    <FilterLink
      href={searchHref(query, { page })}
      aria-label={label}
      className={`${className} text-ink-secondary hover:bg-inset hover:text-ink`}
    >
      {children}
    </FilterLink>
  );
}

/** First, last, and a window around the current page; `null` renders an ellipsis. */
function pageWindow(current: number, last: number): (number | null)[] {
  const pages = new Set<number>([0, last]);
  for (let page = current - WINDOW; page <= current + WINDOW; page += 1) {
    if (page >= 0 && page <= last) {
      pages.add(page);
    }
  }
  const sorted = [...pages].sort((left, right) => left - right);
  const result: (number | null)[] = [];
  let previous: number | null = null;
  for (const page of sorted) {
    if (previous !== null && page - previous > 1) {
      result.push(null);
    }
    result.push(page);
    previous = page;
  }
  return result;
}
