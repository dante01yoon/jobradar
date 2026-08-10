import type { Metadata } from "next";
import Link from "next/link";
import { redirect } from "next/navigation";

import { EmptyRow, Panel, TableScroll, Td, Th } from "@/components/admin/panel";
import { CrawlRunStatusPill } from "@/components/admin/status-pill";
import { LoadError } from "@/components/admin/load-error";
import { StatTile } from "@/components/stat-tile";
import { requireAdminSession } from "@/lib/admin/auth";
import { firstFailure, isSessionExpired, settle, valueOr } from "@/lib/admin/load";
import { listAdminCompanies, listCrawlRuns, listDeadLetters, listJobSources } from "@/lib/api/admin";
import type { CompanyView } from "@/lib/api/types";
import { formatDateTime, formatNumber, formatRelative } from "@/lib/format";

export const dynamic = "force-dynamic";
export const metadata: Metadata = { title: "대시보드" };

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

  const failedRuns = runList.filter((run) => run.status === "FAILED");
  const pendingDlq = dlqList.filter((event) => event.status !== "REPLAYED");
  const troubledSources = sourceList.filter((source) => source.consecutiveFailures > 0);
  const failure = firstFailure([companies, sources, runs, deadLetters]);

  return (
    <>
      <header className="flex flex-col gap-1">
        <h1 className="text-xl font-semibold tracking-tight text-ink">대시보드</h1>
        <p className="text-sm text-ink-secondary">
          수집 파이프라인의 현재 상태입니다. 숫자는 조회 시점 기준입니다.
        </p>
      </header>

      {failure !== undefined ? <LoadError error={failure} /> : null}

      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <StatTile label="등록 기업" value={formatNumber(companyList.length)} hint="관리자 등록 기준" />
        <StatTile
          label="수집 출처"
          value={formatNumber(sourceList.length)}
          hint={`실패 누적 ${formatNumber(troubledSources.length)}건`}
        />
        <StatTile
          label="실패한 수집"
          value={formatNumber(failedRuns.length)}
          hint={`전체 ${formatNumber(runList.length)}회 중`}
        />
        <StatTile
          label="DLQ 대기"
          value={formatNumber(pendingDlq.length)}
          hint={`조회한 ${formatNumber(dlqList.length)}건 중`}
        />
      </div>

      {troubledSources.length > 0 ? (
        <Panel
          title="연속 실패 중인 출처"
          description="스케줄러가 백오프를 적용합니다. 설정과 외부 출처 상태를 먼저 확인하세요."
          action={
            <Link
              href="/admin/job-sources"
              className="text-xs font-medium text-accent underline-offset-4 hover:underline"
            >
              출처 관리
            </Link>
          }
        >
          <TableScroll>
            <table className="w-full border-collapse">
              <thead>
                <tr className="border-b border-hairline">
                  <Th>출처</Th>
                  <Th>기업</Th>
                  <Th>유형</Th>
                  <Th numeric>연속 실패</Th>
                  <Th>다음 수집</Th>
                </tr>
              </thead>
              <tbody>
                {troubledSources.map((source) => (
                  <tr key={source.id} className="border-b border-hairline last:border-0">
                    <Td mono>#{source.id} {source.externalCompanyKey}</Td>
                    <Td>{companyName(companyList, source.companyId)}</Td>
                    <Td>{source.sourceType}</Td>
                    <Td numeric>
                      <span className="font-medium text-critical">{source.consecutiveFailures}</span>
                    </Td>
                    <Td>{formatDateTime(source.nextCrawlAt)}</Td>
                  </tr>
                ))}
              </tbody>
            </table>
          </TableScroll>
        </Panel>
      ) : null}

      <Panel
        title="최근 수집 이력"
        description="generation은 출처별로 단조 증가하며, 늦게 끝난 과거 generation은 최신 상태를 덮지 않습니다."
        action={
          <Link
            href="/admin/crawl-runs"
            className="text-xs font-medium text-accent underline-offset-4 hover:underline"
          >
            전체 보기
          </Link>
        }
      >
        {runList.length === 0 ? (
          <EmptyRow>아직 수집 실행 기록이 없습니다.</EmptyRow>
        ) : (
          <TableScroll>
            <table className="w-full border-collapse">
              <thead>
                <tr className="border-b border-hairline">
                  <Th>Run</Th>
                  <Th>출처</Th>
                  <Th>상태</Th>
                  <Th numeric>수집</Th>
                  <Th numeric>staging</Th>
                  <Th>요청</Th>
                </tr>
              </thead>
              <tbody>
                {[...runList]
                  .sort((left, right) => right.id - left.id)
                  .slice(0, 8)
                  .map((run) => (
                    <tr key={run.id} className="border-b border-hairline last:border-0">
                      <Td mono>#{run.id} · gen {run.generation}</Td>
                      <Td mono>#{run.jobSourceId}</Td>
                      <Td>
                        <CrawlRunStatusPill status={run.status} />
                      </Td>
                      <Td numeric>{formatNumber(run.itemCount)}</Td>
                      <Td numeric>{formatNumber(run.stagingCount)}</Td>
                      <Td>{formatRelative(run.requestedAt) ?? formatDateTime(run.requestedAt)}</Td>
                    </tr>
                  ))}
              </tbody>
            </table>
          </TableScroll>
        )}
      </Panel>
    </>
  );
}

function companyName(companies: CompanyView[], companyId: number): string {
  return companies.find((company) => company.id === companyId)?.name ?? `기업 #${companyId}`;
}
