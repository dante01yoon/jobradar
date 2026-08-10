/**
 * A single number is a figure, not a chart. Both use proportional figures —
 * `tabular-nums` is reserved for columns that align vertically.
 */
export function HeroFigure({
  label,
  value,
  hint,
}: {
  label: string;
  value: string;
  hint?: string;
}) {
  return (
    <div className="jr-card flex flex-col justify-center px-5 py-6">
      <p className="text-xs text-ink-muted">{label}</p>
      <p className="mt-1 text-5xl font-semibold leading-none tracking-tight text-ink">{value}</p>
      {hint ? <p className="mt-2 text-xs text-ink-muted">{hint}</p> : null}
    </div>
  );
}

export function StatTile({
  label,
  value,
  hint,
}: {
  label: string;
  value: string;
  hint?: string;
}) {
  return (
    <div className="jr-card flex flex-col justify-center px-4 py-4">
      <p className="text-xs text-ink-muted">{label}</p>
      <p className="mt-1 truncate text-xl font-semibold leading-tight text-ink" title={value}>
        {value}
      </p>
      {hint ? <p className="mt-1 text-xs text-ink-muted">{hint}</p> : null}
    </div>
  );
}
