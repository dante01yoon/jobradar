import { useFormatter, useTranslations } from "next-intl";

import { EMPTY } from "@/lib/format";

export type TableColumn = {
  key: string;
  header: string;
  numeric?: boolean;
};

export type TableRow = Record<string, string | number>;

/**
 * The table twin every chart ships with. It is the WCAG-clean equivalent: no
 * value on this page is reachable only through colour or hover.
 */
export function DataTable({ columns, rows }: { columns: TableColumn[]; rows: TableRow[] }) {
  const t = useTranslations("Charts");
  const format = useFormatter();

  if (rows.length === 0) {
    return <p className="px-1 py-6 text-center text-sm text-ink-muted">{t("tableEmpty")}</p>;
  }
  return (
    <div className="overflow-x-auto">
      <table className="w-full border-collapse text-sm">
        <thead>
          <tr className="border-b border-hairline">
            {columns.map((column) => (
              <th
                key={column.key}
                scope="col"
                className={`px-2 py-2 text-xs font-medium text-ink-muted ${
                  column.numeric ? "text-right" : "text-left"
                }`}
              >
                {column.header}
              </th>
            ))}
          </tr>
        </thead>
        <tbody>
          {rows.map((row, index) => (
            <tr key={index} className="border-b border-hairline last:border-0">
              {columns.map((column) => {
                const value = row[column.key];
                return (
                  <td
                    key={column.key}
                    className={`px-2 py-2 ${
                      column.numeric
                        ? "text-right tabular-nums text-ink"
                        : "text-left text-ink-secondary"
                    }`}
                  >
                    {typeof value === "number" ? format.number(value) : (value ?? EMPTY)}
                  </td>
                );
              })}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
