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

const CRAWL_RUN: Record<CrawlRunStatus, { tone: Tone; label: string }> = {
  REQUESTED: { tone: "progress", label: "요청됨" },
  COLLECTING: { tone: "progress", label: "수집 중" },
  COLLECTED_FULL: { tone: "progress", label: "수집 완료" },
  COLLECTED_PARTIAL: { tone: "progress", label: "부분 수집" },
  PROCESSING: { tone: "progress", label: "처리 중" },
  PROCESSED: { tone: "good", label: "완료" },
  FAILED: { tone: "critical", label: "실패" },
  STALE: { tone: "muted", label: "무효" },
};

export function CrawlRunStatusPill({ status }: { status: CrawlRunStatus }) {
  const entry = CRAWL_RUN[status] ?? { tone: "muted" as const, label: status };
  return <Pill tone={entry.tone} label={entry.label} />;
}

const DEAD_LETTER: Record<DeadLetterStatus, { tone: Tone; label: string }> = {
  PENDING: { tone: "critical", label: "대기" },
  REPLAYING: { tone: "progress", label: "재처리 중" },
  REPLAYED: { tone: "good", label: "재처리됨" },
};

export function DeadLetterStatusPill({ status }: { status: DeadLetterStatus }) {
  const entry = DEAD_LETTER[status] ?? { tone: "muted" as const, label: status };
  return <Pill tone={entry.tone} label={entry.label} />;
}
