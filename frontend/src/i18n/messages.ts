import en from "../../messages/en.json";
import ko from "../../messages/ko.json";

import type { AppLocale } from "./config";

/**
 * `ko` is the source catalogue. `satisfies` makes every other locale structurally
 * match it, so a key added to `ko.json` and forgotten in `en.json` fails
 * `npm run typecheck` instead of falling back to the key path at runtime.
 */
export const MESSAGES = { ko, en } satisfies Record<AppLocale, typeof ko>;

export type AppMessages = typeof ko;
