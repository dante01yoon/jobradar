import type { Metadata } from "next";
import { NextIntlClientProvider } from "next-intl";
import { getTranslations } from "next-intl/server";

import { clientMessages } from "@/i18n/client-messages";

export async function generateMetadata(): Promise<Metadata> {
  const t = await getTranslations("Metadata");
  return {
    title: { default: t("adminTitle"), template: t("adminTitleTemplate") },
    // The console is operator tooling, not a public page.
    robots: { index: false, follow: false },
  };
}

/**
 * Sits above `login/` as well as `(console)/`, because the sign-in form is a
 * Client Component too.
 */
export default async function AdminRootLayout({ children }: { children: React.ReactNode }) {
  return (
    <NextIntlClientProvider messages={await clientMessages("Admin")}>
      {children}
    </NextIntlClientProvider>
  );
}
