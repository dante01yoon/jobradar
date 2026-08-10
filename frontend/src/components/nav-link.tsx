"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";

export function NavLink({ href, children }: { href: string; children: React.ReactNode }) {
  const pathname = usePathname();
  const active = href === "/" ? pathname === "/" : pathname.startsWith(href);
  return (
    <Link
      href={href}
      aria-current={active ? "page" : undefined}
      className={`rounded-lg px-2.5 py-1.5 text-sm transition-colors sm:px-3 ${
        active
          ? "bg-inset font-medium text-ink"
          : "text-ink-secondary hover:bg-inset hover:text-ink"
      }`}
    >
      {children}
    </Link>
  );
}
