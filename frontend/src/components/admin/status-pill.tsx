import { useTranslations } from "next-intl";

import type { CrawlRunStatus, DeadLetterStatus } from "@/lib/api/types";

type Tone = "good" | "critical" | "muted" | "progress";

const DOT: Record<Tone, string> = {
  good: "bg-good",
  critical: "bg-critical",
  muted: "bg-ink-muted",
  progress: "bg-warning",
};

/** Label first, dot second — state never rests on colour alone. */
function Pill({ tone, label }: { tone: Tone; label: string }) {
  return (
    <span className="inline-flex items-center gap-1.5 whitespace-nowrap rounded-full border border-hairline bg-inset px-2 py-0.5 text-xs font-medium text-ink-secondary">
      <span aria-hidden="true" className={`size-1.5 rounded-full ${DOT[tone]}`} />
      {label}
    </span>
  );
}

/** Only the tone lives here; the wording comes from the message catalogue. */
const CRAWL_RUN_TONE: Record<CrawlRunStatus, Tone> = {
  REQUESTED: "progress",
  COLLECTING: "progress",
  COLLECTED_FULL: "progress",
  COLLECTED_PARTIAL: "progress",
  PROCESSING: "progress",
  PROCESSED: "good",
  FAILED: "critical",
  STALE: "muted",
};

export function CrawlRunStatusPill({ status }: { status: CrawlRunStatus }) {
  const t = useTranslations("Admin.CrawlRunStatus");
  const tone = CRAWL_RUN_TONE[status];
  // An unrecognised status is shown verbatim rather than as a missing-key path.
  return tone === undefined ? (
    <Pill tone="muted" label={status} />
  ) : (
    <Pill tone={tone} label={t(status)} />
  );
}

const DEAD_LETTER_TONE: Record<DeadLetterStatus, Tone> = {
  PENDING: "critical",
  REPLAYING: "progress",
  REPLAYED: "good",
};

export function DeadLetterStatusPill({ status }: { status: DeadLetterStatus }) {
  const t = useTranslations("Admin.DeadLetterStatus");
  const tone = DEAD_LETTER_TONE[status];
  return tone === undefined ? (
    <Pill tone="muted" label={status} />
  ) : (
    <Pill tone={tone} label={t(status)} />
  );
}
