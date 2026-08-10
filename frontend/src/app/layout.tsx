import type { Metadata, Viewport } from "next";

import "./globals.css";

export const metadata: Metadata = {
  title: {
    default: "JobRadar — 공식 채용 공고 검색과 통계",
    template: "%s · JobRadar",
  },
  description:
    "관심 기업의 공식 채용 정보를 주기적으로 수집해 신규·변경·종료·재오픈 공고를 탐지하고 검색과 통계로 제공합니다.",
};

export const viewport: Viewport = {
  themeColor: [
    { media: "(prefers-color-scheme: light)", color: "#f9f9f7" },
    { media: "(prefers-color-scheme: dark)", color: "#0d0d0d" },
  ],
};

/**
 * Runs before first paint so a stored theme choice never flashes the other mode.
 * "system" intentionally stamps nothing — the CSS media query owns that case.
 */
const THEME_BOOTSTRAP = `(function(){try{var t=localStorage.getItem("jobradar-theme");if(t==="dark"||t==="light"){document.documentElement.dataset.theme=t}}catch(e){}})();`;

/**
 * Only the document shell. The public site and the admin console each bring their
 * own header, main, and footer, so neither wraps the other.
 */
export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="ko" suppressHydrationWarning>
      <head>
        <script dangerouslySetInnerHTML={{ __html: THEME_BOOTSTRAP }} />
      </head>
      <body className="min-h-dvh">{children}</body>
    </html>
  );
}
