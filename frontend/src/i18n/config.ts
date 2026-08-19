/**
 * Locale configuration shared by the server and the browser.
 *
 * There is no locale segment in the URL: every path stays exactly what it was
 * before this file existed, and the active locale is carried by a cookie with an
 * `Accept-Language` fallback. That keeps existing links, redirects, and the
 * `/admin`-scoped session cookie untouched.
 */
export const LOCALES = ["ko", "en"] as const;

export type AppLocale = (typeof LOCALES)[number];

export const DEFAULT_LOCALE: AppLocale = "ko";

/** The name Next.js itself uses, so nothing else has to learn a second one. */
export const LOCALE_COOKIE = "NEXT_LOCALE";

export const LOCALE_COOKIE_MAX_AGE = 365 * 24 * 60 * 60;

/**
 * Postings, aggregates, and crawl timestamps are all Korean-market data, so the
 * wall clock stays Asia/Seoul in both languages. Pinning it also keeps the server
 * and client renders identical regardless of where the reader sits.
 */
export const TIME_ZONE = "Asia/Seoul";
