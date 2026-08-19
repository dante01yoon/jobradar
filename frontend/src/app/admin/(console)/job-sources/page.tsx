import type { Metadata } from "next";
import { redirect } from "next/navigation";
import { useFormatter, useTranslations } from "next-intl";
import { getTranslations } from "next-intl/server";

import { CrawlButton } from "@/components/admin/crawl-button";
import { JobSourceForm } from "@/components/admin/job-source-form";
import { LoadError } from "@/components/admin/load-error";
import { EmptyRow, Panel, TableScroll, Td, Th } from "@/components/admin/panel";
import { requireAdminSession } from "@/lib/admin/auth";
import { firstFailure, isSessionExpired, settle, valueOr } from "@/lib/admin/load";
import { listAdminCompanies, listJobSources } from "@/lib/api/admin";
import type { CompanyView, JobSourceView } from "@/lib/api/types";
import { companyLabel, formatDateTime } from "@/lib/format";

export const dynamic = "force-dynamic";

export async function generateMetadata(): Promise<Metadata> {
  const t = await getTranslations("Metadata");
  return { title: t("adminJobSources") };
}

export default async function AdminJobSourcesPage() {
  const session = await requireAdminSession("/admin/job-sources");

  const [companies, sources] = await Promise.all([
    settle(() => listAdminCompanies(session)),
    settle(() => listJobSources(session)),
  ]);
  if (isSessionExpired([companies, sources])) {
    redirect("/admin/login?reason=expired&next=%2Fadmin%2Fjob-sources");
  }

  const companyList = valueOr(companies, [] as CompanyView[]);
  const sourceList = valueOr(sources, []);
  const failure = firstFailure([companies, sources]);

  return (
    <>
      <Header />

      {failure !== undefined ? <LoadError error={failure} /> : null}

      <JobSourceForm
        companies={companyList.map((company) => ({ id: company.id, name: company.name }))}
      />

      <SourceTable sources={sourceList} companies={companyList} />

      <GenerationNote />
    </>
  );
}

function Header() {
  const t = useTranslations("Admin.JobSources");
  return (
    <header className="flex flex-col gap-1">
      <h1 className="text-xl font-semibold tracking-tight text-ink">{t("title")}</h1>
      <p className="text-sm text-ink-secondary">{t("subtitle")}</p>
    </header>
  );
}

function SourceTable({
  sources,
  companies,
}: {
  sources: JobSourceView[];
  companies: CompanyView[];
}) {
  const t = useTranslations("Admin.JobSources");
  const company = useTranslations("Company");
  const format = useFormatter();

  return (
    <Panel title={t("panelTitle")} description={t("panelDescription", { count: sources.length })}>
      {sources.length === 0 ? (
        <EmptyRow>{t("empty")}</EmptyRow>
      ) : (
        <TableScroll>
          <table className="w-full border-collapse">
            <thead>
              <tr className="border-b border-hairline">
                <Th>{t("source")}</Th>
                <Th>{t("company")}</Th>
                <Th>{t("type")}</Th>
                <Th>{t("configuration")}</Th>
                <Th numeric>{t("interval")}</Th>
                <Th>{t("nextCrawl")}</Th>
                <Th numeric>{t("generation")}</Th>
                <Th numeric>{t("consecutiveFailures")}</Th>
                <Th>{t("manualRun")}</Th>
              </tr>
            </thead>
            <tbody>
              {sources.map((source) => (
                <tr key={source.id} className="border-b border-hairline last:border-0">
                  <Td mono>
                    #{source.id}
                    <br />
                    <span className="text-ink-muted">{source.externalCompanyKey}</span>
                  </Td>
                  <Td>{companyLabel(company, source.companyId, companies)}</Td>
                  <Td>
                    {source.sourceType}
                    {source.enabled ? "" : t("disabled")}
                  </Td>
                  <Td mono>
                    <code className="block max-w-72 overflow-x-auto whitespace-pre">
                      {JSON.stringify(source.configuration)}
                    </code>
                  </Td>
                  <Td numeric>{format.number(source.crawlIntervalSeconds)}</Td>
                  <Td>{formatDateTime(format, source.nextCrawlAt)}</Td>
                  <Td numeric>
                    {source.lastAppliedGeneration} / {source.lastScheduledGeneration}
                  </Td>
                  <Td numeric>
                    {source.consecutiveFailures > 0 ? (
                      <span className="font-medium text-critical">
                        {source.consecutiveFailures}
                      </span>
                    ) : (
                      0
                    )}
                  </Td>
                  <Td>
                    <CrawlButton sourceId={source.id} />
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

function GenerationNote() {
  const t = useTranslations("Admin.JobSources");
  return (
    <p className="text-xs text-ink-muted">
      {t.rich("generationNote", { code: (chunks) => <code>{chunks}</code> })}
    </p>
  );
}
