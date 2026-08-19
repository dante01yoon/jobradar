"use server";

import { revalidatePath } from "next/cache";
import { cookies } from "next/headers";
import { hasLocale } from "next-intl";

import {
  DEFAULT_LOCALE,
  LOCALES,
  LOCALE_COOKIE,
  LOCALE_COOKIE_MAX_AGE,
} from "@/i18n/config";

/**
 * Stores the reader's language choice. Server Components cannot write cookies,
 * so the switch is a form post rather than a link — which also means it works
 * with JavaScript disabled.
 *
 * The cookie carries no session data and is deliberately readable by the client,
 * unlike the sealed `/admin` session cookie.
 */
export async function setLocaleAction(formData: FormData): Promise<void> {
  const requested = formData.get("locale");
  const locale = hasLocale(LOCALES, requested) ? requested : DEFAULT_LOCALE;

  (await cookies()).set(LOCALE_COOKIE, locale, {
    path: "/",
    maxAge: LOCALE_COOKIE_MAX_AGE,
    sameSite: "lax",
  });

  // Every rendered segment carries the old language, including the layouts, so
  // the whole tree is re-rendered rather than just the page that hosted the form.
  revalidatePath("/", "layout");
}
