import "server-only";

import { apiFetch } from "./http";
import type {
  CareerLevelCount,
  CompanyTrendPoint,
  RegionCount,
  SkillCount,
} from "./types";

/**
 * The API already caches these in Redis (1h for skills/levels/regions, 15m for
 * trends). The shorter revalidate here only avoids re-fetching within a burst of
 * renders; the backend stays the source of the cache policy.
 */
const ANALYTICS_REVALIDATE_SECONDS = 60;

/** `GET /api/v1/analytics/skills/top` — limit must be 1..100. */
export function topSkills(limit: number): Promise<SkillCount[]> {
  return apiFetch<SkillCount[]>({
    path: "/api/v1/analytics/skills/top",
    query: { limit },
    revalidate: ANALYTICS_REVALIDATE_SECONDS,
  });
}

/** `GET /api/v1/analytics/career-levels` */
export function careerLevels(): Promise<CareerLevelCount[]> {
  return apiFetch<CareerLevelCount[]>({
    path: "/api/v1/analytics/career-levels",
    revalidate: ANALYTICS_REVALIDATE_SECONDS,
  });
}

/** `GET /api/v1/analytics/regions` — limit must be 1..100. */
export function regions(limit: number): Promise<RegionCount[]> {
  return apiFetch<RegionCount[]>({
    path: "/api/v1/analytics/regions",
    query: { limit },
    revalidate: ANALYTICS_REVALIDATE_SECONDS,
  });
}

/** `GET /api/v1/analytics/companies/{id}/trend` — days must be 1..365. */
export function companyTrend(companyId: number, days: number): Promise<CompanyTrendPoint[]> {
  return apiFetch<CompanyTrendPoint[]>({
    path: `/api/v1/analytics/companies/${companyId}/trend`,
    query: { days },
    revalidate: ANALYTICS_REVALIDATE_SECONDS,
  });
}
