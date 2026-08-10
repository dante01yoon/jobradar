import type { Metadata } from "next";
import Link from "next/link";

import { LoginForm } from "@/components/admin/login-form";
import { Notice } from "@/components/notice";
import type { RawSearchParams } from "@/lib/search-params";
import { sanitizeNextPath } from "@/lib/admin/auth";

export const dynamic = "force-dynamic";

export const metadata: Metadata = { title: "로그인" };

export default async function AdminLoginPage({
  searchParams,
}: {
  searchParams: Promise<RawSearchParams>;
}) {
  const params = await searchParams;
  const nextRaw = params["next"];
  const next = sanitizeNextPath(
    typeof nextRaw === "string" ? nextRaw : (nextRaw?.[0] ?? null),
  );
  const expired = params["reason"] === "expired";

  return (
    <main
      id="main"
      className="mx-auto flex min-h-dvh max-w-md flex-col justify-center gap-5 px-4 py-12"
    >
      <header className="flex flex-col gap-1">
        <p className="text-xs font-medium uppercase tracking-wider text-ink-muted">JobRadar</p>
        <h1 className="text-xl font-semibold tracking-tight text-ink">관리자 로그인</h1>
        <p className="text-sm text-ink-secondary">
          <code className="rounded bg-inset px-1 py-0.5 text-xs">ROLE_ADMIN</code> 계정만 콘솔에
          접근할 수 있습니다.
        </p>
      </header>

      {expired ? (
        <Notice tone="warning" title="세션이 만료되었습니다">
          <p>갱신 토큰이 만료되었거나 회수되었습니다. 다시 로그인하세요.</p>
        </Notice>
      ) : null}

      <LoginForm next={next} />

      <p className="text-xs text-ink-muted">
        <Link href="/" className="text-accent underline-offset-4 hover:underline">
          공개 화면으로 돌아가기
        </Link>
      </p>
    </main>
  );
}
