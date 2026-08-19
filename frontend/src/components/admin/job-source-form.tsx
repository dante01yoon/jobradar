"use client";

import { useTranslations } from "next-intl";
import { useActionState, useState } from "react";

import { createJobSourceAction } from "@/app/admin/actions";
import { Field, FormMessage, SubmitButton } from "@/components/admin/form";
import type { CompanyOption } from "@/lib/api/companies";
import { IDLE_ACTION } from "@/lib/admin/action-state";
import type { SourceType } from "@/lib/api/types";

/**
 * The source shapes the repository README documents. `BROWSER` is deliberately
 * absent: the enum exists but no adapter implements it, so offering it here would
 * only produce failing crawls.
 *
 * `id` doubles as the message key under `Admin.Presets`, so a preset and its
 * label cannot drift apart.
 */
const PRESETS: {
  id:
    | "ashby-openai"
    | "ashby-linear"
    | "greenhouse-cloudflare"
    | "saramin-rss"
    | "wanted-html"
    | "jobkorea-html"
    | "json-fixture";
  sourceType: SourceType;
  externalCompanyKey: string;
  configuration: Record<string, unknown>;
}[] = [
  {
    id: "ashby-openai",
    sourceType: "API",
    externalCompanyKey: "openai",
    configuration: {
      provider: "ASHBY",
      board: "openai",
      rateLimitCapacity: 5,
      rateLimitRefillSeconds: 60,
    },
  },
  {
    id: "ashby-linear",
    sourceType: "API",
    externalCompanyKey: "linear",
    configuration: { provider: "ASHBY", board: "linear" },
  },
  {
    id: "greenhouse-cloudflare",
    sourceType: "API",
    externalCompanyKey: "cloudflare",
    configuration: { provider: "GREENHOUSE", board: "cloudflare" },
  },
  {
    id: "saramin-rss",
    sourceType: "RSS",
    externalCompanyKey: "saramin-fixture",
    configuration: { fixture: "fixtures/saramin-jobs.xml" },
  },
  {
    id: "wanted-html",
    sourceType: "HTML",
    externalCompanyKey: "wanted-fixture",
    configuration: { fixture: "fixtures/wanted-jobs.html" },
  },
  {
    id: "jobkorea-html",
    sourceType: "HTML",
    externalCompanyKey: "jobkorea-fixture",
    configuration: { fixture: "fixtures/jobkorea-jobs.html" },
  },
  {
    id: "json-fixture",
    sourceType: "FIXTURE",
    externalCompanyKey: "openai-fixture",
    configuration: { fixture: "fixtures/openai-jobs.json" },
  },
];

const SOURCE_TYPES: SourceType[] = ["API", "RSS", "HTML", "FIXTURE"];

export function JobSourceForm({ companies }: { companies: CompanyOption[] }) {
  const t = useTranslations("Admin.JobSources");
  const presets = useTranslations("Admin.Presets");
  const [state, formAction] = useActionState(createJobSourceAction, IDLE_ACTION);
  // Every field is uncontrolled and remounted together by `fieldsKey`, so a
  // preset fills them in one step and they can never drift out of sync with each
  // other the way a controlled/uncontrolled mix can after a server refresh.
  const [preset, setPreset] = useState<(typeof PRESETS)[number] | null>(null);
  const [presetVersion, setPresetVersion] = useState(0);

  function applyPreset(id: string) {
    setPreset(PRESETS.find((entry) => entry.id === id) ?? null);
    setPresetVersion((version) => version + 1);
  }

  const fieldsKey = `fields-${presetVersion}`;

  if (companies.length === 0) {
    return (
      <div className="jr-card p-4 text-sm text-ink-secondary">{t("needsCompany")}</div>
    );
  }

  return (
    <form action={formAction} className="jr-card flex flex-col gap-4 p-4">
      <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
        <Field id="source-preset" label={t("formPreset")}>
          <select
            id="source-preset"
            defaultValue=""
            onChange={(event) => applyPreset(event.target.value)}
            className="jr-field"
          >
            <option value="">{t("formPresetManual")}</option>
            {PRESETS.map((entry) => (
              <option key={entry.id} value={entry.id}>
                {presets(entry.id)}
              </option>
            ))}
          </select>
        </Field>

        <Field id="source-company" label={t("formCompany")}>
          <select id="source-company" name="companyId" required className="jr-field">
            {companies.map((company) => (
              <option key={company.id} value={company.id}>
                {company.name} (#{company.id})
              </option>
            ))}
          </select>
        </Field>

        <Field id="source-type" label={t("formType")} hint={t("formTypeHint")}>
          <select
            id="source-type"
            key={fieldsKey}
            name="sourceType"
            defaultValue={preset?.sourceType ?? "API"}
            className="jr-field"
          >
            {SOURCE_TYPES.map((type) => (
              <option key={type} value={type}>
                {type}
              </option>
            ))}
          </select>
        </Field>

        <Field id="source-interval" label={t("formInterval")}>
          <input
            id="source-interval"
            name="crawlIntervalSeconds"
            type="number"
            min={1}
            step={1}
            defaultValue={3600}
            required
            className="jr-field"
          />
        </Field>
      </div>

      <Field id="source-key" label={t("formKey")} hint={t("formKeyHint")}>
        <input
          id="source-key"
          key={fieldsKey}
          name="externalCompanyKey"
          type="text"
          maxLength={200}
          required
          defaultValue={preset?.externalCompanyKey ?? ""}
          placeholder={t("formKeyPlaceholder")}
          className="jr-field"
        />
      </Field>

      <Field
        id="source-configuration"
        label={t("formConfiguration")}
        hint={t("formConfigurationHint")}
      >
        <textarea
          id="source-configuration"
          key={fieldsKey}
          name="configuration"
          rows={6}
          required
          defaultValue={
            preset === null ? "{}" : JSON.stringify(preset.configuration, null, 2)
          }
          spellCheck={false}
          className="jr-field font-mono text-xs"
        />
      </Field>

      <div className="flex items-center gap-3">
        <SubmitButton pendingLabel={t("formSubmitPending")}>{t("formSubmit")}</SubmitButton>
        <FormMessage state={state} />
      </div>
    </form>
  );
}
