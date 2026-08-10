export function Panel({
  title,
  description,
  action,
  children,
}: {
  title: string;
  description?: string;
  action?: React.ReactNode;
  children: React.ReactNode;
}) {
  return (
    <section className="jr-card flex flex-col">
      <header className="flex flex-wrap items-start justify-between gap-3 border-b border-hairline px-4 py-3">
        <div className="min-w-0">
          <h2 className="text-sm font-semibold text-ink">{title}</h2>
          {description ? <p className="mt-0.5 text-xs text-ink-muted">{description}</p> : null}
        </div>
        {action}
      </header>
      {children}
    </section>
  );
}

export function EmptyRow({ children }: { children: React.ReactNode }) {
  return <p className="px-4 py-10 text-center text-sm text-ink-muted">{children}</p>;
}

/** Wide tables scroll inside the panel — the page body never scrolls sideways. */
export function TableScroll({ children }: { children: React.ReactNode }) {
  return <div className="overflow-x-auto">{children}</div>;
}

export function Th({
  children,
  numeric,
}: {
  children: React.ReactNode;
  numeric?: boolean;
}) {
  return (
    <th
      scope="col"
      className={`whitespace-nowrap px-4 py-2 text-xs font-medium text-ink-muted ${
        numeric ? "text-right" : "text-left"
      }`}
    >
      {children}
    </th>
  );
}

export function Td({
  children,
  numeric,
  mono,
}: {
  children: React.ReactNode;
  numeric?: boolean;
  mono?: boolean;
}) {
  return (
    <td
      className={`px-4 py-2.5 align-top text-sm ${numeric ? "text-right tabular-nums" : "text-left"} ${
        mono ? "font-mono text-xs" : ""
      } text-ink-secondary`}
    >
      {children}
    </td>
  );
}
