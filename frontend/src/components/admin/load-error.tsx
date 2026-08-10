import { Notice } from "@/components/notice";
import { describeApiError } from "@/lib/api/describe-error";

export function LoadError({ error }: { error: unknown }) {
  const notice = describeApiError(error);
  return (
    <Notice tone={notice.tone} title={notice.title}>
      <p>{notice.detail}</p>
      {notice.correlationId ? (
        <p className="mt-1 text-xs text-ink-muted">
          correlation id: <code>{notice.correlationId}</code>
        </p>
      ) : null}
    </Notice>
  );
}
