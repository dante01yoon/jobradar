import "server-only";

import { getMessages } from "next-intl/server";

import type { AppMessages } from "./messages";

type Namespace = keyof AppMessages;

/**
 * Reachable from every section: the root error boundary and the theme toggle
 * render inside all of them.
 */
const SHARED = ["Common", "AppError", "Theme"] as const satisfies readonly Namespace[];

/**
 * The messages one section hands to its Client Components.
 *
 * `NextIntlClientProvider` serialises whatever it receives into the RSC payload
 * of every page below it, and a nested provider replaces its parent's messages
 * rather than merging with them. Passing the whole catalogue would therefore ship
 * the admin console's wording to anonymous readers and roughly double the payload
 * of the public pages, so each section declares only what it renders.
 *
 * Server Components are unaffected — they read the full catalogue directly.
 * Adding `useTranslations("X")` to a *Client* Component means adding `X` to that
 * section's list, otherwise next-intl reports the message as missing at runtime.
 */
export async function clientMessages(
  ...namespaces: Namespace[]
): Promise<Partial<AppMessages>> {
  const messages = (await getMessages()) as AppMessages;
  return Object.fromEntries(
    [...SHARED, ...namespaces].map((namespace) => [namespace, messages[namespace]]),
  ) as Partial<AppMessages>;
}
