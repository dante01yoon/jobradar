"use client";

import { useFormatter, useTranslations } from "next-intl";
import { useMemo, useState } from "react";

import { useMeasuredWidth } from "@/components/charts/use-measured-width";
import type { CompanyTrendPoint } from "@/lib/api/types";
import { formatMonthDay, type Translator } from "@/lib/format";

/**
 * Three distinct lifecycle series, so categorical colour — validated slots 1–3,
 * which clear the all-pairs CVD and normal-vision floors in both modes. Identity
 * never rests on colour alone: a legend is always present, end labels ride the
 * lines where they fit, and the card's table twin carries every value.
 */
const SERIES = [
  { key: "created", labelKey: "seriesCreated", color: "var(--series-1)" },
  { key: "closed", labelKey: "seriesClosed", color: "var(--series-2)" },
  { key: "reopened", labelKey: "seriesReopened", color: "var(--series-3)" },
] as const;

const HEIGHT = 264;
const PAD = { top: 16, right: 60, bottom: 30, left: 44 };
const MIN_PLOT_WIDTH = 160;
/** Two end labels closer than this read as one blob — the lower one is dropped. */
const LABEL_MIN_GAP = 15;

export function TrendChart({ points }: { points: CompanyTrendPoint[] }) {
  const t = useTranslations("Charts");
  const format = useFormatter();
  const [containerRef, width] = useMeasuredWidth<HTMLDivElement>();
  const [activeIndex, setActiveIndex] = useState<number | null>(null);

  const plotWidth = Math.max(MIN_PLOT_WIDTH, width - PAD.left - PAD.right);
  const plotHeight = HEIGHT - PAD.top - PAD.bottom;

  const scale = useMemo(() => {
    const highest = Math.max(
      0,
      ...points.flatMap((point) => [point.created, point.closed, point.reopened]),
    );
    return niceScale(highest);
  }, [points]);

  if (points.length === 0) {
    return <p className="py-14 text-center text-sm text-ink-muted">{t("trendEmpty")}</p>;
  }

  const xFor = (index: number) =>
    points.length === 1
      ? PAD.left + plotWidth / 2
      : PAD.left + (index / (points.length - 1)) * plotWidth;
  const yFor = (value: number) => PAD.top + plotHeight - (value / scale.max) * plotHeight;

  const xTickIndices = pickTickIndices(points.length, plotWidth);
  const endLabels = placeEndLabels(t, points, yFor);
  const active = activeIndex === null ? null : (points[activeIndex] ?? null);

  function handlePointer(event: React.PointerEvent<SVGSVGElement>) {
    const bounds = event.currentTarget.getBoundingClientRect();
    const offset = event.clientX - bounds.left - PAD.left;
    const step = points.length > 1 ? plotWidth / (points.length - 1) : plotWidth;
    const index = Math.round(offset / step);
    setActiveIndex(Math.min(points.length - 1, Math.max(0, index)));
  }

  function handleKey(event: React.KeyboardEvent<SVGSVGElement>) {
    if (event.key !== "ArrowLeft" && event.key !== "ArrowRight") {
      return;
    }
    event.preventDefault();
    const current = activeIndex ?? (event.key === "ArrowRight" ? -1 : points.length);
    const next = current + (event.key === "ArrowRight" ? 1 : -1);
    setActiveIndex(Math.min(points.length - 1, Math.max(0, next)));
  }

  return (
    <div className="flex flex-col gap-3">
      <div ref={containerRef} className="relative w-full">
        <svg
          width="100%"
          height={HEIGHT}
          viewBox={`0 0 ${Math.max(width, PAD.left + MIN_PLOT_WIDTH + PAD.right)} ${HEIGHT}`}
          role="img"
          aria-label={t("trendLabel", { days: points.length })}
          tabIndex={0}
          className="touch-pan-y outline-offset-4"
          onPointerMove={handlePointer}
          onPointerLeave={() => setActiveIndex(null)}
          onBlur={() => setActiveIndex(null)}
          onKeyDown={handleKey}
        >
          {/* Gridlines: solid hairlines, one step off the surface. */}
          {scale.ticks.map((tick) => (
            <g key={tick}>
              <line
                x1={PAD.left}
                x2={PAD.left + plotWidth}
                y1={yFor(tick)}
                y2={yFor(tick)}
                stroke="var(--grid)"
                strokeWidth={1}
              />
              <text
                x={PAD.left - 8}
                y={yFor(tick)}
                textAnchor="end"
                dominantBaseline="middle"
                fontSize={11}
                fill="var(--text-muted)"
                style={{ fontVariantNumeric: "tabular-nums" }}
              >
                {format.number(tick)}
              </text>
            </g>
          ))}

          <line
            x1={PAD.left}
            x2={PAD.left + plotWidth}
            y1={yFor(0)}
            y2={yFor(0)}
            stroke="var(--axis)"
            strokeWidth={1}
          />

          {xTickIndices.map((index) => (
            <text
              key={index}
              x={xFor(index)}
              y={HEIGHT - 10}
              textAnchor="middle"
              fontSize={11}
              fill="var(--text-muted)"
              style={{ fontVariantNumeric: "tabular-nums" }}
            >
              {formatMonthDay(format, points[index]!.date)}
            </text>
          ))}

          {activeIndex !== null ? (
            <line
              x1={xFor(activeIndex)}
              x2={xFor(activeIndex)}
              y1={PAD.top}
              y2={PAD.top + plotHeight}
              stroke="var(--axis)"
              strokeWidth={1}
            />
          ) : null}

          {SERIES.map((series) => {
            const path = points
              .map((point, index) => `${index === 0 ? "M" : "L"}${xFor(index)},${yFor(point[series.key])}`)
              .join(" ");
            const lastIndex = points.length - 1;
            return (
              <g key={series.key}>
                <path
                  d={path}
                  fill="none"
                  stroke={series.color}
                  strokeWidth={2}
                  strokeLinecap="round"
                  strokeLinejoin="round"
                />
                {/* End marker: 8px, ringed in the surface colour so overlaps stay legible. */}
                <circle
                  cx={xFor(lastIndex)}
                  cy={yFor(points[lastIndex]![series.key])}
                  r={4}
                  fill={series.color}
                  stroke="var(--surface-1)"
                  strokeWidth={2}
                />
                {activeIndex !== null ? (
                  <circle
                    cx={xFor(activeIndex)}
                    cy={yFor(points[activeIndex]![series.key])}
                    r={4}
                    fill={series.color}
                    stroke="var(--surface-1)"
                    strokeWidth={2}
                  />
                ) : null}
              </g>
            );
          })}

          {endLabels.map((label) => (
            <text
              key={label.key}
              x={PAD.left + plotWidth + 10}
              y={label.y}
              dominantBaseline="middle"
              fontSize={11}
              fill="var(--text-secondary)"
              style={{ fontVariantNumeric: "tabular-nums" }}
            >
              {label.text}
            </text>
          ))}
        </svg>

        {active !== null && activeIndex !== null ? (
          <Tooltip
            point={active}
            left={clamp(xFor(activeIndex), 90, Math.max(width, 180) - 90)}
          />
        ) : null}
      </div>

      <Legend />
    </div>
  );
}

