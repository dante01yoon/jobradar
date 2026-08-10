import type { Metadata } from "next";
import { redirect } from "next/navigation";

import { LoadError } from "@/components/admin/load-error";
import { EmptyRow, Panel, TableScroll, Td, Th } from "@/components/admin/panel";
import { ReplayButton } from "@/components/admin/replay-button";
import { DeadLetterStatusPill } from "@/components/admin/status-pill";
import { requireAdminSession } from "@/lib/admin/auth";
import { firstFailure, isSessionExpired, settle, valueOr } from "@/lib/admin/load";
import { listDeadLetters } from "@/lib/api/admin";
import { formatDateTime, formatNumber } from "@/lib/format";

export const dynamic = "force-dynamic";
export const metadata: Metadata = { title: "DLQ" };

/** `DeadLetterReplayService.findAll` accepts 1..500. */
const LIMIT = 200;
const PAYLOAD_PREVIEW = 400;

export default async function AdminDeadLettersPage() {
  const session = await requireAdminSession("/admin/dead-letters");

  const deadLetters = await settle(() => listDeadLetters(session, LIMIT));
  if (isSessionExpired([deadLetters])) {
    redirect("/admin/login?reason=expired&next=%2Fadmin%2Fdead-letters");
  }

  const events = valueOr(deadLetters, []);
  const pending = events.filter((event) => event.status !== "REPLAYED");
  const failure = firstFailure([deadLetters]);

  return (
    <>
      <header className="flex flex-col gap-1">
        <h1 className="text-xl font-semibold tracking-tight text-ink">Dead letter queue</h1>
        <p className="text-sm text-ink-secondary">
          소비에 실패해 MySQL에 보존된 Kafka 이벤트입니다. 재처리는 원본 토픽으로 다시 발행하며 동일
          이벤트에 대해 멱등합니다.
        </p>
      </header>

      {failure !== undefined ? <LoadError error={failure} /> : null}

      <Panel
        title="보존된 이벤트"
        description={`대기 ${formatNumber(pending.length)}건 · 조회 ${formatNumber(events.length)}건 (최대 ${LIMIT})`}
      >
        {events.length === 0 ? (
          <EmptyRow>보존된 dead letter가 없습니다.</EmptyRow>
        ) : (
          <TableScroll>
            <table className="w-full border-collapse">
              <thead>
                <tr className="border-b border-hairline">
                  <Th>ID</Th>
                  <Th>출처 · consumer</Th>
                  <Th>상태</Th>
                  <Th numeric>재시도</Th>
                  <Th>실패 원인</Th>
                  <Th>기록 / 재처리</Th>
                  <Th>동작</Th>
                </tr>
              </thead>
              <tbody>
                {events.map((event) => (
                  <tr key={event.id} className="border-b border-hairline last:border-0 align-top">
                    <Td mono>
                      #{event.id}
                      {event.eventId ? (
                        <>
                          <br />
                          <span className="text-ink-muted">{event.eventId}</span>
                        </>
                      ) : null}
                    </Td>
                    <Td mono>
                      {event.originalTopic}
                      <br />
                      <span className="text-ink-muted">
                        p{event.originalPartition} · o{event.originalOffset} ·{" "}
                        {event.consumerGroup}
                      </span>
                    </Td>
                    <Td>
                      <DeadLetterStatusPill status={event.status} />
                    </Td>
                    <Td numeric>{event.retryCount}</Td>
                    <Td>
                      <div className="max-w-56">
                        <p className="break-words font-mono text-xs text-critical">
                          {event.exceptionClass}
                        </p>
                        {event.failureMessage ? (
                          <p className="mt-0.5 break-words text-xs text-ink-muted">
                            {event.failureMessage}
                          </p>
                        ) : null}
                        <details className="mt-1">
                          <summary className="cursor-pointer text-xs text-accent">payload</summary>
                          {/* Rendered as text: the payload is untrusted external data. */}
                          <pre className="mt-1 max-w-56 overflow-x-auto rounded-lg bg-inset p-2 font-mono text-[0.6875rem] leading-relaxed text-ink-secondary">
                            {event.payload.slice(0, PAYLOAD_PREVIEW)}
                            {event.payload.length > PAYLOAD_PREVIEW ? "\n…" : ""}
                          </pre>
                        </details>
                      </div>
                    </Td>
                    <Td>
                      <span className="whitespace-nowrap">{formatDateTime(event.createdAt)}</span>
                      <br />
                      <span className="whitespace-nowrap text-ink-muted">
                        {formatDateTime(event.replayedAt)}
                      </span>
                    </Td>
                    <Td>
                      <ReplayButton id={event.id} replayed={event.status === "REPLAYED"} />
                    </Td>
                  </tr>
                ))}
              </tbody>
            </table>
          </TableScroll>
        )}
      </Panel>
    </>
  );
}
