import type { createFormatter, useTranslations } from "next-intl";

import type { CompanyOption } from "@/lib/api/companies";

/**
 * The next-intl formatter, as returned by `useFormatter()` in a Client Component
 * and `await getFormatter()` in a Server Component. Locale and time zone are
 * already bound to it, so these helpers only add the null handling and the
 * branching that would otherwise be repeated at every call site.
 */
export type Formatter = ReturnType<typeof createFormatter>;

type Namespace = NonNullable<Parameters<typeof useTranslations>[0]>;

/** A namespace-scoped translator, from `useTranslations(ns)` / `getTranslations(ns)`. */
export type Translator<N extends Namespace> = ReturnType<typeof useTranslations<N>>;

/** Rendered wherever a value is absent, so empty cells stay visibly intentional. */
export const EMPTY = "—";

export function formatDateTime(format: Formatter, value: string | null | undefined): string {
  const parsed = toDate(value);
  return parsed === null ? EMPTY : format.dateTime(parsed, "dateTime");
}

export function formatDate(format: Formatter, value: string | null | undefined): string {
  const parsed = toDate(value);
  return parsed === null ? EMPTY : format.dateTime(parsed, "date");
}

/** Axis ticks on the trend chart — short enough not to collide. */
export function formatMonthDay(format: Formatter, isoDate: string): string {
  const parsed = toDate(`${isoDate}T00:00:00Z`);
  return parsed === null ? isoDate : format.dateTime(parsed, "monthDay");
}

/** Null rather than a dash: callers fall back to an absolute date instead. */
export function formatRelative(format: Formatter, value: string | null | undefined): string | null {
  const parsed = toDate(value);
  return parsed === null ? null : format.relativeTime(parsed);
}

/**
 * Compact only once the exact digits stop being readable: below 10,000 the full
 * number still fits, and compact notation there would round away detail a stat
 * tile is meant to show ("1.3천" for 1,284).
 */
export function formatCompactNumber(format: Formatter, value: number): string {
  if (value < 10_000) {
    return format.number(value);
  }
  return format.number(value, { notation: "compact", maximumFractionDigits: 1 });
}

/**
 * Career range as the backend stores it: either bound may be null, which means
 * "not stated" rather than zero.
 */
export function formatCareer(
  t: Translator<"Career">,
  min: number | null,
  max: number | null,
): string {
  if (min === null && max === null) return t("any");
  if (min !== null && max !== null) {
    return min === max ? t("exact", { years: min }) : t("range", { min, max });
  }
  if (min !== null) return t("min", { years: min });
  return t("max", { years: max as number });
}

/** `analytics_posting_state` buckets these five levels in SQL. */
const CAREER_LEVELS = ["ENTRY", "MID", "SENIOR", "MIXED", "UNKNOWN"] as const;

/** Canonical display order — the API returns them sorted by count. */
export const CAREER_LEVEL_ORDER: readonly string[] = CAREER_LEVELS;

/** An unrecognised level is shown verbatim rather than as a missing-key path. */
export function careerLevelLabel(t: Translator<"Career">, level: string): string {
  return isCareerLevel(level) ? t(level) : level;
}

function isCareerLevel(level: string): level is (typeof CAREER_LEVELS)[number] {
  return (CAREER_LEVELS as readonly string[]).includes(level);
}

/**
 * Falls back to the id when company names are unavailable — see
 * `lib/api/companies.ts` for why that is the default.
 */
export function companyLabel(
  t: Translator<"Company">,
  companyId: number,
  companies: CompanyOption[],
): string {
  return (
    companies.find((company) => company.id === companyId)?.name ??
    t("fallback", { id: companyId })
  );
}

function toDate(value: string | null | undefined): Date | null {
  if (!value) return null;
  const parsed = new Date(value);
  return Number.isNaN(parsed.getTime()) ? null : parsed;
}
