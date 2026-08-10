import type { Metadata } from "next";
import { redirect } from "next/navigation";

import { CrawlButton } from "@/components/admin/crawl-button";
import { JobSourceForm } from "@/components/admin/job-source-form";
import { LoadError } from "@/components/admin/load-error";
import { EmptyRow, Panel, TableScroll, Td, Th } from "@/components/admin/panel";
import { requireAdminSession } from "@/lib/admin/auth";
import { firstFailure, isSessionExpired, settle, valueOr } from "@/lib/admin/load";
import { listAdminCompanies, listJobSources } from "@/lib/api/admin";
import type { CompanyView } from "@/lib/api/types";
import { formatDateTime, formatNumber } from "@/lib/format";

export const dynamic = "force-dynamic";
export const metadata: Metadata = { title: "출처" };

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
      <header className="flex flex-col gap-1">
        <h1 className="text-xl font-semibold tracking-tight text-ink">수집 출처</h1>
        <p className="text-sm text-ink-secondary">
          기업당 여러 출처를 둘 수 있습니다. 등록 즉시 스케줄러의 lease 대상이 됩니다.
        </p>
      </header>

      {failure !== undefined ? <LoadError error={failure} /> : null}

      <JobSourceForm
        companies={companyList.map((company) => ({ id: company.id, name: company.name }))}
      />

      <Panel title="등록된 출처" description={`${formatNumber(sourceList.length)}개`}>
        {sourceList.length === 0 ? (
          <EmptyRow>등록된 출처가 없습니다.</EmptyRow>
        ) : (
          <TableScroll>
            <table className="w-full border-collapse">
              <thead>
                <tr className="border-b border-hairline">
                  <Th>출처</Th>
                  <Th>기업</Th>
                  <Th>유형</Th>
                  <Th>configuration</Th>
                  <Th numeric>주기(초)</Th>
                  <Th>다음 수집</Th>
                  <Th numeric>generation</Th>
                  <Th numeric>연속 실패</Th>
                  <Th>수동 실행</Th>
                </tr>
              </thead>
              <tbody>
                {sourceList.map((source) => (
                  <tr key={source.id} className="border-b border-hairline last:border-0">
                    <Td mono>
                      #{source.id}
                      <br />
                      <span className="text-ink-muted">{source.externalCompanyKey}</span>
                    </Td>
                    <Td>
                      {companyList.find((company) => company.id === source.companyId)?.name ??
                        `기업 #${source.companyId}`}
                    </Td>
                    <Td>
                      {source.sourceType}
                      {source.enabled ? "" : " (비활성)"}
                    </Td>
                    <Td mono>
                      <code className="block max-w-72 overflow-x-auto whitespace-pre">
                        {JSON.stringify(source.configuration)}
                      </code>
                    </Td>
                    <Td numeric>{formatNumber(source.crawlIntervalSeconds)}</Td>
                    <Td>{formatDateTime(source.nextCrawlAt)}</Td>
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

      <p className="text-xs text-ink-muted">
        generation 열은 <code>적용됨 / 예약됨</code>입니다. 수동 실행 직후에는 스케줄러가 먼저
        가져간 generation 때문에 번호가 건너뛸 수 있으며, 늦게 끝난 과거 generation은 최신 상태를
        덮어쓰지 않습니다.
      </p>
    </>
  );
}
