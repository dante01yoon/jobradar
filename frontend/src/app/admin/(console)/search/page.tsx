import type { Metadata } from "next";
import { useTranslations } from "next-intl";
import { getTranslations } from "next-intl/server";

import { Panel } from "@/components/admin/panel";
import { ReindexForm } from "@/components/admin/reindex-form";
import { Notice } from "@/components/notice";
import { requireAdminSession } from "@/lib/admin/auth";

export const dynamic = "force-dynamic";

export async function generateMetadata(): Promise<Metadata> {
  const t = await getTranslations("Metadata");
  return { title: t("adminSearchIndex") };
}

export default async function AdminSearchPage() {
  await requireAdminSession("/admin/search");
  return <SearchIndexScreen />;
}

function SearchIndexScreen() {
  const t = useTranslations("Admin.SearchIndex");
  const code = (chunks: React.ReactNode) => <code>{chunks}</code>;

  return (
    <>
      <header className="flex flex-col gap-1">
        <h1 className="text-xl font-semibold tracking-tight text-ink">{t("title")}</h1>
        <p className="text-sm text-ink-secondary">{t("subtitle")}</p>
      </header>

      <Notice tone="warning" title={t("warningTitle")}>
        <ul className="ml-4 list-disc space-y-1">
          <li>{t.rich("warningTimeout", { code })}</li>
          <li>{t("warningNoDowntime")}</li>
          <li>{t("warningResumable")}</li>
        </ul>
      </Notice>

      <Panel title={t("panelTitle")} description={t("panelDescription")}>
        <div className="p-4">
          <ReindexForm />
        </div>
      </Panel>

      <p className="text-xs text-ink-muted">{t.rich("runbook", { code })}</p>
    </>
  );
}
