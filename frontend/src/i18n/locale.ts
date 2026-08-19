import "server-only";

import { cookies, headers } from "next/headers";
import { hasLocale } from "next-intl";

import { DEFAULT_LOCALE, LOCALES, LOCALE_COOKIE, type AppLocale } from "./config";

/**
 * Resolves the locale for this request: an explicit choice wins, otherwise the
 * browser's `Accept-Language` decides, otherwise Korean.
 */
export async function resolveLocale(): Promise<AppLocale> {
  const stored = (await cookies()).get(LOCALE_COOKIE)?.value;
  if (hasLocale(LOCALES, stored)) {
    return stored;
  }
  return negotiateLocale((await headers()).get("accept-language"));
}

/**
 * Picks the highest-weighted supported language from an `Accept-Language`
 * header. Only the primary subtag is compared, so `en-GB` matches `en`, and an
 * unparsable or absent header falls through to the default.
 */
export function negotiateLocale(header: string | null | undefined): AppLocale {
  if (!header) {
    return DEFAULT_LOCALE;
  }

  const ranked = header
    .split(",")
    .map((part, index) => {
      const [tag = "", ...parameters] = part.trim().split(";");
      const quality = parameters
        .map((parameter) => /^\s*q=([\d.]+)\s*$/.exec(parameter))
        .find((match) => match !== null)?.[1];
      const weight = quality === undefined ? 1 : Number(quality);
      return {
        language: tag.trim().toLowerCase().split("-")[0] ?? "",
        // A malformed q is treated as unweighted rather than as zero.
        weight: Number.isFinite(weight) ? weight : 1,
        // Ties keep the order the browser sent them in.
        index,
      };
    })
    .filter((entry) => entry.language !== "" && entry.weight > 0)
    .sort((left, right) => right.weight - left.weight || left.index - right.index);

  for (const entry of ranked) {
    if (entry.language === "*") {
      return DEFAULT_LOCALE;
    }
    const match = LOCALES.find((locale) => locale === entry.language);
    if (match !== undefined) {
      return match;
    }
  }
  return DEFAULT_LOCALE;
}
