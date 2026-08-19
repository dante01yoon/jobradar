import "server-only";

import { redirect } from "next/navigation";

import { apiRequest, ApiUnreachableError, toResponseError } from "@/lib/api/http";
import {
  clearSession,
  decodeTokenClaims,
  readSession,
  shouldRefresh,
  writeSession,
  type AdminSession,
} from "@/lib/admin/session";

/** Names set by `AuthenticationController`. */
const REFRESH_COOKIE = "jobradar_refresh";
const CSRF_COOKIE = "jobradar_csrf";

type TokenResponse = { accessToken: string; tokenType: string; expiresAt: string };

/**
 * Why a sign-in was refused. A reason code rather than a sentence: the wording
 * belongs to the screen, which knows the reader's language, and `requestFailed`
 * carries the API's own message because no catalogue can improve on it.
 */
export type AuthFailure =
  | { reason: "unreachable" }
  | { reason: "requestNotSent" }
  | { reason: "requestFailed"; message: string }
  | { reason: "invalidCredentials" }
  | { reason: "missingRefreshToken" }
  | { reason: "notAnAdmin" };

export type AuthResult = { ok: true } | ({ ok: false } & AuthFailure);

/**
 * Exchanges credentials for a session.
 *
 * Only `ROLE_ADMIN` accounts get a session: a plain user would see the console
 * shell and then collect 403s from every panel, which reads as a broken page
 * rather than a permission boundary. The backend is still the enforcer — this is
 * the front door being honest about it.
 */
export async function loginAdmin(email: string, password: string): Promise<AuthResult> {
  let response: Response;
  let correlationId: string;
  try {
    ({ response, correlationId } = await apiRequest({
      path: "/api/v1/auth/login",
      method: "POST",
      body: { email, password },
    }));
  } catch (error) {
    return {
      ok: false,
      reason: error instanceof ApiUnreachableError ? "unreachable" : "requestNotSent",
    };
  }

  if (response.status === 401) {
    return { ok: false, reason: "invalidCredentials" };
  }
  if (!response.ok) {
    const error = await toResponseError(response, correlationId);
    return { ok: false, reason: "requestFailed", message: `${error.message} (${error.code})` };
  }

  const tokens = (await response.json()) as TokenResponse;
  const refreshToken = readSetCookie(response, REFRESH_COOKIE);
  const csrfToken = readSetCookie(response, CSRF_COOKIE);
  if (refreshToken === null || csrfToken === null) {
    return { ok: false, reason: "missingRefreshToken" };
  }

  const claims = decodeTokenClaims(tokens.accessToken);
  if (claims?.role !== "ADMIN") {
    // Don't leave an unusable refresh family alive on the backend.
    await revokeQuietly(refreshToken, csrfToken);
    return { ok: false, reason: "notAnAdmin" };
  }

  await writeSession({
    accessToken: tokens.accessToken,
    accessTokenExpiresAt: toEpochMillis(tokens.expiresAt),
    refreshToken,
    csrfToken,
    refreshedAt: Date.now(),
    userId: claims.sub ?? "",
    email,
  });
  return { ok: true };
}

/**
 * Rotates the session. The backend issues a new refresh token on every call and
 * treats a replayed one as theft, so the stored pair is replaced atomically or
 * the session is dropped entirely.
 */
export async function refreshSession(): Promise<boolean> {
  const session = await readSession();
  if (session === null) {
    return false;
  }
  try {
    const { response } = await apiRequest({
      path: "/api/v1/auth/refresh",
      method: "POST",
      headers: authHeaders(session.refreshToken, session.csrfToken),
    });
    if (!response.ok) {
      await clearSession();
      return false;
    }
    const tokens = (await response.json()) as TokenResponse;
    await writeSession({
      ...session,
      accessToken: tokens.accessToken,
      accessTokenExpiresAt: toEpochMillis(tokens.expiresAt),
      refreshToken: readSetCookie(response, REFRESH_COOKIE) ?? session.refreshToken,
      csrfToken: readSetCookie(response, CSRF_COOKIE) ?? session.csrfToken,
      refreshedAt: Date.now(),
    });
    return true;
  } catch {
    // The API is unreachable. Keep the session so a restart of the backend does
    // not force a re-login; the next admin call will surface the outage.
    return false;
  }
}

/**
 * The Server Action counterpart to `requireAdminSession`. Actions can write
 * cookies, so an expiring token is rotated in place instead of bouncing the
 * caller through a redirect mid-mutation.
 */
export async function ensureFreshSession(): Promise<AdminSession | null> {
  const session = await readSession();
  if (session === null) {
    return null;
  }
  if (!shouldRefresh(session)) {
    return session;
  }
  return (await refreshSession()) ? readSession() : null;
}

export async function logoutAdmin(): Promise<void> {
  const session = await readSession();
  if (session !== null) {
    await revokeQuietly(session.refreshToken, session.csrfToken);
  }
  await clearSession();
}

/**
 * Guards an admin page. Redirects rather than returning null, so a page body can
 * assume it has a usable session.
 */
export async function requireAdminSession(nextPath: string): Promise<AdminSession> {
  const session = await readSession();
  if (session === null) {
    redirect(`/admin/login?next=${encodeURIComponent(nextPath)}`);
  }
  if (shouldRefresh(session)) {
    redirect(`/admin/session/refresh?next=${encodeURIComponent(nextPath)}`);
  }
  return session;
}

/** Only same-site admin paths — never an attacker-supplied absolute URL. */
export function sanitizeNextPath(value: string | null): string {
  if (value === null) {
    return "/admin";
  }
  const decoded = safeDecode(value);
  return decoded.startsWith("/admin") && !decoded.startsWith("//") ? decoded : "/admin";
}

function safeDecode(value: string): string {
  try {
    return decodeURIComponent(value);
  } catch {
    return "/admin";
  }
}

function authHeaders(refreshToken: string, csrfToken: string): Record<string, string> {
  return {
    // The guard filter compares this header against the CSRF cookie in constant
    // time, and rejects a mismatched `Origin`. Server-to-server sends no Origin.
    Cookie: `${REFRESH_COOKIE}=${refreshToken}; ${CSRF_COOKIE}=${csrfToken}`,
    "X-CSRF-Token": csrfToken,
  };
}

async function revokeQuietly(refreshToken: string, csrfToken: string): Promise<void> {
  try {
    await apiRequest({
      path: "/api/v1/auth/logout",
      method: "POST",
      headers: authHeaders(refreshToken, csrfToken),
    });
  } catch {
    // Logout is best-effort: the local session is dropped either way.
  }
}

function toEpochMillis(value: string): number {
  const parsed = Date.parse(value);
  return Number.isNaN(parsed) ? Date.now() : parsed;
}

function readSetCookie(response: Response, name: string): string | null {
  for (const raw of response.headers.getSetCookie()) {
    const pair = raw.split(";", 1)[0] ?? "";
    const separator = pair.indexOf("=");
    if (separator > 0 && pair.slice(0, separator).trim() === name) {
      const value = pair.slice(separator + 1).trim();
      return value === "" ? null : value;
    }
  }
  return null;
}
