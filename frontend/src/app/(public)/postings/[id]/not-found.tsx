import Link from "next/link";
import { useTranslations } from "next-intl";

export default function PostingNotFound() {
  const t = useTranslations("PostingNotFound");
  const common = useTranslations("Common");

  return (
    <div className="mx-auto flex max-w-3xl flex-col items-center gap-2 px-4 py-20 text-center">
      <p className="text-sm font-medium text-ink">{t("title")}</p>
      <p className="text-sm text-ink-muted">{t("detail")}</p>
      <Link
        href="/"
        className="mt-3 rounded-lg bg-accent px-4 py-2 text-sm font-medium text-accent-ink transition-colors hover:bg-accent-hover"
      >
        {common("toSearch")}
      </Link>
    </div>
  );
}
