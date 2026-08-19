import type { AppLocale } from "./config";
import type { formats } from "./formats";
import type { AppMessages } from "./messages";

/**
 * Teaches next-intl this app's locales, message keys, and named formats, so
 * `t("Search.titel")` and `format.dateTime(value, "dat")` are compile errors
 * rather than runtime fallbacks.
 */
declare module "next-intl" {
  interface AppConfig {
    Locale: AppLocale;
    Messages: AppMessages;
    Formats: typeof formats;
  }
}
