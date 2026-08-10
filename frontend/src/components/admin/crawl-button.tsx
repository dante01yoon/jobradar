"use client";

import { useActionState } from "react";

import { requestCrawlAction } from "@/app/admin/actions";
import { FormMessage, SubmitButton } from "@/components/admin/form";
import { IDLE_ACTION } from "@/lib/admin/action-state";

/**
 * Queues a run for one source. Safe to press twice — the scheduler assigns a new
 * generation each time and an older generation can never overwrite a newer state.
 */
export function CrawlButton({ sourceId }: { sourceId: number }) {
  const [state, formAction] = useActionState(requestCrawlAction, IDLE_ACTION);

  return (
    <form action={formAction} className="flex flex-col items-end gap-1">
      <input type="hidden" name="sourceId" value={sourceId} />
      <SubmitButton tone="quiet" pendingLabel="요청 중…">
        지금 수집
      </SubmitButton>
      {state.status !== "idle" ? (
        <div className="max-w-64 text-right">
          <FormMessage state={state} />
        </div>
      ) : null}
    </form>
  );
}
