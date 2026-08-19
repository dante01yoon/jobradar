"use client";

import { useTranslations } from "next-intl";
import { useRef } from "react";

import { useFilterNavigation } from "@/components/filter-navigation";
import type { CompanyOption } from "@/lib/api/companies";
import type { SearchQuery } from "@/lib/api/postings";
import {
  DEFAULT_PAGE_SIZE,
  PAGE_SIZE_OPTIONS,
  STATUS_OPTIONS,
  hasActiveFilters,
  statusLabelKey,
} from "@/lib/search-params";

/**
 * One filter row above everything it scopes. Selects submit on change; the text
 * field submits on Enter or via the button. Every change resets to page 0 —
 * staying on page 7 of a different result set is never what the reader meant.
 */
export function SearchFilters({
  query,
  locations,
  companies,
}: {
  query: SearchQuery;
  locations: string[];
  companies: CompanyOption[];
}) {
  const t = useTranslations("SearchFilters");
  const status = useTranslations("Status");
  const { navigate } = useFilterNavigation();
  const formRef = useRef<HTMLFormElement>(null);

  function submit(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const data = new FormData(event.currentTarget);
    const params = new URLSearchParams();

    const text = String(data.get("q") ?? "").trim();
    if (text) params.set("q", text);

    const location = String(data.get("location") ?? "");
    if (location) params.set("location", location);

    const companyId = String(data.get("companyId") ?? "").trim();
    if (companyId && Number(companyId) > 0) params.set("companyId", companyId);

    // The API filters by range overlap, so one "years of experience" value maps to
    // both bounds: it keeps postings whose range contains that year.
    const career = String(data.get("career") ?? "").trim();
    if (career !== "" && Number.isInteger(Number(career)) && Number(career) >= 0) {
      params.set("careerMin", career);
      params.set("careerMax", career);
    }

    const statusValue = String(data.get("status") ?? "OPEN");
    if (statusValue !== "OPEN") params.set("status", statusValue);

    const size = String(data.get("size") ?? DEFAULT_PAGE_SIZE);
    if (Number(size) !== DEFAULT_PAGE_SIZE) params.set("size", size);

    const queryString = params.toString();
    navigate(queryString ? `/?${queryString}` : "/");
  }

  const autoSubmit = () => formRef.current?.requestSubmit();
  const career = query.careerMin ?? query.careerMax ?? "";

  return (
    <form
      ref={formRef}
      onSubmit={submit}
      // Remounts when the URL changes so the fields always mirror the applied query.
      key={JSON.stringify(query)}
      className="jr-card p-3 sm:p-4"
    >
      <div className="flex flex-col gap-3 lg:flex-row lg:items-end">
        <div className="min-w-0 flex-1">
          <label className="jr-label" htmlFor="filter-q">
            {t("query")}
          </label>
          <div className="flex gap-2">
            <input
              id="filter-q"
              name="q"
              type="search"
              defaultValue={query.query ?? ""}
              placeholder={t("queryPlaceholder")}
              className="jr-field"
              autoComplete="off"
            />
            <button
              type="submit"
              className="shrink-0 rounded-lg bg-accent px-4 py-2 text-sm font-medium text-accent-ink transition-colors hover:bg-accent-hover"
            >
              {t("submit")}
            </button>
          </div>
        </div>

        <div className="grid grid-cols-2 gap-3 sm:grid-cols-4 lg:w-auto">
          <Field id="filter-location" label={t("location")}>
            <select
              id="filter-location"
              name="location"
              defaultValue={query.location ?? ""}
              onChange={autoSubmit}
              className="jr-field"
            >
              <option value="">{t("all")}</option>
              {/* A hand-typed location would silently return nothing: the index
                  filters `location.keyword` by exact term. These come from the
                  analytics regions, so every option is a value that exists. */}
              {locations.map((location) => (
                <option key={location} value={location}>
                  {location}
                </option>
              ))}
              {query.location && !locations.includes(query.location) ? (
                <option value={query.location}>{query.location}</option>
              ) : null}
            </select>
          </Field>

          <Field id="filter-company" label={t("company")}>
            {companies.length > 0 ? (
              <select
                id="filter-company"
                name="companyId"
                defaultValue={query.companyId ? String(query.companyId) : ""}
                onChange={autoSubmit}
                className="jr-field"
              >
                <option value="">{t("all")}</option>
                {companies.map((company) => (
                  <option key={company.id} value={company.id}>
                    {company.name}
                  </option>
                ))}
              </select>
            ) : (
              <input
                id="filter-company"
                name="companyId"
                type="number"
                min={1}
                step={1}
                inputMode="numeric"
                defaultValue={query.companyId ?? ""}
                placeholder={t("companyIdPlaceholder")}
                className="jr-field"
              />
            )}
          </Field>

          <Field id="filter-career" label={t("career")}>
            <input
              id="filter-career"
              name="career"
              type="number"
              min={0}
              max={50}
              step={1}
              inputMode="numeric"
              defaultValue={career}
              placeholder={t("careerPlaceholder")}
              className="jr-field"
            />
          </Field>

          <Field id="filter-status" label={t("status")}>
            <select
              id="filter-status"
              name="status"
              defaultValue={query.status}
              onChange={autoSubmit}
              className="jr-field"
            >
              {STATUS_OPTIONS.map((option) => (
                <option key={statusLabelKey(option)} value={option}>
                  {status(statusLabelKey(option))}
                </option>
              ))}
            </select>
          </Field>
        </div>
      </div>

      <div className="mt-3 flex items-center justify-between gap-3 border-t border-hairline pt-3">
        <p className="text-xs text-ink-muted">{t("careerHint")}</p>
        <div className="flex items-center gap-3">
          {hasActiveFilters(query) ? (
            <button
              type="button"
              onClick={() => navigate("/")}
              className="text-xs font-medium text-accent underline-offset-4 hover:underline"
            >
              {t("reset")}
            </button>
          ) : null}
          <label className="flex items-center gap-1.5 text-xs text-ink-secondary">
            {t("pageSize")}
            <select
              name="size"
              defaultValue={String(query.size)}
              onChange={autoSubmit}
              className="jr-field w-auto py-1"
            >
              {PAGE_SIZE_OPTIONS.map((size) => (
                <option key={size} value={size}>
                  {size}
                </option>
              ))}
            </select>
          </label>
        </div>
      </div>
    </form>
  );
}

function Field({
  id,
  label,
  children,
}: {
  id: string;
  label: string;
  children: React.ReactNode;
}) {
  return (
    <div className="min-w-0">
      <label className="jr-label" htmlFor={id}>
        {label}
      </label>
      {children}
    </div>
  );
}
