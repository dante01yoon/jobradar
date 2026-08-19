import type { Metadata } from "next";
import { useFormatter, useTranslations } from "next-intl";
import { getTranslations } from "next-intl/server";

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
import { describeApiError, type ErrorNotice } from "@/lib/api/describe-error";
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
  EMPTY,
  careerLevelLabel,
  companyLabel,
  formatCompactNumber,
} from "@/lib/format";
import type { RawSearchParams } from "@/lib/search-params";

export const dynamic = "force-dynamic";

export async function generateMetadata(): Promise<Metadata> {
  const t = await getTranslations("Metadata");
  return { title: t("analytics"), description: t("analyticsDescription") };
}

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
        <Header />

        {failure && !failure.ok ? <PartialNotice notice={failure.notice} /> : null}

        <AnalyticsFilters query={query} companies={companies} />

        <PendingRegion className="flex flex-col gap-4">
          <Summary
            openTotal={openTotal.ok ? openTotal.value : null}
            skills={skills.ok ? skills.value : []}
            levels={levels.ok ? levels.value : []}
            regionCounts={regionCounts.ok ? regionCounts.value : []}
          />

          <div className="grid items-start gap-4 lg:grid-cols-2">
            <SkillsCard top={query.top} skills={skills.ok ? skills.value : []} />
            <CareerCard levels={levels.ok ? levels.value : []} />
            <RegionsCard top={query.top} regionCounts={regionCounts.ok ? regionCounts.value : []} />
            <TrendCard query={query} companies={companies} trend={trend} />
          </div>
        </PendingRegion>
      </div>
    </FilterNavigationProvider>
  );
}

function Header() {
  const t = useTranslations("Analytics");
  return (
    <header className="flex flex-col gap-1">
      <h1 className="text-xl font-semibold tracking-tight text-ink sm:text-2xl">{t("title")}</h1>
      <p className="text-sm text-ink-secondary">{t("subtitle")}</p>
    </header>
  );
}

function PartialNotice({ notice }: { notice: ErrorNotice }) {
  const t = useTranslations("Analytics");
  return (
    <Notice tone={notice.tone} title={notice.title}>
      <p>{notice.detail}</p>
      <p className="mt-1">{t("partialDetail")}</p>
    </Notice>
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
  const t = useTranslations("Analytics");
  const format = useFormatter();

  const topSkill = skills[0];
  const topRegion = regionCounts.find((entry) => entry.region !== "UNKNOWN");
  const levelTotal = levels.reduce((sum, entry) => sum + entry.count, 0);
  const entry = levels.find((level) => level.level === "ENTRY")?.count ?? 0;
  const entryShare = levelTotal > 0 ? Math.round((entry / levelTotal) * 100) : null;

  return (
    <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
      <HeroFigure
        label={t("openTotal")}
        value={openTotal === null ? EMPTY : formatCompactNumber(format, openTotal)}
        hint={openTotal === null ? t("openTotalError") : t("openTotalHint")}
      />
      <StatTile
        label={t("topSkill")}
        value={topSkill?.skill ?? EMPTY}
        hint={topSkill ? t("count", { count: topSkill.count }) : t("noAggregate")}
      />
      <StatTile
        label={t("topRegion")}
        value={topRegion?.region ?? EMPTY}
        hint={topRegion ? t("count", { count: topRegion.count }) : t("noAggregate")}
      />
      <StatTile
        label={t("entryShare")}
        value={entryShare === null ? EMPTY : format.number(entryShare / 100, { style: "percent" })}
        hint={entryShare === null ? t("noAggregate") : t("entryShareHint")}
      />
    </div>
  );
}

function SkillsCard({ top, skills }: { top: number; skills: SkillCount[] }) {
  const t = useTranslations("Analytics");
  return (
    <ChartCard
      title={t("skillsTitle", { top })}
      subtitle={t("skillsSubtitle")}
      chart={
        <BarList
          items={skills.map((entry) => ({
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
            { key: "skill", header: t("skillColumn") },
            { key: "count", header: t("postingCountColumn"), numeric: true },
          ]}
          rows={skills.map((entry) => ({ skill: entry.skill, count: entry.count }))}
        />
      }
    />
  );
}

function CareerCard({ levels }: { levels: CareerLevelCount[] }) {
  const t = useTranslations("Analytics");
  const career = useTranslations("Career");
  const sorted = sortByCareerLevel(levels);

  return (
    <ChartCard
      title={t("careerTitle")}
      subtitle={t("careerSubtitle")}
      chart={
        <BarList
          items={sorted.map((entry) => ({
            key: entry.level,
            label: careerLevelLabel(career, entry.level),
            value: entry.count,
          }))}
        />
      }
      table={
        <DataTable
          columns={[
            { key: "level", header: t("careerColumn") },
            { key: "count", header: t("postingCountColumn"), numeric: true },
          ]}
          rows={sorted.map((entry) => ({
            level: careerLevelLabel(career, entry.level),
            count: entry.count,
          }))}
        />
      }
    />
  );
}

function RegionsCard({ top, regionCounts }: { top: number; regionCounts: RegionCount[] }) {
  const t = useTranslations("Analytics");
  // `UNKNOWN` is the aggregate's placeholder for a blank location, not a place,
  // so it is labelled rather than linked.
  const label = (region: string) => (region === "UNKNOWN" ? t("regionUnknown") : region);

  return (
    <ChartCard
      title={t("regionsTitle", { top })}
      subtitle={t("regionsSubtitle")}
      chart={
        <BarList
          items={regionCounts.map((entry) => ({
            key: entry.region,
            label: label(entry.region),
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
            { key: "region", header: t("regionColumn") },
            { key: "count", header: t("postingCountColumn"), numeric: true },
          ]}
          rows={regionCounts.map((entry) => ({
            region: label(entry.region),
            count: entry.count,
          }))}
        />
      }
    />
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
  const t = useTranslations("Analytics");
  const company = useTranslations("Company");

  const subtitle =
    query.companyId === null
      ? t("trendPrompt")
      : t("trendSubtitle", {
          company: companyLabel(company, query.companyId, companies),
          days: query.days,
        });

  const points = trend !== null && trend.ok ? trend.value : [];

  return (
    <ChartCard
      title={t("trendTitle")}
      subtitle={subtitle}
      chart={
        query.companyId === null ? (
          <p className="py-14 text-center text-sm text-ink-muted">{t("trendEmpty")}</p>
        ) : (
          <TrendChart points={points} />
        )
      }
      table={
        <DataTable
          columns={[
            { key: "date", header: t("dateColumn") },
            { key: "created", header: t("createdColumn"), numeric: true },
            { key: "closed", header: t("closedColumn"), numeric: true },
            { key: "reopened", header: t("reopenedColumn"), numeric: true },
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

type Outcome<T> = { ok: true; value: T } | { ok: false; notice: ErrorNotice };

/** One failing card must not blank the dashboard, so each request settles alone. */
async function settle<T>(load: () => Promise<T>): Promise<Outcome<T>> {
  try {
    return { ok: true, value: await load() };
  } catch (error) {
    return { ok: false, notice: await describeApiError(error) };
  }
}
