"use client";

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
 */
const PRESETS: {
  id: string;
  label: string;
  sourceType: SourceType;
  externalCompanyKey: string;
  configuration: Record<string, unknown>;
}[] = [
  {
    id: "ashby-openai",
    label: "Ashby 공식 API — OpenAI",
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
    label: "Ashby 공식 API — Linear",
    sourceType: "API",
    externalCompanyKey: "linear",
    configuration: { provider: "ASHBY", board: "linear" },
  },
  {
    id: "greenhouse-cloudflare",
    label: "Greenhouse 공식 API — Cloudflare",
    sourceType: "API",
    externalCompanyKey: "cloudflare",
    configuration: { provider: "GREENHOUSE", board: "cloudflare" },
  },
  {
    id: "saramin-rss",
    label: "사람인 모의 RSS (fixture)",
    sourceType: "RSS",
    externalCompanyKey: "saramin-fixture",
    configuration: { fixture: "fixtures/saramin-jobs.xml" },
  },
  {
    id: "wanted-html",
    label: "원티드 모의 HTML (fixture)",
    sourceType: "HTML",
    externalCompanyKey: "wanted-fixture",
    configuration: { fixture: "fixtures/wanted-jobs.html" },
  },
  {
    id: "jobkorea-html",
    label: "잡코리아 모의 HTML (fixture)",
    sourceType: "HTML",
    externalCompanyKey: "jobkorea-fixture",
    configuration: { fixture: "fixtures/jobkorea-jobs.html" },
  },
  {
    id: "json-fixture",
    label: "결정적 JSON 테스트 (fixture)",
    sourceType: "FIXTURE",
    externalCompanyKey: "openai-fixture",
    configuration: { fixture: "fixtures/openai-jobs.json" },
  },
];

const SOURCE_TYPES: SourceType[] = ["API", "RSS", "HTML", "FIXTURE"];

export function JobSourceForm({ companies }: { companies: CompanyOption[] }) {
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
      <div className="jr-card p-4 text-sm text-ink-secondary">
        출처를 등록하려면 기업이 먼저 필요합니다. 기업 탭에서 하나 등록하세요.
      </div>
    );
  }

  return (
    <form action={formAction} className="jr-card flex flex-col gap-4 p-4">
      <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
        <Field id="source-preset" label="프리셋">
          <select
            id="source-preset"
            defaultValue=""
            onChange={(event) => applyPreset(event.target.value)}
            className="jr-field"
          >
            <option value="">직접 입력</option>
            {PRESETS.map((preset) => (
              <option key={preset.id} value={preset.id}>
                {preset.label}
              </option>
            ))}
          </select>
        </Field>

        <Field id="source-company" label="기업">
          <select id="source-company" name="companyId" required className="jr-field">
            {companies.map((company) => (
              <option key={company.id} value={company.id}>
                {company.name} (#{company.id})
              </option>
            ))}
          </select>
        </Field>

        <Field id="source-type" label="출처 유형" hint="BROWSER 어댑터는 구현되어 있지 않습니다.">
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

        <Field id="source-interval" label="수집 주기 (초)">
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

      <Field
        id="source-key"
        label="외부 식별자"
        hint="출처 쪽의 board·회사 키. 최대 200자."
      >
        <input
          id="source-key"
          key={fieldsKey}
          name="externalCompanyKey"
          type="text"
          maxLength={200}
          required
          defaultValue={preset?.externalCompanyKey ?? ""}
          placeholder="예: cloudflare"
          className="jr-field"
        />
      </Field>

      <Field
        id="source-configuration"
        label="configuration (JSON)"
        hint="API는 provider·board, RSS/HTML/FIXTURE는 classpath fixture 경로를 받습니다."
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
        <SubmitButton pendingLabel="등록 중…">출처 등록</SubmitButton>
        <FormMessage state={state} />
      </div>
    </form>
  );
}
