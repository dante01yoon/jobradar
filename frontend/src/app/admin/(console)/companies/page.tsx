import type { Metadata } from "next";
import { redirect } from "next/navigation";
import { useFormatter, useTranslations } from "next-intl";
import { getTranslations } from "next-intl/server";

import { CompanyForm } from "@/components/admin/company-form";
import { LoadError } from "@/components/admin/load-error";
import { EmptyRow, Panel, TableScroll, Td, Th } from "@/components/admin/panel";
import { requireAdminSession } from "@/lib/admin/auth";
import { firstFailure, isSessionExpired, settle, valueOr } from "@/lib/admin/load";
import { listAdminCompanies, listJobSources } from "@/lib/api/admin";
import type { CompanyView, JobSourceView } from "@/lib/api/types";
import { formatDateTime } from "@/lib/format";

export const dynamic = "force-dynamic";

export async function generateMetadata(): Promise<Metadata> {
  const t = await getTranslations("Metadata");
  return { title: t("adminCompanies") };
}

export default async function AdminCompaniesPage() {
  const session = await requireAdminSession("/admin/companies");

  const [companies, sources] = await Promise.all([
    settle(() => listAdminCompanies(session)),
    settle(() => listJobSources(session)),
  ]);
  if (isSessionExpired([companies, sources])) {
    redirect("/admin/login?reason=expired&next=%2Fadmin%2Fcompanies");
  }

  const companyList = valueOr(companies, []);
  const sourceList = valueOr(sources, []);
  const failure = firstFailure([companies, sources]);

  return (
    <>
      <Header />

      {failure !== undefined ? <LoadError error={failure} /> : null}

      <CompanyForm />

      <CompanyTable companies={companyList} sources={sourceList} />
    </>
  );
}

function Header() {
  const t = useTranslations("Admin.Companies");
  return (
    <header className="flex flex-col gap-1">
      <h1 className="text-xl font-semibold tracking-tight text-ink">{t("title")}</h1>
      <p className="text-sm text-ink-secondary">{t("subtitle")}</p>
    </header>
  );
}

function CompanyTable({
  companies,
  sources,
}: {
  companies: CompanyView[];
  sources: JobSourceView[];
}) {
  const t = useTranslations("Admin.Companies");
  const format = useFormatter();

  return (
    <Panel title={t("panelTitle")} description={t("panelDescription", { count: companies.length })}>
      {companies.length === 0 ? (
        <EmptyRow>{t("empty")}</EmptyRow>
      ) : (
        <TableScroll>
          <table className="w-full border-collapse">
            <thead>
              <tr className="border-b border-hairline">
                <Th>{t("id")}</Th>
                <Th>{t("name")}</Th>
                <Th numeric>{t("sources")}</Th>
                <Th>{t("createdAt")}</Th>
              </tr>
            </thead>
            <tbody>
              {companies.map((company) => (
                <tr key={company.id} className="border-b border-hairline last:border-0">
                  <Td mono>#{company.id}</Td>
                  <Td>
                    <span className="text-ink">{company.name}</span>
                  </Td>
                  <Td numeric>
                    {format.number(
                      sources.filter((source) => source.companyId === company.id).length,
                    )}
                  </Td>
                  <Td>{formatDateTime(format, company.createdAt)}</Td>
                </tr>
              ))}
            </tbody>
          </table>
        </TableScroll>
      )}
    </Panel>
  );
}
