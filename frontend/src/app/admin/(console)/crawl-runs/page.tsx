import type { Metadata } from "next";
import Link from "next/link";
import { redirect } from "next/navigation";
import { useFormatter, useTranslations } from "next-intl";
import { getTranslations } from "next-intl/server";

import { LoadError } from "@/components/admin/load-error";
import { EmptyRow, Panel, TableScroll, Td, Th } from "@/components/admin/panel";
import { CrawlRunStatusPill } from "@/components/admin/status-pill";
import { requireAdminSession } from "@/lib/admin/auth";
import { firstFailure, isSessionExpired, settle, valueOr } from "@/lib/admin/load";
import { listCrawlRuns } from "@/lib/api/admin";
import type { CrawlRunView } from "@/lib/api/types";
import { EMPTY, formatDateTime } from "@/lib/format";
import type { RawSearchParams } from "@/lib/search-params";

export const dynamic = "force-dynamic";

export async function generateMetadata(): Promise<Metadata> {
  const t = await getTranslations("Metadata");
  return { title: t("adminCrawlRuns") };
}

/** The endpoint returns every run; the table shows the newest slice. */
const DISPLAY_LIMIT = 100;

/** Only the four statuses an operator triages by; the wording lives in messages. */
const FILTERS = [
  { value: "", labelKey: "filterAll" },
  { value: "FAILED", labelKey: "filterFailed" },
  { value: "PROCESSED", labelKey: "filterProcessed" },
  { value: "STALE", labelKey: "filterStale" },
] as const;

export default async function AdminCrawlRunsPage({
  searchParams,
}: {
  searchParams: Promise<RawSearchParams>;
}) {
  const session = await requireAdminSession("/admin/crawl-runs");
  const params = await searchParams;
  const rawStatus = params["status"];
  const status = typeof rawStatus === "string" ? rawStatus : (rawStatus?.[0] ?? "");

  const runs = await settle(() => listCrawlRuns(session));
  if (isSessionExpired([runs])) {
    redirect("/admin/login?reason=expired&next=%2Fadmin%2Fcrawl-runs");
  }

  const all = [...valueOr(runs, [])].sort((left, right) => right.id - left.id);
  const filtered = status === "" ? all : all.filter((run) => run.status === status);
  const failure = firstFailure([runs]);

  return (
    <>
      <Header />

      {failure !== undefined ? <LoadError error={failure} /> : null}

      <StatusFilters status={status} all={all} />

      <RunTable runs={filtered} />
    </>
  );
}

function Header() {
  const t = useTranslations("Admin.CrawlRuns");
  return (
    <header className="flex flex-col gap-1">
      <h1 className="text-xl font-semibold tracking-tight text-ink">{t("title")}</h1>
      <p className="text-sm text-ink-secondary">{t("subtitle")}</p>
    </header>
  );
}

function StatusFilters({ status, all }: { status: string; all: CrawlRunView[] }) {
  const t = useTranslations("Admin.CrawlRuns");
  const format = useFormatter();

  return (
    <nav aria-label={t("filterLabel")} className="flex flex-wrap gap-1">
      {FILTERS.map((filter) => {
        const active = status === filter.value;
        const count =
          filter.value === ""
            ? all.length
            : all.filter((run) => run.status === filter.value).length;
        return (
          <Link
            key={filter.labelKey}
            href={
              filter.value === "" ? "/admin/crawl-runs" : `/admin/crawl-runs?status=${filter.value}`
            }
            aria-current={active ? "page" : undefined}
            className={`rounded-lg border px-2.5 py-1 text-xs transition-colors ${
              active
                ? "border-transparent bg-accent font-medium text-accent-ink"
                : "border-hairline text-ink-secondary hover:bg-inset hover:text-ink"
            }`}
          >
            {t(filter.labelKey)} <span className="tabular-nums">{format.number(count)}</span>
          </Link>
        );
      })}
    </nav>
  );
}

function RunTable({ runs }: { runs: CrawlRunView[] }) {
  const t = useTranslations("Admin.CrawlRuns");
  const format = useFormatter();

  const shown = runs.slice(0, DISPLAY_LIMIT);

  return (
    <Panel
      title={t("panelTitle")}
      description={
        runs.length > DISPLAY_LIMIT
          ? t("panelDescriptionTruncated", { count: runs.length, limit: DISPLAY_LIMIT })
          : t("panelDescription", { count: runs.length })
      }
    >
      {shown.length === 0 ? (
        <EmptyRow>{t("empty")}</EmptyRow>
      ) : (
        <TableScroll>
          <table className="w-full border-collapse">
            <thead>
              <tr className="border-b border-hairline">
                <Th>{t("run")}</Th>
                <Th>{t("source")}</Th>
                <Th>{t("status")}</Th>
                <Th>{t("result")}</Th>
                <Th numeric>{t("collected")}</Th>
                <Th numeric>{t("staging")}</Th>
                <Th>{t("adapter")}</Th>
                <Th>{t("error")}</Th>
                <Th>{t("requestedProcessed")}</Th>
              </tr>
            </thead>
            <tbody>
              {shown.map((run) => (
                <tr key={run.id} className="border-b border-hairline last:border-0">
                  <Td mono>
                    #{run.id}
                    <br />
                    <span className="text-ink-muted">gen {run.generation}</span>
                  </Td>
                  <Td mono>#{run.jobSourceId}</Td>
                  <Td>
                    <CrawlRunStatusPill status={run.status} />
                  </Td>
                  <Td>{run.result ?? EMPTY}</Td>
                  <Td numeric>{format.number(run.itemCount)}</Td>
                  <Td numeric>{format.number(run.stagingCount)}</Td>
                  <Td mono>{run.adapterVersion ?? EMPTY}</Td>
                  <Td>
                    {run.errorCode === null ? (
                      EMPTY
                    ) : (
                      <div className="max-w-64">
                        <span className="font-medium text-critical">{run.errorCode}</span>
                        {run.errorMessage ? (
                          <p className="mt-0.5 break-words text-xs text-ink-muted">
                            {run.errorMessage}
                          </p>
                        ) : null}
                      </div>
                    )}
                  </Td>
                  <Td>
                    <span className="whitespace-nowrap">
                      {formatDateTime(format, run.requestedAt)}
                    </span>
                    <br />
                    <span className="whitespace-nowrap text-ink-muted">
                      {formatDateTime(format, run.processedAt)}
                    </span>
                  </Td>
                </tr>
              ))}
            </tbody>
          </table>
        </TableScroll>
      )}
    </Panel>
  );
}
