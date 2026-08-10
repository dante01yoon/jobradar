import type { Metadata } from "next";

export const metadata: Metadata = {
  title: { default: "관리자", template: "%s · JobRadar 관리자" },
  // The console is operator tooling, not a public page.
  robots: { index: false, follow: false },
};

export default function AdminRootLayout({ children }: { children: React.ReactNode }) {
  return children;
}
