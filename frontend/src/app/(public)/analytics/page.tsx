import type { Metadata } from "next";

import { AnalyticsFilters } from "@/components/analytics-filters";
import { BarList } from "@/components/charts/bar-list";
import { ChartCard } from "@/components/charts/chart-card";
import { DataTable } from "@/components/charts/data-table";
import { TrendChart } from "@/components/charts/trend-chart";
import { FilterNavigationProvider, PendingRegion } from "@/components/filter-navigation";
import { Notice } from "@/components/notice";
import { HeroFigure, StatTile } from "@/components/stat-tile";
import { careerLevels, companyTrend, regions, topSkills } from "@/lib/api/analytics";
import { listCompanies, type CompanyOption } from "@/lib/api/companies";
import { describeApiError } from "@/lib/api/describe-error";
import { searchPostings } from "@/lib/api/postings";
import type {
  CareerLevelCount,
  CompanyTrendPoint,
  RegionCount,
  SkillCount,
} from "@/lib/api/types";
import { parseAnalyticsQuery, type AnalyticsQuery } from "@/lib/analytics-params";
import {
  CAREER_LEVEL_ORDER,
  careerLevelLabel,
  companyLabel,
  formatCompactNumber,
  formatNumber,
} from "@/lib/format";
import type { RawSearchParams } from "@/lib/search-params";

export const dynamic = "force-dynamic";

export const metadata: Metadata = {
  title: "채용 통계",
  description: "수집된 공식 채용 공고의 기술·경력·지역 분포와 기업별 공고 추이.",
};

export default async function AnalyticsPage({
  searchParams,
}: {
  searchParams: Promise<RawSearchParams>;
}) {
  const query = parseAnalyticsQuery(await searchParams);

  const [skills, levels, regionCounts, companies, openTotal, trend] = await Promise.all([
    settle(() => topSkills(query.top)),
    settle(() => careerLevels()),
    settle(() => regions(query.top)),
    listCompanies(),
    settle(() => searchPostings({ status: "OPEN", page: 0, size: 1 }).then((result) => result.total)),
    query.companyId === null
      ? Promise.resolve(null)
      : settle(() => companyTrend(query.companyId!, query.days)),
  ]);

  const failure = [skills, levels, regionCounts, trend].find(
    (outcome) => outcome !== null && !outcome.ok,
  );

  return (
    <FilterNavigationProvider>
      <div className="mx-auto flex max-w-6xl flex-col gap-4 px-4 py-6 sm:py-8">
        <header className="flex flex-col gap-1">
          <h1 className="text-xl font-semibold tracking-tight text-ink sm:text-2xl">채용 통계</h1>
          <p className="text-sm text-ink-secondary">
            채용 중(OPEN) 공고를 기준으로 MySQL에 집계된 분포와 기업별 변화 추이입니다.
          </p>
        </header>

        {failure && !failure.ok ? (
          <Notice tone={failure.notice.tone} title={failure.notice.title}>
            <p>{failure.notice.detail}</p>
            <p className="mt-1">
              집계는 분석 워커가 이벤트를 처리한 뒤 채워집니다. 일부 카드는 비어 있을 수 있습니다.
            </p>
          </Notice>
        ) : null}

        <AnalyticsFilters query={query} companies={companies} />

        <PendingRegion className="flex flex-col gap-4">
          <Summary
            openTotal={openTotal.ok ? openTotal.value : null}
            skills={skills.ok ? skills.value : []}
            levels={levels.ok ? levels.value : []}
            regionCounts={regionCounts.ok ? regionCounts.value : []}
          />

          <div className="grid items-start gap-4 lg:grid-cols-2">
            <ChartCard
              title={`요구 기술 상위 ${query.top}개`}
              subtitle="채용 중 공고에서 추출한 기술 태그 · 클릭하면 해당 기술로 검색합니다"
              chart={
                <BarList
                  items={(skills.ok ? skills.value : []).map((entry) => ({
                    key: entry.skill,
                    label: entry.skill,
                    value: entry.count,
                    href: `/?q=${encodeURIComponent(entry.skill)}`,
                  }))}
                />
              }
              table={
                <DataTable
                  columns={[
                    { key: "skill", header: "기술" },
                    { key: "count", header: "공고 수", numeric: true },
                  ]}
                  rows={(skills.ok ? skills.value : []).map((entry) => ({
                    skill: entry.skill,
                    count: entry.count,
                  }))}
                />
              }
            />

            <ChartCard
              title="경력 요건 분포"
              subtitle="공고가 명시한 경력 범위를 5개 구간으로 집계"
              chart={
                <BarList
                  items={sortByCareerLevel(levels.ok ? levels.value : []).map((entry) => ({
                    key: entry.level,
                    label: careerLevelLabel(entry.level),
                    value: entry.count,
                  }))}
                />
              }
              table={
                <DataTable
                  columns={[
                    { key: "level", header: "구간" },
                    { key: "count", header: "공고 수", numeric: true },
                  ]}
                  rows={sortByCareerLevel(levels.ok ? levels.value : []).map((entry) => ({
                    level: careerLevelLabel(entry.level),
                    count: entry.count,
                  }))}
                />
              }
            />

            <ChartCard
              title={`지역 상위 ${query.top}개`}
              subtitle="공고에 표기된 근무 지역 · 클릭하면 해당 지역으로 검색합니다"
              chart={
                <BarList
                  items={(regionCounts.ok ? regionCounts.value : []).map((entry) => ({
                    key: entry.region,
                    label: entry.region === "UNKNOWN" ? "미표기" : entry.region,
                    value: entry.count,
                    href:
                      entry.region === "UNKNOWN"
                        ? undefined
                        : `/?location=${encodeURIComponent(entry.region)}`,
                  }))}
                />
              }
              table={
                <DataTable
                  columns={[
                    { key: "region", header: "지역" },
                    { key: "count", header: "공고 수", numeric: true },
                  ]}
                  rows={(regionCounts.ok ? regionCounts.value : []).map((entry) => ({
                    region: entry.region === "UNKNOWN" ? "미표기" : entry.region,
                    count: entry.count,
                  }))}
                />
              }
            />

            <TrendCard query={query} companies={companies} trend={trend} />
          </div>
        </PendingRegion>
      </div>
    </FilterNavigationProvider>
  );
}

