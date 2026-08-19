import type { Metadata } from "next";
import { redirect } from "next/navigation";
import { useFormatter, useTranslations } from "next-intl";
import { getTranslations } from "next-intl/server";

import { LoadError } from "@/components/admin/load-error";
import { EmptyRow, Panel, TableScroll, Td, Th } from "@/components/admin/panel";
import { ReplayButton } from "@/components/admin/replay-button";
import { DeadLetterStatusPill } from "@/components/admin/status-pill";
import { requireAdminSession } from "@/lib/admin/auth";
import { firstFailure, isSessionExpired, settle, valueOr } from "@/lib/admin/load";
import { listDeadLetters } from "@/lib/api/admin";
import type { DeadLetterEvent } from "@/lib/api/types";
import { formatDateTime } from "@/lib/format";

export const dynamic = "force-dynamic";

export async function generateMetadata(): Promise<Metadata> {
  const t = await getTranslations("Metadata");
  return { title: t("adminDeadLetters") };
}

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
  const failure = firstFailure([deadLetters]);

  return (
    <>
      <Header />

      {failure !== undefined ? <LoadError error={failure} /> : null}

      <EventTable events={events} />
    </>
  );
}

function Header() {
  const t = useTranslations("Admin.DeadLetters");
  return (
    <header className="flex flex-col gap-1">
      <h1 className="text-xl font-semibold tracking-tight text-ink">{t("title")}</h1>
      <p className="text-sm text-ink-secondary">{t("subtitle")}</p>
    </header>
  );
}

function EventTable({ events }: { events: DeadLetterEvent[] }) {
  const t = useTranslations("Admin.DeadLetters");
  const format = useFormatter();

  const pending = events.filter((event) => event.status !== "REPLAYED").length;

  return (
    <Panel
      title={t("panelTitle")}
      description={t("panelDescription", {
        pending,
        total: events.length,
        limit: LIMIT,
      })}
    >
      {events.length === 0 ? (
        <EmptyRow>{t("empty")}</EmptyRow>
      ) : (
        <TableScroll>
          <table className="w-full border-collapse">
            <thead>
              <tr className="border-b border-hairline">
                <Th>{t("id")}</Th>
                <Th>{t("sourceConsumer")}</Th>
                <Th>{t("status")}</Th>
                <Th numeric>{t("retries")}</Th>
                <Th>{t("failure")}</Th>
                <Th>{t("recordedReplayed")}</Th>
                <Th>{t("action")}</Th>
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
                      p{event.originalPartition} · o{event.originalOffset} · {event.consumerGroup}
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
                        <summary className="cursor-pointer text-xs text-accent">
                          {t("payload")}
                        </summary>
                        {/* Rendered as text: the payload is untrusted external data. */}
                        <pre className="mt-1 max-w-56 overflow-x-auto rounded-lg bg-inset p-2 font-mono text-[0.6875rem] leading-relaxed text-ink-secondary">
                          {event.payload.slice(0, PAYLOAD_PREVIEW)}
                          {event.payload.length > PAYLOAD_PREVIEW ? "\n…" : ""}
                        </pre>
                      </details>
                    </div>
                  </Td>
                  <Td>
                    <span className="whitespace-nowrap">
                      {formatDateTime(format, event.createdAt)}
                    </span>
                    <br />
                    <span className="whitespace-nowrap text-ink-muted">
                      {formatDateTime(format, event.replayedAt)}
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
  );
}
