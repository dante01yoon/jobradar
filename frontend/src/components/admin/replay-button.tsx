"use client";

import { useActionState } from "react";

import { replayDeadLetterAction } from "@/app/admin/actions";
import { FormMessage, SubmitButton } from "@/components/admin/form";
import { IDLE_ACTION } from "@/lib/admin/action-state";

/**
 * Republishes one dead letter to its original topic. Idempotent per event id: the
 * backend leases the row before publishing and consumers dedupe, so a repeat
 * press cannot double-apply the event.
 */
export function ReplayButton({ id, replayed }: { id: number; replayed: boolean }) {
  const [state, formAction] = useActionState(replayDeadLetterAction, IDLE_ACTION);

  return (
    <form action={formAction} className="flex flex-col items-end gap-1">
      <input type="hidden" name="id" value={id} />
      <SubmitButton tone="quiet" pendingLabel="재처리 중…">
        {replayed ? "다시 재처리" : "재처리"}
      </SubmitButton>
      {state.status !== "idle" ? (
        <div className="max-w-64 text-right">
          <FormMessage state={state} />
        </div>
      ) : null}
    </form>
  );
}
