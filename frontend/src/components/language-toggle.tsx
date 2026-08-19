import { useLocale, useTranslations } from "next-intl";

import { setLocaleAction } from "@/i18n/actions";
import type { AppLocale } from "@/i18n/config";

/**
 * Switches between the two catalogues. A plain form post rather than a link:
 * only a Server Action can write the cookie, and this way the switch also works
 * without JavaScript. The URL never changes, so a shared link keeps working and
 * the reader stays on the page they were reading.
 */
export function LanguageToggle() {
  const locale = useLocale();
  const t = useTranslations("Language");

  const next: AppLocale = locale === "ko" ? "en" : "ko";
  const current = locale === "ko" ? t("ko") : t("en");
  // The button shows the language it switches *to*, which is the choice on offer.
  const shown = next === "ko" ? t("koShort") : t("enShort");

  return (
    <form action={setLocaleAction}>
      <input type="hidden" name="locale" value={next} />
      <button
        type="submit"
        title={t("title", { language: current })}
        className="flex h-9 min-w-9 items-center justify-center rounded-lg border border-hairline px-2 text-xs font-medium text-ink-secondary transition-colors hover:bg-inset hover:text-ink"
      >
        <span className="sr-only">
          {t("switchTo", { current, next: next === "ko" ? t("ko") : t("en") })}
        </span>
        <span aria-hidden="true">{shown}</span>
      </button>
    </form>
  );
}
