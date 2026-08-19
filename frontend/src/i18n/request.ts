import { hasLocale } from "next-intl";
import { getRequestConfig } from "next-intl/server";

import { LOCALES, TIME_ZONE } from "./config";
import { formats } from "./formats";
import { resolveLocale } from "./locale";
import { MESSAGES } from "./messages";

/**
 * Per-request i18n configuration. There is no `[locale]` segment, so
 * `requestLocale` is always empty here and the locale comes from the cookie or
 * the `Accept-Language` header instead — except when a caller passed one
 * explicitly, e.g. `getTranslations({locale: "en"})`.
 */
export default getRequestConfig(async ({ locale }) => {
  const resolved = hasLocale(LOCALES, locale) ? locale : await resolveLocale();

  return {
    locale: resolved,
    timeZone: TIME_ZONE,
    formats,
    messages: MESSAGES[resolved],
  };
});