function Tooltip({ point, left }: { point: CompanyTrendPoint; left: number }) {
  const t = useTranslations("Charts");
  const format = useFormatter();

  return (
    <div
      role="status"
      style={{ left, top: 8 }}
      className="pointer-events-none absolute w-44 -translate-x-1/2 rounded-lg border border-hairline-strong bg-surface p-2.5 shadow-lg"
    >
      <p className="text-xs text-ink-muted">{point.date}</p>
      <dl className="mt-1.5 flex flex-col gap-1">
        {SERIES.map((series) => (
          <div key={series.key} className="flex items-center gap-2">
            <span
              aria-hidden="true"
              className="h-0.5 w-3 shrink-0 rounded-full"
              style={{ backgroundColor: series.color }}
            />
            <dt className="text-xs text-ink-secondary">{t(series.labelKey)}</dt>
            <dd className="ml-auto text-sm font-semibold tabular-nums text-ink">
              {format.number(point[series.key])}
            </dd>
          </div>
        ))}
      </dl>
    </div>
  );
}

function Legend() {
  const t = useTranslations("Charts");
  return (
    <ul className="flex flex-wrap items-center gap-x-4 gap-y-1">
      {SERIES.map((series) => (
        <li key={series.key} className="flex items-center gap-1.5 text-xs text-ink-secondary">
          <span
            aria-hidden="true"
            className="h-0.5 w-4 rounded-full"
            style={{ backgroundColor: series.color }}
          />
          {t(series.labelKey)}
        </li>
      ))}
    </ul>
  );
}

/** Clean, integral tick steps — counts are whole postings. */
function niceScale(rawMax: number): { max: number; ticks: number[] } {
  if (rawMax <= 0) {
    return { max: 1, ticks: [0, 1] };
  }
  const magnitude = 10 ** Math.floor(Math.log10(Math.max(rawMax / 4, 1)));
  const step =
    [1, 2, 5, 10].map((multiplier) => multiplier * magnitude).find((candidate) => candidate >= rawMax / 4) ??
    10 * magnitude;
  const max = Math.ceil(rawMax / step) * step;
  const ticks: number[] = [];
  for (let value = 0; value <= max; value += step) {
    ticks.push(value);
  }
  return { max, ticks };
}

/** Roughly one label per 80px, always including the first and last date. */
function pickTickIndices(count: number, plotWidth: number): number[] {
  if (count <= 1) {
    return [0];
  }
  const desired = Math.max(2, Math.min(count, Math.floor(plotWidth / 80)));
  const indices = new Set<number>();
  for (let step = 0; step < desired; step += 1) {
    indices.add(Math.round((step * (count - 1)) / (desired - 1)));
  }
  return [...indices].sort((left, right) => left - right);
}

/**
 * Direct end labels, top-down, skipping any that would collide with one already
 * placed. A dropped label is not a lost value — the legend, tooltip, and table
 * all still carry it.
 */
function placeEndLabels(
  t: Translator<"Charts">,
  points: CompanyTrendPoint[],
  yFor: (value: number) => number,
): { key: string; y: number; text: string }[] {
  const last = points[points.length - 1];
  if (last === undefined) {
    return [];
  }
  const candidates = SERIES.map((series) => ({
    key: series.key,
    y: yFor(last[series.key]),
    text: t("endLabel", { label: t(series.labelKey), value: last[series.key] }),
  })).sort((left, right) => left.y - right.y);

  const placed: { key: string; y: number; text: string }[] = [];
  for (const candidate of candidates) {
    const previous = placed[placed.length - 1];
    if (previous === undefined || candidate.y - previous.y >= LABEL_MIN_GAP) {
      placed.push(candidate);
    }
  }
  return placed;
}

function clamp(value: number, min: number, max: number): number {
  return Math.min(Math.max(value, min), Math.max(min, max));
}
