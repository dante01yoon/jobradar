"use client";

import { useTranslations } from "next-intl";
import { useId, useState } from "react";

/**
 * Every chart is paired with its table twin behind a toggle, so the values are
 * reachable without colour or hover.
 */
export function ChartCard({
  title,
  subtitle,
  action,
  chart,
  table,
}: {
  title: string;
  subtitle?: string;
  action?: React.ReactNode;
  chart: React.ReactNode;
  table: React.ReactNode;
}) {
  const t = useTranslations("Charts");
  const [view, setView] = useState<"chart" | "table">("chart");
  const panelId = useId();

  return (
    <section className="jr-card flex flex-col p-4">
      <header className="flex flex-wrap items-start justify-between gap-3">
        <div className="min-w-0">
          <h3 className="text-sm font-semibold text-ink">{title}</h3>
          {subtitle ? <p className="mt-0.5 text-xs text-ink-muted">{subtitle}</p> : null}
        </div>
        <div className="flex items-center gap-2">
          {action}
          <div
            role="group"
            aria-label={t("viewMode", { title })}
            className="flex rounded-lg border border-hairline p-0.5"
          >
            <ViewButton
              active={view === "chart"}
              onClick={() => setView("chart")}
              controls={panelId}
            >
              {t("chart")}
            </ViewButton>
            <ViewButton
              active={view === "table"}
              onClick={() => setView("table")}
              controls={panelId}
            >
              {t("table")}
            </ViewButton>
          </div>
        </div>
      </header>
      <div id={panelId} className="mt-4 flex-1">
        {view === "chart" ? chart : table}
      </div>
    </section>
  );
}

function ViewButton({
  active,
  onClick,
  controls,
  children,
}: {
  active: boolean;
  onClick: () => void;
  controls: string;
  children: React.ReactNode;
}) {
  return (
    <button
      type="button"
      onClick={onClick}
      aria-pressed={active}
      aria-controls={controls}
      className={`rounded-[6px] px-2 py-1 text-xs transition-colors ${
        active ? "bg-inset font-medium text-ink" : "text-ink-muted hover:text-ink"
      }`}
    >
      {children}
    </button>
  );
}
