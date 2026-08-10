import type { CompanyOption } from "@/lib/api/companies";

const DATE_TIME = new Intl.DateTimeFormat("ko-KR", {
  dateStyle: "medium",
  timeStyle: "short",
  timeZone: "Asia/Seoul",
});

const DATE_ONLY = new Intl.DateTimeFormat("ko-KR", {
  dateStyle: "medium",
  timeZone: "Asia/Seoul",
});

const MONTH_DAY = new Intl.DateTimeFormat("ko-KR", {
  month: "numeric",
  day: "numeric",
  timeZone: "Asia/Seoul",
});

const NUMBER = new Intl.NumberFormat("ko-KR");

export function formatNumber(value: number): string {
  return NUMBER.format(value);
}

/** 1,284 → "1,284"; 12,900 → "1.3만" — for stat tiles, never for table columns. */
export function formatCompactNumber(value: number): string {
  if (value < 10_000) {
    return NUMBER.format(value);
  }
  if (value < 100_000_000) {
    return `${(value / 10_000).toFixed(value < 100_000 ? 1 : 0)}만`;
  }
  return `${(value / 100_000_000).toFixed(1)}억`;
}

export function formatDateTime(value: string | null | undefined): string {
  if (!value) return "—";
  const parsed = new Date(value);
  return Number.isNaN(parsed.getTime()) ? "—" : DATE_TIME.format(parsed);
}

export function formatDate(value: string | null | undefined): string {
  if (!value) return "—";
  const parsed = new Date(value);
  return Number.isNaN(parsed.getTime()) ? "—" : DATE_ONLY.format(parsed);
}

/** Axis ticks on the trend chart — "8. 9." style, short enough not to collide. */
export function formatMonthDay(isoDate: string): string {
  const parsed = new Date(`${isoDate}T00:00:00Z`);
  return Number.isNaN(parsed.getTime()) ? isoDate : MONTH_DAY.format(parsed);
}

export function formatRelative(value: string | null | undefined): string | null {
  if (!value) return null;
  const parsed = new Date(value);
  if (Number.isNaN(parsed.getTime())) return null;
  const diffMs = Date.now() - parsed.getTime();
  const minutes = Math.round(diffMs / 60_000);
  if (minutes < 1) return "방금";
  if (minutes < 60) return `${minutes}분 전`;
  const hours = Math.round(minutes / 60);
  if (hours < 24) return `${hours}시간 전`;
  const days = Math.round(hours / 24);
  if (days < 31) return `${days}일 전`;
  const months = Math.round(days / 30);
  if (months < 12) return `${months}개월 전`;
  return `${Math.round(months / 12)}년 전`;
}

/**
 * Career range as the backend stores it: either bound may be null, which means
 * "not stated" rather than zero.
 */
export function formatCareer(min: number | null, max: number | null): string {
  if (min === null && max === null) return "경력 무관";
  if (min !== null && max !== null) {
    return min === max ? `${min}년` : `${min}~${max}년`;
  }
  if (min !== null) return `${min}년 이상`;
  return `${max}년 이하`;
}

/** `analytics_posting_state` buckets these five levels in SQL. */
export const CAREER_LEVEL_LABELS: Record<string, string> = {
  ENTRY: "신입·주니어 (~2년)",
  MID: "미들 (3~7년)",
  SENIOR: "시니어 (8년~)",
  MIXED: "복합 범위",
  UNKNOWN: "미표기",
};

/** Canonical display order — the API returns them sorted by count. */
export const CAREER_LEVEL_ORDER = ["ENTRY", "MID", "SENIOR", "MIXED", "UNKNOWN"];

export function careerLevelLabel(level: string): string {
  return CAREER_LEVEL_LABELS[level] ?? level;
}

/**
 * Falls back to the id when company names are unavailable — see
 * `lib/api/companies.ts` for why that is the default.
 */
export function companyLabel(companyId: number, companies: CompanyOption[]): string {
  return companies.find((company) => company.id === companyId)?.name ?? `기업 #${companyId}`;
}
