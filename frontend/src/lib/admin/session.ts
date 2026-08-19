import "server-only";

import { createCipheriv, createDecipheriv, randomBytes, scryptSync } from "node:crypto";
import { cookies } from "next/headers";

/**
 * The admin session.
 *
 * The backend's refresh cookie is `Secure`, `SameSite=Strict`, scoped to
 * `/api/v1/auth`, and its refresh endpoint additionally demands a matching
 * `X-CSRF-Token`. None of that survives a browser hop to a different origin, so
 * the Next server holds those tokens itself and replays them server-to-server.
 * The browser only ever carries the sealed cookie below, which it cannot read.
 */
export type AdminSession = {
  accessToken: string;
  /** Epoch milliseconds, from the login response — not from the JWT. */
  accessTokenExpiresAt: number;
  refreshToken: string;
  csrfToken: string;
  /** Epoch milliseconds of the last issue/rotation. Guards the refresh loop. */
  refreshedAt: number;
  userId: string;
  email: string;
};

export const SESSION_COOKIE = "jr_admin_session";
/** Refresh a little early so a render never races the expiry. */
export const REFRESH_MARGIN_MS = 30_000;

const SESSION_MAX_AGE_SECONDS = 7 * 24 * 60 * 60;
const ALGORITHM = "aes-256-gcm";
const IV_BYTES = 12;
const TAG_BYTES = 16;

let cachedKey: Buffer | null = null;

/**
 * Resolved on first use, not at module load: `next build` evaluates these modules
 * with `NODE_ENV=production` while collecting page data, and the secret is a
 * runtime concern. Building must not require production secrets.
 */
function key(): Buffer {
  cachedKey ??= resolveKey();
  return cachedKey;
}

function resolveKey(): Buffer {
  const secret = process.env.JOBRADAR_SESSION_SECRET?.trim();
  if (secret && secret.length >= 32) {
    return scryptSync(secret, "jobradar-admin-session", 32);
  }
  if (process.env.NODE_ENV === "production") {
    throw new Error(
      "JOBRADAR_SESSION_SECRET (32+ characters) is required. Generate one with `openssl rand -base64 32`.",
    );
  }
  console.warn(
    "[jobradar] JOBRADAR_SESSION_SECRET is unset, so an ephemeral key is in use. Admin sessions end when the server restarts.",
  );
  return randomBytes(32);
}

/** AES-256-GCM: iv ‖ tag ‖ ciphertext, base64url. Tampering fails to decrypt. */
export function seal(session: AdminSession): string {
  const iv = randomBytes(IV_BYTES);
  const cipher = createCipheriv(ALGORITHM, key(), iv);
  const ciphertext = Buffer.concat([
    cipher.update(JSON.stringify(session), "utf8"),
    cipher.final(),
  ]);
  return Buffer.concat([iv, cipher.getAuthTag(), ciphertext]).toString("base64url");
}

export function unseal(value: string): AdminSession | null {
  try {
    const raw = Buffer.from(value, "base64url");
    if (raw.length <= IV_BYTES + TAG_BYTES) {
      return null;
    }
    const decipher = createDecipheriv(ALGORITHM, key(), raw.subarray(0, IV_BYTES));
    decipher.setAuthTag(raw.subarray(IV_BYTES, IV_BYTES + TAG_BYTES));
    const plaintext = Buffer.concat([
      decipher.update(raw.subarray(IV_BYTES + TAG_BYTES)),
      decipher.final(),
    ]).toString("utf8");
    const parsed = JSON.parse(plaintext) as Partial<AdminSession>;
    if (
      typeof parsed.accessToken !== "string" ||
      typeof parsed.refreshToken !== "string" ||
      typeof parsed.csrfToken !== "string" ||
      typeof parsed.accessTokenExpiresAt !== "number"
    ) {
      return null;
    }
    return {
      accessToken: parsed.accessToken,
      accessTokenExpiresAt: parsed.accessTokenExpiresAt,
      refreshToken: parsed.refreshToken,
      csrfToken: parsed.csrfToken,
      refreshedAt: parsed.refreshedAt ?? 0,
      userId: parsed.userId ?? "",
      email: parsed.email ?? "",
    };
  } catch {
    // A rotated key, a truncated cookie, or a forged value all land here.
    return null;
  }
}

export async function readSession(): Promise<AdminSession | null> {
  const value = (await cookies()).get(SESSION_COOKIE)?.value;
  return value === undefined ? null : unseal(value);
}

/** Scoped to `/admin`, so the public pages never carry the session at all. */
export const SESSION_COOKIE_OPTIONS = {
  httpOnly: true,
  sameSite: "lax",
  secure: process.env.NODE_ENV === "production",
  path: "/admin",
  maxAge: SESSION_MAX_AGE_SECONDS,
} as const;

/** Only callable from a Server Action or Route Handler — never during render. */
export async function writeSession(session: AdminSession): Promise<void> {
  (await cookies()).set(SESSION_COOKIE, seal(session), SESSION_COOKIE_OPTIONS);
}

export async function clearSession(): Promise<void> {
  (await cookies()).delete({ name: SESSION_COOKIE, path: "/admin" });
}

export function isExpiring(session: AdminSession, now = Date.now()): boolean {
  return session.accessTokenExpiresAt - REFRESH_MARGIN_MS <= now;
}

/** Rotations closer together than this are treated as a loop, not progress. */
const MIN_REFRESH_INTERVAL_MS = 5_000;

/**
 * A token whose whole lifetime is shorter than `REFRESH_MARGIN_MS` is "expiring"
 * the moment it is issued. Without this guard the page would redirect to the
 * refresh route, come back still expiring, and cycle forever. After a very recent
 * rotation we use the token as-is; if it really is dead the API answers 401 and
 * the page falls through to the login screen, which terminates.
 */
export function shouldRefresh(session: AdminSession, now = Date.now()): boolean {
  return isExpiring(session, now) && now - session.refreshedAt > MIN_REFRESH_INTERVAL_MS;
}

/**
 * Reads the unverified JWT payload for display and for the admin-role gate on the
 * login screen. The backend verifies the signature on every request — this is a
 * UI hint, never an authorisation decision.
 */
export function decodeTokenClaims(
  accessToken: string,
): { sub?: string; role?: string; exp?: number } | null {
  const payload = accessToken.split(".")[1];
  if (payload === undefined) {
    return null;
  }
  try {
    return JSON.parse(Buffer.from(payload, "base64url").toString("utf8"));
  } catch {
    return null;
  }
}
