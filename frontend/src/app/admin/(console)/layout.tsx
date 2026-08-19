import Link from "next/link";
import { getTranslations } from "next-intl/server";

import { logoutAction } from "@/app/admin/actions";
import { AdminNav } from "@/components/admin/admin-nav";
import { LanguageToggle } from "@/components/language-toggle";
import { RadarMark } from "@/components/site-header";
import { SkipLink } from "@/components/skip-link";
import { ThemeToggle } from "@/components/theme-toggle";
import { readSession } from "@/lib/admin/session";

export const dynamic = "force-dynamic";

export default async function AdminConsoleLayout({
  children,
}: {
  children: React.ReactNode;
}) {
  // Layouts do not know the requested path, so the redirect is left to each
  // page's `requireAdminSession`, which can carry `next` and bounce through the
  // refresh route. Here we only keep the shell off the screen when there is no
  // session to render it with.
  const session = await readSession();
  if (session === null) {
    return children;
  }

  const t = await getTranslations("Admin.Layout");

  return (
    <div className="flex min-h-dvh flex-col">
      <SkipLink />
      <header className="sticky top-0 z-30 border-b border-hairline bg-plane/85 backdrop-blur-md">
        <div className="mx-auto flex h-14 max-w-6xl items-center gap-3 px-4">
          <Link
            href="/admin"
            className="flex shrink-0 items-center gap-2 text-[0.9375rem] font-semibold tracking-tight text-ink"
          >
            <RadarMark size={20} />
            JobRadar <span className="font-normal text-ink-muted">{t("badge")}</span>
          </Link>
          <div className="ml-auto flex items-center gap-2">
            <span className="hidden max-w-[16rem] truncate text-xs text-ink-muted sm:inline">
              {session.email}
            </span>
            <form action={logoutAction}>
              <button
                type="submit"
                className="rounded-lg border border-hairline px-2.5 py-1.5 text-xs text-ink-secondary transition-colors hover:bg-inset hover:text-ink"
              >
                {t("logout")}
              </button>
            </form>
            <LanguageToggle />
            <ThemeToggle />
          </div>
        </div>
        <div className="mx-auto max-w-6xl px-4">
          <AdminNav />
        </div>
      </header>

      <main id="main" className="flex-1">
        <div className="mx-auto flex max-w-6xl flex-col gap-4 px-4 py-6">{children}</div>
      </main>

      <footer className="border-t border-hairline">
        <div className="mx-auto max-w-6xl px-4 py-4 text-xs text-ink-muted">
          {t.rich("runbook", { code: (chunks) => <code>{chunks}</code> })}
        </div>
      </footer>
    </div>
  );
}
