/**
 * Status reads from the label first; the coloured dot only reinforces it, so the
 * badge still works in greyscale and under any CVD.
 */
export function StatusBadge({ status }: { status: string }) {
  const open = status === "OPEN";
  return (
    <span className="inline-flex items-center gap-1.5 rounded-full border border-hairline bg-inset px-2 py-0.5 text-xs font-medium text-ink-secondary">
      <span
        aria-hidden="true"
        className={`size-1.5 rounded-full ${open ? "bg-good" : "bg-ink-muted"}`}
      />
      {open ? "채용 중" : status === "CLOSED" ? "마감" : status}
    </span>
  );
}
