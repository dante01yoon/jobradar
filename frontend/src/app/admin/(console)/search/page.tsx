import type { Metadata } from "next";

import { Panel } from "@/components/admin/panel";
import { ReindexForm } from "@/components/admin/reindex-form";
import { Notice } from "@/components/notice";
import { requireAdminSession } from "@/lib/admin/auth";

export const dynamic = "force-dynamic";
export const metadata: Metadata = { title: "검색 색인" };

export default async function AdminSearchPage() {
  await requireAdminSession("/admin/search");

  return (
    <>
      <header className="flex flex-col gap-1">
        <h1 className="text-xl font-semibold tracking-tight text-ink">검색 색인</h1>
        <p className="text-sm text-ink-secondary">
          MySQL의 공고를 새 인덱스로 다시 색인하고 alias를 교체합니다.
        </p>
      </header>

      <Notice tone="warning" title="실행 전에 확인하세요">
        <ul className="ml-4 list-disc space-y-1">
          <li>
            요청은 색인이 끝날 때까지 응답하지 않습니다. 공고 수가 많으면 몇 분이 걸리고, HTTP
            타임아웃(<code>JOBRADAR_API_TIMEOUT_MS</code>)에 먼저 걸릴 수 있습니다. 그 경우에도
            백엔드의 색인 작업 자체는 계속 진행됩니다.
          </li>
          <li>교체가 끝나기 전까지 조회는 기존 alias로 계속 처리되므로 검색 중단은 없습니다.</li>
          <li>중단된 재색인은 다시 실행하면 이어서 진행됩니다.</li>
        </ul>
      </Notice>

      <Panel
        title="무중단 재색인"
        description="새 인덱스 dual-write 후 alias swap · POST /api/v1/admin/search/reindex"
      >
        <div className="p-4">
          <ReindexForm />
        </div>
      </Panel>

      <p className="text-xs text-ink-muted">
        매핑 변경, 색인 손상 복구, Nori 분석기 설정 변경 뒤에 사용합니다. 절차는 저장소의{" "}
        <code>docs/runbooks/operations.md</code>를 따르세요.
      </p>
    </>
  );
}
