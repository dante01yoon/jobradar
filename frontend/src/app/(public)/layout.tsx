import { NextIntlClientProvider } from "next-intl";

import { SiteFooter } from "@/components/site-footer";
import { SiteHeader } from "@/components/site-header";
import { SkipLink } from "@/components/skip-link";
import { clientMessages } from "@/i18n/client-messages";

export default async function PublicLayout({ children }: { children: React.ReactNode }) {
  return (
    <NextIntlClientProvider
      messages={await clientMessages("Status", "SearchFilters", "AnalyticsFilters", "Charts")}
    >
      <div className="flex min-h-dvh flex-col">
        <SkipLink />
        <SiteHeader />
        <main id="main" className="flex-1">
          {children}
        </main>
        <SiteFooter />
      </div>
    </NextIntlClientProvider>
  );
}
