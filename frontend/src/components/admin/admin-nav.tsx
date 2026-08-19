"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { useTranslations } from "next-intl";

const ITEMS = [
  { href: "/admin", labelKey: "dashboard" },
  { href: "/admin/companies", labelKey: "companies" },
  { href: "/admin/job-sources", labelKey: "jobSources" },
  { href: "/admin/crawl-runs", labelKey: "crawlRuns" },
  { href: "/admin/dead-letters", labelKey: "deadLetters" },
  { href: "/admin/search", labelKey: "searchIndex" },
] as const;

export function AdminNav() {
  const t = useTranslations("Admin.Nav");
  const pathname = usePathname();

  return (
    <nav aria-label={t("label")} className="-mb-px flex gap-1 overflow-x-auto">
      {ITEMS.map((item) => {
        const active = item.href === "/admin" ? pathname === "/admin" : pathname.startsWith(item.href);
        return (
          <Link
            key={item.href}
            href={item.href}
            aria-current={active ? "page" : undefined}
            className={`whitespace-nowrap border-b-2 px-3 py-2 text-sm transition-colors ${
              active
                ? "border-accent font-medium text-ink"
                : "border-transparent text-ink-secondary hover:text-ink"
            }`}
          >
            {t(item.labelKey)}
          </Link>
        );
      })}
    </nav>
  );
}
