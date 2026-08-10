import type { Metadata } from "next";
import Link from "next/link";
import { redirect } from "next/navigation";

import { LoadError } from "@/components/admin/load-error";
import { EmptyRow, Panel, TableScroll, Td, Th } from "@/components/admin/panel";
import { CrawlRunStatusPill } from "@/components/admin/status-pill";
import { requireAdminSession } from "@/lib/admin/auth";
import { firstFailure, isSessionExpired, settle, valueOr } from "@/lib/admin/load";
import { listCrawlRuns } from "@/lib/api/admin";
import type { CrawlRunStatus } from "@/lib/api/types";
import { formatDateTime, formatNumber } from "@/lib/format";
import type { RawSearchParams } from "@/lib/search-params";

export const dynamic = "force-dynamic";
export const metadata: Metadata = { title: "수집 이력" };

/** The endpoint returns every run; the table shows the newest slice. */
const DISPLAY_LIMIT = 100;

const FILTERS: { value: string; label: string }[] = [
  { value: "", label: "전체" },
  { value: "FAILED", label: "실패" },
  { value: "PROCESSED", label: "완료" },
  { value: "STALE", label: "무효" },
];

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
  const shown = filtered.slice(0, DISPLAY_LIMIT);
  const failure = firstFailure([runs]);

  return (
    <>
      <header className="flex flex-col gap-1">
        <h1 className="text-xl font-semibold tracking-tight text-ink">수집 이력</h1>
        <p className="text-sm text-ink-secondary">
          출처별 수집 실행 기록입니다. 실패한 실행은 errorCode와 correlationId로 로그를 추적할 수
          있습니다.
        </p>
      </header>

      {failure !== undefined ? <LoadError error={failure} /> : null}

      <nav aria-label="상태 필터" className="flex flex-wrap gap-1">
        {FILTERS.map((filter) => {
          const active = status === filter.value;
          const count =
            filter.value === ""
              ? all.length
              : all.filter((run) => run.status === (filter.value as CrawlRunStatus)).length;
          return (
            <Link
              key={filter.label}
              href={filter.value === "" ? "/admin/crawl-runs" : `/admin/crawl-runs?status=${filter.value}`}
              aria-current={active ? "page" : undefined}
              className={`rounded-lg border px-2.5 py-1 text-xs transition-colors ${
                active
                  ? "border-transparent bg-accent font-medium text-accent-ink"
                  : "border-hairline text-ink-secondary hover:bg-inset hover:text-ink"
              }`}
            >
              {filter.label} <span className="tabular-nums">{formatNumber(count)}</span>
            </Link>
          );
        })}
      </nav>

      <Panel
        title="실행 목록"
        description={
          filtered.length > DISPLAY_LIMIT
            ? `${formatNumber(filtered.length)}건 중 최신 ${DISPLAY_LIMIT}건`
            : `${formatNumber(filtered.length)}건`
        }
      >
        {shown.length === 0 ? (
          <EmptyRow>조건에 맞는 실행 기록이 없습니다.</EmptyRow>
        ) : (
          <TableScroll>
            <table className="w-full border-collapse">
              <thead>
                <tr className="border-b border-hairline">
                  <Th>Run</Th>
                  <Th>출처</Th>
                  <Th>상태</Th>
                  <Th>결과</Th>
                  <Th numeric>수집</Th>
                  <Th numeric>staging</Th>
                  <Th>어댑터</Th>
                  <Th>오류</Th>
                  <Th>요청 / 처리</Th>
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
                    <Td>{run.result ?? "—"}</Td>
                    <Td numeric>{formatNumber(run.itemCount)}</Td>
                    <Td numeric>{formatNumber(run.stagingCount)}</Td>
                    <Td mono>{run.adapterVersion ?? "—"}</Td>
                    <Td>
                      {run.errorCode === null ? (
                        "—"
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
                      <span className="whitespace-nowrap">{formatDateTime(run.requestedAt)}</span>
                      <br />
                      <span className="whitespace-nowrap text-ink-muted">
                        {formatDateTime(run.processedAt)}
                      </span>
                    </Td>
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
