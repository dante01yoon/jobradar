"use client";

import { useTranslations } from "next-intl";
import { useFormStatus } from "react-dom";

import type { ActionState } from "@/lib/admin/action-state";

export function SubmitButton({
  children,
  pendingLabel,
  tone = "accent",
}: {
  children: React.ReactNode;
  pendingLabel?: string;
  tone?: "accent" | "quiet" | "critical";
}) {
  const t = useTranslations("Admin.Form");
  const { pending } = useFormStatus();
  const base =
    "inline-flex h-9 shrink-0 items-center justify-center whitespace-nowrap rounded-lg px-3 text-sm font-medium transition-colors disabled:cursor-not-allowed disabled:opacity-60";
  const style =
    tone === "accent"
      ? "bg-accent text-accent-ink hover:bg-accent-hover"
      : tone === "critical"
        ? "border border-critical/60 text-critical hover:bg-critical/10"
        : "border border-hairline text-ink-secondary hover:bg-inset hover:text-ink";
  return (
    <button type="submit" disabled={pending} className={`${base} ${style}`}>
      {pending ? (pendingLabel ?? t("pending")) : children}
    </button>
  );
}

/**
 * Action feedback. Outcome is stated in words with an icon; colour only
 * reinforces it, so it survives greyscale and any CVD.
 */
export function FormMessage({ state }: { state: ActionState }) {
  const t = useTranslations("Admin.Form");
  if (state.status === "idle" || state.message === "") {
    return null;
  }
  const failed = state.status === "error";
  return (
    <p
      role={failed ? "alert" : "status"}
      className={`flex items-start gap-1.5 text-xs ${failed ? "text-critical" : "text-good"}`}
    >
      <span aria-hidden="true" className="mt-px font-semibold">
        {failed ? "✕" : "✓"}
      </span>
      <span className="text-ink-secondary">
        <strong className="font-medium text-ink">{failed ? t("failed") : t("succeeded")}</strong> ·{" "}
        {state.message}
      </span>
    </p>
  );
}

export function Field({
  id,
  label,
  hint,
  children,
}: {
  id: string;
  label: string;
  hint?: string;
  children: React.ReactNode;
}) {
  return (
    <div className="min-w-0">
      <label className="jr-label" htmlFor={id}>
        {label}
      </label>
      {children}
      {hint ? <p className="mt-1 text-xs text-ink-muted">{hint}</p> : null}
    </div>
  );
}
