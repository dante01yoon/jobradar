import { useTranslations } from "next-intl";

/**
 * Status reads from the label first; the coloured dot only reinforces it, so the
 * badge still works in greyscale and under any CVD.
 */
export function StatusBadge({ status }: { status: string }) {
  const t = useTranslations("Status");
  const open = status === "OPEN";
  // An unrecognised status is shown verbatim rather than as a missing-key path.
  const label = open ? t("OPEN") : status === "CLOSED" ? t("CLOSED") : status;

  return (
    <span className="inline-flex items-center gap-1.5 rounded-full border border-hairline bg-inset px-2 py-0.5 text-xs font-medium text-ink-secondary">
      <span
        aria-hidden="true"
        className={`size-1.5 rounded-full ${open ? "bg-good" : "bg-ink-muted"}`}
      />
      {label}
    </span>
  );
}