function Summary({
  openTotal,
  skills,
  levels,
  regionCounts,
}: {
  openTotal: number | null;
  skills: SkillCount[];
  levels: CareerLevelCount[];
  regionCounts: RegionCount[];
}) {
  const topSkill = skills[0];
  const topRegion = regionCounts.find((entry) => entry.region !== "UNKNOWN");
  const levelTotal = levels.reduce((sum, entry) => sum + entry.count, 0);
  const entry = levels.find((level) => level.level === "ENTRY")?.count ?? 0;
  const entryShare = levelTotal > 0 ? Math.round((entry / levelTotal) * 100) : null;

  return (
    <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
      <HeroFigure
        label="채용 중 공고"
        value={openTotal === null ? "—" : formatCompactNumber(openTotal)}
        hint={openTotal === null ? "검색 색인을 조회하지 못했습니다" : "검색 색인 기준"}
      />
      <StatTile
        label="가장 많이 요구된 기술"
        value={topSkill?.skill ?? "—"}
        hint={topSkill ? `${formatNumber(topSkill.count)}건` : "집계 없음"}
      />
      <StatTile
        label="공고가 가장 많은 지역"
        value={topRegion?.region ?? "—"}
        hint={topRegion ? `${formatNumber(topRegion.count)}건` : "집계 없음"}
      />
      <StatTile
        label="신입·주니어 비중"
        value={entryShare === null ? "—" : `${entryShare}%`}
        hint={entryShare === null ? "집계 없음" : "경력 2년 이하를 포함하는 공고"}
      />
    </div>
  );
}

function TrendCard({
  query,
  companies,
  trend,
}: {
  query: AnalyticsQuery;
  companies: CompanyOption[];
  trend: Outcome<CompanyTrendPoint[]> | null;
}) {
  const title = "기업별 공고 추이";
  const subtitle =
    query.companyId === null
      ? "위 필터에서 기업을 선택하세요"
      : `${companyLabel(query.companyId, companies)} · 최근 ${query.days}일`;

  const points = trend !== null && trend.ok ? trend.value : [];

  return (
    <ChartCard
      title={title}
      subtitle={subtitle}
      chart={
        query.companyId === null ? (
          <p className="py-14 text-center text-sm text-ink-muted">
            기업을 선택하면 신규·마감·재오픈 공고 수의 일별 변화를 보여줍니다.
          </p>
        ) : (
          <TrendChart points={points} />
        )
      }
      table={
        <DataTable
          columns={[
            { key: "date", header: "날짜" },
            { key: "created", header: "신규", numeric: true },
            { key: "closed", header: "마감", numeric: true },
            { key: "reopened", header: "재오픈", numeric: true },
          ]}
          rows={points.map((point) => ({
            date: point.date,
            created: point.created,
            closed: point.closed,
            reopened: point.reopened,
          }))}
        />
      }
    />
  );
}

/** The API returns levels by count; the page shows them in career order. */
function sortByCareerLevel(levels: CareerLevelCount[]): CareerLevelCount[] {
  return [...levels].sort((left, right) => {
    const leftIndex = CAREER_LEVEL_ORDER.indexOf(left.level);
    const rightIndex = CAREER_LEVEL_ORDER.indexOf(right.level);
    return (leftIndex < 0 ? Number.MAX_SAFE_INTEGER : leftIndex) -
      (rightIndex < 0 ? Number.MAX_SAFE_INTEGER : rightIndex);
  });
}

type Outcome<T> =
  | { ok: true; value: T }
  | { ok: false; notice: ReturnType<typeof describeApiError> };

/** One failing card must not blank the dashboard, so each request settles alone. */
async function settle<T>(load: () => Promise<T>): Promise<Outcome<T>> {
  try {
    return { ok: true, value: await load() };
  } catch (error) {
    return { ok: false, notice: describeApiError(error) };
  }
}
