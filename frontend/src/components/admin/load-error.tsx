import { getTranslations } from "next-intl/server";

import { Notice } from "@/components/notice";
import { describeApiError } from "@/lib/api/describe-error";

export async function LoadError({ error }: { error: unknown }) {
  const t = await getTranslations("Common");
  const notice = await describeApiError(error);

  return (
    <Notice tone={notice.tone} title={notice.title}>
      <p>{notice.detail}</p>
      {notice.correlationId ? (
        <p className="mt-1 text-xs text-ink-muted">
          {t("correlationId")} <code>{notice.correlationId}</code>
        </p>
      ) : null}
    </Notice>
  );
}
