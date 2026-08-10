"use client";

import { useEffect } from "react";

export default function GlobalError({
  error,
  reset,
}: {
  error: Error & { digest?: string };
  reset: () => void;
}) {
  useEffect(() => {
    console.error(error);
  }, [error]);

  return (
    <div className="mx-auto flex max-w-3xl flex-col items-center gap-2 px-4 py-20 text-center">
      <p className="text-sm font-medium text-ink">화면을 표시하지 못했습니다</p>
      <p className="text-sm text-ink-muted">
        API 서버 상태를 확인한 뒤 다시 시도하세요.
        {error.digest ? ` (digest: ${error.digest})` : null}
      </p>
      <button
        type="button"
        onClick={reset}
        className="mt-3 rounded-lg bg-accent px-4 py-2 text-sm font-medium text-accent-ink transition-colors hover:bg-accent-hover"
      >
        다시 시도
      </button>
    </div>
  );
}
