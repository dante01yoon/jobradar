"use client";

import { useTranslations } from "next-intl";
import { useEffect } from "react";

export default function GlobalError({
  error,
  reset,
}: {
  error: Error & { digest?: string };
  reset: () => void;
}) {
  const t = useTranslations("AppError");
  const common = useTranslations("Common");

  useEffect(() => {
    console.error(error);
  }, [error]);

  return (
    <div className="mx-auto flex max-w-3xl flex-col items-center gap-2 px-4 py-20 text-center">
      <p className="text-sm font-medium text-ink">{t("title")}</p>
      <p className="text-sm text-ink-muted">
        {t("detail")}
        {error.digest ? t("digest", { digest: error.digest }) : null}
      </p>
      <button
        type="button"
        onClick={reset}
        className="mt-3 rounded-lg bg-accent px-4 py-2 text-sm font-medium text-accent-ink transition-colors hover:bg-accent-hover"
      >
        {common("retry")}
      </button>
    </div>
  );
}
