import Link from "next/link";
import { useFormatter, useTranslations } from "next-intl";

export type BarItem = {
  key: string;
  label: string;
  value: number;
  /** Optional drill-down — the whole row becomes the link target. */
  href?: string;
};

/**
 * Horizontal bars for magnitude across categories.
 *
 * One series, so one colour for every bar (a value ramp here would double-encode
 * the length the bar already shows) and no legend — the card title names it.
 * Every bar is directly labelled, which is also the relief the light-mode palette
 * requires, and the card's table twin carries the full, untruncated names.
 */
export function BarList({ items }: { items: BarItem[] }) {
  const t = useTranslations("Charts");
  const format = useFormatter();

  if (items.length === 0) {
    return <p className="py-10 text-center text-sm text-ink-muted">{t("barEmpty")}</p>;
  }

  const max = Math.max(...items.map((item) => item.value), 1);

  return (
    <ol className="flex flex-col gap-0.5">
      {items.map((item) => {
        const ratio = item.value / max;
        const tooltip = t("barTooltip", { label: item.label, value: item.value });
        const row = (
          <>
            <span className="truncate text-sm text-ink" title={item.label}>
              {item.label}
            </span>
            <span className="flex h-3 items-center">
              <span
                aria-hidden="true"
                className="h-3 rounded-r-[4px] bg-series-1"
                style={{
                  width: `${(ratio * 100).toFixed(2)}%`,
                  minWidth: item.value > 0 ? "3px" : 0,
                }}
              />
            </span>
            <span className="text-right text-sm tabular-nums text-ink-secondary">
              {format.number(item.value)}
            </span>
          </>
        );

        const className =
          "grid min-h-9 grid-cols-[minmax(0,7rem)_1fr_3.25rem] items-center gap-3 rounded-lg px-2 py-1.5 transition-colors sm:grid-cols-[minmax(0,11rem)_1fr_3.75rem]";

        return (
          <li key={item.key}>
            {item.href ? (
              <Link href={item.href} title={tooltip} className={`${className} hover:bg-inset`}>
                {row}
              </Link>
            ) : (
              <div title={tooltip} className={className}>
                {row}
              </div>
            )}
          </li>
        );
      })}
    </ol>
  );
}
