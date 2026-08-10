type Tone = "info" | "warning" | "critical";

const TONE_STYLE: Record<Tone, { border: string; icon: string }> = {
  info: { border: "border-hairline-strong", icon: "text-ink-muted" },
  warning: { border: "border-warning/50", icon: "text-warning" },
  critical: { border: "border-critical/50", icon: "text-critical" },
};

/**
 * Status is never carried by colour alone — every notice ships an icon and a
 * heading, per the status-palette rule.
 */
export function Notice({
  tone = "info",
  title,
  children,
}: {
  tone?: Tone;
  title: string;
  children?: React.ReactNode;
}) {
  const style = TONE_STYLE[tone];
  return (
    <div
      role={tone === "critical" ? "alert" : "status"}
      className={`flex gap-3 rounded-xl border ${style.border} bg-surface px-4 py-3`}
    >
      <span className={`mt-0.5 shrink-0 ${style.icon}`} aria-hidden="true">
        {tone === "info" ? <InfoIcon /> : <AlertIcon />}
      </span>
      <div className="min-w-0 text-sm">
        <p className="font-medium text-ink">{title}</p>
        {children ? <div className="mt-1 text-ink-secondary">{children}</div> : null}
      </div>
    </div>
  );
}

function InfoIcon() {
  return (
    <svg width="16" height="16" viewBox="0 0 16 16" fill="none" aria-hidden="true">
      <circle cx="8" cy="8" r="6.5" stroke="currentColor" strokeWidth="1.5" />
      <path d="M8 7.25v4" stroke="currentColor" strokeWidth="1.5" strokeLinecap="round" />
      <circle cx="8" cy="4.9" r="0.9" fill="currentColor" />
    </svg>
  );
}

function AlertIcon() {
  return (
    <svg width="16" height="16" viewBox="0 0 16 16" fill="none" aria-hidden="true">
      <path
        d="M8 1.9 15 14H1L8 1.9Z"
        stroke="currentColor"
        strokeWidth="1.5"
        strokeLinejoin="round"
      />
      <path d="M8 6.4v3.2" stroke="currentColor" strokeWidth="1.5" strokeLinecap="round" />
      <circle cx="8" cy="11.7" r="0.9" fill="currentColor" />
    </svg>
  );
}
