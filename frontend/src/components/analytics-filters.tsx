"use client";

import { useTranslations } from "next-intl";
import { useRef } from "react";

import { useFilterNavigation } from "@/components/filter-navigation";
import type { CompanyOption } from "@/lib/api/companies";
import { DAY_OPTIONS, TOP_OPTIONS, type AnalyticsQuery } from "@/lib/analytics-params";

/**
 * One filter row above every chart on the page — never a control inside a chart
 * card, so all the numbers below always describe the same slice.
 */
export function AnalyticsFilters({
  query,
  companies,
}: {
  query: AnalyticsQuery;
  companies: CompanyOption[];
}) {
  const t = useTranslations("AnalyticsFilters");
  const { navigate } = useFilterNavigation();
  const formRef = useRef<HTMLFormElement>(null);

  function submit(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const data = new FormData(event.currentTarget);
    const params = new URLSearchParams();

    const top = String(data.get("top") ?? "");
    if (top && Number(top) !== TOP_OPTIONS[0]) params.set("top", top);

    const companyId = String(data.get("companyId") ?? "").trim();
    if (companyId && Number(companyId) > 0) params.set("companyId", companyId);

    const days = String(data.get("days") ?? "");
    if (days && Number(days) !== DAY_OPTIONS[1]) params.set("days", days);

    const queryString = params.toString();
    navigate(queryString ? `/analytics?${queryString}` : "/analytics");
  }

  const autoSubmit = () => formRef.current?.requestSubmit();

  return (
    <form
      ref={formRef}
      onSubmit={submit}
      key={JSON.stringify(query)}
      className="jr-card flex flex-wrap items-end gap-3 p-3 sm:p-4"
    >
      <div className="w-32">
        <label className="jr-label" htmlFor="analytics-top">
          {t("top")}
        </label>
        <select
          id="analytics-top"
          name="top"
          defaultValue={String(query.top)}
          onChange={autoSubmit}
          className="jr-field"
        >
          {TOP_OPTIONS.map((option) => (
            <option key={option} value={option}>
              {t("topOption", { count: option })}
            </option>
          ))}
        </select>
      </div>

      <div className="w-52">
        <label className="jr-label" htmlFor="analytics-company">
          {t("company")}
        </label>
        {companies.length > 0 ? (
          <select
            id="analytics-company"
            name="companyId"
            defaultValue={query.companyId ? String(query.companyId) : ""}
            onChange={autoSubmit}
            className="jr-field"
          >
            <option value="">{t("companyNone")}</option>
            {companies.map((company) => (
              <option key={company.id} value={company.id}>
                {company.name}
              </option>
            ))}
          </select>
        ) : (
          <div className="flex gap-2">
            <input
              id="analytics-company"
              name="companyId"
              type="number"
              min={1}
              step={1}
              inputMode="numeric"
              defaultValue={query.companyId ?? ""}
              placeholder={t("companyIdPlaceholder")}
              className="jr-field"
            />
            <button
              type="submit"
              className="shrink-0 rounded-lg border border-hairline px-3 text-sm text-ink-secondary transition-colors hover:bg-inset hover:text-ink"
            >
              {t("apply")}
            </button>
          </div>
        )}
      </div>

      <div className="w-32">
        <label className="jr-label" htmlFor="analytics-days">
          {t("days")}
        </label>
        <select
          id="analytics-days"
          name="days"
          defaultValue={String(query.days)}
          onChange={autoSubmit}
          className="jr-field"
        >
          {DAY_OPTIONS.map((option) => (
            <option key={option} value={option}>
              {t("daysOption", { days: option })}
            </option>
          ))}
        </select>
      </div>
    </form>
  );
}
