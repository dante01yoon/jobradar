import Link from "next/link";
import { useTranslations } from "next-intl";

import { LanguageToggle } from "@/components/language-toggle";
import { NavLink } from "@/components/nav-link";
import { ThemeToggle } from "@/components/theme-toggle";

export function SiteHeader() {
  const t = useTranslations("Nav");

  return (
    <header className="sticky top-0 z-30 border-b border-hairline bg-plane/85 backdrop-blur-md">
      <div className="mx-auto flex h-14 max-w-6xl items-center gap-2 px-4 sm:gap-6">
        <Link
          href="/"
          className="flex shrink-0 items-center gap-2 text-[0.9375rem] font-semibold tracking-tight text-ink"
        >
          <RadarMark />
          JobRadar
        </Link>
        <nav aria-label={t("primary")} className="flex items-center gap-1">
          <NavLink href="/">{t("search")}</NavLink>
          <NavLink href="/analytics">{t("analytics")}</NavLink>
        </nav>
        <div className="ml-auto flex items-center gap-2">
          <LanguageToggle />
          <ThemeToggle />
        </div>
      </div>
    </header>
  );
}

/** Keep in sync with `public/logo-mark.svg`. Inline so it follows the theme. */
export function RadarMark({ size = 22 }: { size?: number }) {
  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 48 48"
      fill="none"
      aria-hidden="true"
      className="text-accent"
    >
      <path d="M24 24 L4 24 A20 20 0 0 1 38.14 9.86 Z" fill="currentColor" opacity="0.18" />
      <circle cx="24" cy="24" r="20" stroke="currentColor" strokeWidth="3.2" opacity="0.4" />
      <path
        d="M24 24 L38.14 9.86"
        stroke="currentColor"
        strokeWidth="3.2"
        strokeLinecap="round"
        opacity="0.75"
      />
      <rect x="25.5" y="12.5" width="12" height="8.5" rx="1.9" fill="currentColor" />
      <path
        d="M28.8 12.5 V11.1 A1.7 1.7 0 0 1 30.5 9.4 H32.5 A1.7 1.7 0 0 1 34.2 11.1 V12.5"
        stroke="currentColor"
        strokeWidth="2.1"
        strokeLinecap="round"
      />
    </svg>
  );
}
