import type { Metadata, Viewport } from "next";
import { NextIntlClientProvider } from "next-intl";
import { getLocale, getTranslations } from "next-intl/server";

import { clientMessages } from "@/i18n/client-messages";

import "./globals.css";

export async function generateMetadata(): Promise<Metadata> {
  const t = await getTranslations("Metadata");
  return {
    title: {
      default: t("defaultTitle"),
      template: t("titleTemplate"),
    },
    description: t("description"),
  };
}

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
 *
 * The provider here carries only what the root-level Client Components need —
 * `error.tsx` and the theme toggle. Each section layout nests its own provider
 * with the rest, so a public page never ships the admin console's wording.
 */
export default async function RootLayout({ children }: { children: React.ReactNode }) {
  const locale = await getLocale();

  return (
    <html lang={locale} suppressHydrationWarning>
      <head>
        <script dangerouslySetInnerHTML={{ __html: THEME_BOOTSTRAP }} />
      </head>
      <body className="min-h-dvh">
        <NextIntlClientProvider messages={await clientMessages()}>
          {children}
        </NextIntlClientProvider>
      </body>
    </html>
  );
}
