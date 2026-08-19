import type { Metadata } from "next";
import Link from "next/link";
import { redirect } from "next/navigation";
import { useFormatter, useTranslations } from "next-intl";
import { getTranslations } from "next-intl/server";

import { EmptyRow, Panel, TableScroll, Td, Th } from "@/components/admin/panel";
import { CrawlRunStatusPill } from "@/components/admin/status-pill";
import { LoadError } from "@/components/admin/load-error";
import { StatTile } from "@/components/stat-tile";
import { requireAdminSession } from "@/lib/admin/auth";
import { firstFailure, isSessionExpired, settle, valueOr } from "@/lib/admin/load";
import { listAdminCompanies, listCrawlRuns, listDeadLetters, listJobSources } from "@/lib/api/admin";
import type { CompanyView, CrawlRunView, JobSourceView } from "@/lib/api/types";
import { companyLabel, formatDateTime, formatRelative } from "@/lib/format";

export const dynamic = "force-dynamic";

export async function generateMetadata(): Promise<Metadata> {
  const t = await getTranslations("Metadata");
  return { title: t("adminDashboard") };
}

export default async function AdminDashboardPage() {
  const session = await requireAdminSession("/admin");

  const [companies, sources, runs, deadLetters] = await Promise.all([
    settle(() => listAdminCompanies(session)),
    settle(() => listJobSources(session)),
    settle(() => listCrawlRuns(session)),
    settle(() => listDeadLetters(session, 100)),
  ]);
  if (isSessionExpired([companies, sources, runs, deadLetters])) {
    redirect("/admin/login?reason=expired&next=%2Fadmin");
  }

  const companyList = valueOr(companies, [] as CompanyView[]);
  const sourceList = valueOr(sources, []);
  const runList = valueOr(runs, []);
  const dlqList = valueOr(deadLetters, []);
  const failure = firstFailure([companies, sources, runs, deadLetters]);

  return (
    <>
      <Header />

      {failure !== undefined ? <LoadError error={failure} /> : null}

      <Summary
        companyCount={companyList.length}
        sourceList={sourceList}
        runList={runList}
        dlqPending={dlqList.filter((event) => event.status !== "REPLAYED").length}
        dlqFetched={dlqList.length}
      />

      <TroubledSources sources={sourceList} companies={companyList} />
      <RecentRuns runs={runList} />
    </>
  );
}

function Header() {
  const t = useTranslations("Admin.Dashboard");
  return (
    <header className="flex flex-col gap-1">
      <h1 className="text-xl font-semibold tracking-tight text-ink">{t("title")}</h1>
      <p className="text-sm text-ink-secondary">{t("subtitle")}</p>
    </header>
  );
}

function Summary({
  companyCount,
  sourceList,
  runList,
  dlqPending,
  dlqFetched,
}: {
  companyCount: number;
  sourceList: JobSourceView[];
  runList: CrawlRunView[];
  dlqPending: number;
  dlqFetched: number;
}) {
  const t = useTranslations("Admin.Dashboard");
  const format = useFormatter();

  const troubled = sourceList.filter((source) => source.consecutiveFailures > 0).length;
  const failedRuns = runList.filter((run) => run.status === "FAILED").length;

  return (
    <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
      <StatTile
        label={t("companies")}
        value={format.number(companyCount)}
        hint={t("companiesHint")}
      />
      <StatTile
        label={t("sources")}
        value={format.number(sourceList.length)}
        hint={t("sourcesHint", { count: troubled })}
      />
      <StatTile
        label={t("failedRuns")}
        value={format.number(failedRuns)}
        hint={t("failedRunsHint", { count: runList.length })}
      />
      <StatTile
        label={t("pendingDlq")}
        value={format.number(dlqPending)}
        hint={t("pendingDlqHint", { count: dlqFetched })}
      />
    </div>
  );
}

function TroubledSources({
  sources,
  companies,
}: {
  sources: JobSourceView[];
  companies: CompanyView[];
}) {
  const t = useTranslations("Admin.Dashboard");
  const columns = useTranslations("Admin.JobSources");
  const company = useTranslations("Company");
  const format = useFormatter();

  const troubled = sources.filter((source) => source.consecutiveFailures > 0);
  if (troubled.length === 0) {
    return null;
  }

  return (
    <Panel
      title={t("troubledTitle")}
      description={t("troubledDescription")}
      action={
        <Link
          href="/admin/job-sources"
          className="text-xs font-medium text-accent underline-offset-4 hover:underline"
        >
          {t("manageSources")}
        </Link>
      }
    >
      <TableScroll>
        <table className="w-full border-collapse">
          <thead>
            <tr className="border-b border-hairline">
              <Th>{columns("source")}</Th>
              <Th>{columns("company")}</Th>
              <Th>{columns("type")}</Th>
              <Th numeric>{columns("consecutiveFailures")}</Th>
              <Th>{columns("nextCrawl")}</Th>
            </tr>
          </thead>
          <tbody>
            {troubled.map((source) => (
              <tr key={source.id} className="border-b border-hairline last:border-0">
                <Td mono>#{source.id} {source.externalCompanyKey}</Td>
                <Td>{companyLabel(company, source.companyId, companies)}</Td>
                <Td>{source.sourceType}</Td>
                <Td numeric>
                  <span className="font-medium text-critical">{source.consecutiveFailures}</span>
                </Td>
                <Td>{formatDateTime(format, source.nextCrawlAt)}</Td>
              </tr>
            ))}
          </tbody>
        </table>
      </TableScroll>
    </Panel>
  );
}

function RecentRuns({ runs }: { runs: CrawlRunView[] }) {
  const t = useTranslations("Admin.Dashboard");
  const columns = useTranslations("Admin.CrawlRuns");
  const format = useFormatter();

  return (
    <Panel
      title={t("recentTitle")}
      description={t("recentDescription")}
      action={
        <Link
          href="/admin/crawl-runs"
          className="text-xs font-medium text-accent underline-offset-4 hover:underline"
        >
          {t("viewAll")}
        </Link>
      }
    >
      {runs.length === 0 ? (
        <EmptyRow>{t("recentEmpty")}</EmptyRow>
      ) : (
        <TableScroll>
          <table className="w-full border-collapse">
            <thead>
              <tr className="border-b border-hairline">
                <Th>{columns("run")}</Th>
                <Th>{columns("source")}</Th>
                <Th>{columns("status")}</Th>
                <Th numeric>{columns("collected")}</Th>
                <Th numeric>{columns("staging")}</Th>
                <Th>{columns("requested")}</Th>
              </tr>
            </thead>
            <tbody>
              {[...runs]
                .sort((left, right) => right.id - left.id)
                .slice(0, 8)
                .map((run) => (
                  <tr key={run.id} className="border-b border-hairline last:border-0">
                    <Td mono>#{run.id} · gen {run.generation}</Td>
                    <Td mono>#{run.jobSourceId}</Td>
                    <Td>
                      <CrawlRunStatusPill status={run.status} />
                    </Td>
                    <Td numeric>{format.number(run.itemCount)}</Td>
                    <Td numeric>{format.number(run.stagingCount)}</Td>
                    <Td>
                      {formatRelative(format, run.requestedAt) ??
                        formatDateTime(format, run.requestedAt)}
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
