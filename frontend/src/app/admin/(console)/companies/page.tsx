import type { Metadata } from "next";
import { redirect } from "next/navigation";

import { CompanyForm } from "@/components/admin/company-form";
import { LoadError } from "@/components/admin/load-error";
import { EmptyRow, Panel, TableScroll, Td, Th } from "@/components/admin/panel";
import { requireAdminSession } from "@/lib/admin/auth";
import { firstFailure, isSessionExpired, settle, valueOr } from "@/lib/admin/load";
import { listAdminCompanies, listJobSources } from "@/lib/api/admin";
import { formatDateTime, formatNumber } from "@/lib/format";

export const dynamic = "force-dynamic";
export const metadata: Metadata = { title: "기업" };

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
      <header className="flex flex-col gap-1">
        <h1 className="text-xl font-semibold tracking-tight text-ink">기업</h1>
        <p className="text-sm text-ink-secondary">
          수집 대상 기업입니다. 기업을 먼저 등록해야 출처를 붙일 수 있습니다.
        </p>
      </header>

      {failure !== undefined ? <LoadError error={failure} /> : null}

      <CompanyForm />

      <Panel title="등록된 기업" description={`${formatNumber(companyList.length)}개`}>
        {companyList.length === 0 ? (
          <EmptyRow>등록된 기업이 없습니다. 위에서 첫 기업을 추가하세요.</EmptyRow>
        ) : (
          <TableScroll>
            <table className="w-full border-collapse">
              <thead>
                <tr className="border-b border-hairline">
                  <Th>ID</Th>
                  <Th>이름</Th>
                  <Th numeric>출처</Th>
                  <Th>등록</Th>
                </tr>
              </thead>
              <tbody>
                {companyList.map((company) => (
                  <tr key={company.id} className="border-b border-hairline last:border-0">
                    <Td mono>#{company.id}</Td>
                    <Td>
                      <span className="text-ink">{company.name}</span>
                    </Td>
                    <Td numeric>
                      {formatNumber(
                        sourceList.filter((source) => source.companyId === company.id).length,
                      )}
                    </Td>
                    <Td>{formatDateTime(company.createdAt)}</Td>
                  </tr>
                ))}
              </tbody>
            </table>
          </TableScroll>
        )}
      </Panel>
    </>
  );
}
