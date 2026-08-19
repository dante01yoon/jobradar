import type { Metadata } from "next";
import Link from "next/link";
import { useTranslations } from "next-intl";
import { getTranslations } from "next-intl/server";

import { LoginForm } from "@/components/admin/login-form";
import { Notice } from "@/components/notice";
import type { RawSearchParams } from "@/lib/search-params";
import { sanitizeNextPath } from "@/lib/admin/auth";

export const dynamic = "force-dynamic";

export async function generateMetadata(): Promise<Metadata> {
  const t = await getTranslations("Metadata");
  return { title: t("adminLogin") };
}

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

  return <LoginScreen next={next} expired={expired} />;
}

function LoginScreen({ next, expired }: { next: string; expired: boolean }) {
  const t = useTranslations("Admin.Login");

  return (
    <main
      id="main"
      className="mx-auto flex min-h-dvh max-w-md flex-col justify-center gap-5 px-4 py-12"
    >
      <header className="flex flex-col gap-1">
        <p className="text-xs font-medium uppercase tracking-wider text-ink-muted">JobRadar</p>
        <h1 className="text-xl font-semibold tracking-tight text-ink">{t("heading")}</h1>
        <p className="text-sm text-ink-secondary">
          {t.rich("roleNote", {
            code: (chunks) => (
              <code className="rounded bg-inset px-1 py-0.5 text-xs">{chunks}</code>
            ),
          })}
        </p>
      </header>

      {expired ? (
        <Notice tone="warning" title={t("expiredTitle")}>
          <p>{t("expiredDetail")}</p>
        </Notice>
      ) : null}

      <LoginForm next={next} />

      <p className="text-xs text-ink-muted">
        <Link href="/" className="text-accent underline-offset-4 hover:underline">
          {t("backToPublic")}
        </Link>
      </p>
    </main>
  );
}
