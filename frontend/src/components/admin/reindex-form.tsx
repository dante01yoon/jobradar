"use client";

import { useTranslations } from "next-intl";
import { useActionState, useState } from "react";

import { reindexAction } from "@/app/admin/actions";
import { Field, FormMessage, SubmitButton } from "@/components/admin/form";
import { IDLE_ACTION } from "@/lib/admin/action-state";

const CONFIRM_WORD = "REINDEX";

/**
 * Reindexing rebuilds the whole index and swaps the alias. It is not destructive
 * — MySQL stays canonical and reads keep hitting the old alias until the swap —
 * but it is long-running and expensive, so it takes a typed confirmation rather
 * than a click.
 */
export function ReindexForm() {
  const t = useTranslations("Admin.SearchIndex");
  const [state, formAction] = useActionState(reindexAction, IDLE_ACTION);
  const [confirm, setConfirm] = useState("");

  return (
    <form action={formAction} className="jr-card flex flex-col gap-4 p-4">
      <Field
        id="reindex-confirm"
        label={t("confirmLabel", { word: CONFIRM_WORD })}
        hint={t("confirmHint")}
      >
        <input
          id="reindex-confirm"
          name="confirm"
          type="text"
          autoComplete="off"
          value={confirm}
          onChange={(event) => setConfirm(event.target.value)}
          placeholder={CONFIRM_WORD}
          className="jr-field max-w-xs font-mono"
        />
      </Field>

      <div className="flex items-center gap-3">
        <ReindexSubmit disabled={confirm !== CONFIRM_WORD} />
        <FormMessage state={state} />
      </div>
    </form>
  );
}

function ReindexSubmit({ disabled }: { disabled: boolean }) {
  const t = useTranslations("Admin.SearchIndex");
  if (disabled) {
    return (
      <button
        type="submit"
        disabled
        className="inline-flex h-9 cursor-not-allowed items-center rounded-lg border border-hairline px-3 text-sm font-medium text-ink-muted opacity-60"
      >
        {t("submit")}
      </button>
    );
  }
  return (
    <SubmitButton tone="critical" pendingLabel={t("submitPending")}>
      {t("submit")}
    </SubmitButton>
  );
}
