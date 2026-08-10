import { readInteger, type RawSearchParams } from "@/lib/search-params";

export const TOP_OPTIONS = [10, 20, 30] as const;
export const DAY_OPTIONS = [7, 30, 90, 180] as const;

export type AnalyticsQuery = {
  top: number;
  days: number;
  companyId: number | null;
};

/**
 * The analytics endpoints reject out-of-range arguments (limit 1..100, days
 * 1..365), so a hand-edited URL is clamped to the nearest supported option
 * rather than passed through to a 400.
 */
export function parseAnalyticsQuery(params: RawSearchParams): AnalyticsQuery {
  const topCandidate = readInteger(params, "top");
  const daysCandidate = readInteger(params, "days");
  const companyId = readInteger(params, "companyId");

  return {
    top: TOP_OPTIONS.includes(topCandidate as (typeof TOP_OPTIONS)[number])
      ? (topCandidate as number)
      : TOP_OPTIONS[0],
    days: DAY_OPTIONS.includes(daysCandidate as (typeof DAY_OPTIONS)[number])
      ? (daysCandidate as number)
      : DAY_OPTIONS[1],
    companyId: companyId && companyId > 0 ? companyId : null,
  };
}
