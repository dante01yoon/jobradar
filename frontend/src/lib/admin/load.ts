import "server-only";

import { AdminAuthError } from "@/lib/api/admin-error";

export type Loaded<T> = { ok: true; value: T } | { ok: false; error: unknown };

/** One failing panel must not blank the console, so each request settles alone. */
export async function settle<T>(load: () => Promise<T>): Promise<Loaded<T>> {
  try {
    return { ok: true, value: await load() };
  } catch (error) {
    return { ok: false, error };
  }
}

/**
 * True when the backend rejected the session, not the request. A 403 is left
 * alone: the account is authenticated but lacks `ROLE_ADMIN`, so bouncing to the
 * login screen would loop.
 */
export function isSessionExpired(results: Loaded<unknown>[]): boolean {
  return results.some(
    (result) => !result.ok && result.error instanceof AdminAuthError && result.error.status === 401,
  );
}

export function valueOr<T>(result: Loaded<T>, fallback: T): T {
  return result.ok ? result.value : fallback;
}

export function firstFailure(results: Loaded<unknown>[]): unknown {
  for (const result of results) {
    if (!result.ok) {
      return result.error;
    }
  }
  return undefined;
}
