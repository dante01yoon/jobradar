import { useTranslations } from "next-intl";

export function SiteFooter() {
  const t = useTranslations("Footer");
  return (
    <footer className="border-t border-hairline">
      <div className="mx-auto max-w-6xl px-4 py-6 text-xs leading-relaxed text-ink-muted">
        <p>{t("sources")}</p>
        <p className="mt-1">{t("freshness")}</p>
      </div>
    </footer>
  );
}
