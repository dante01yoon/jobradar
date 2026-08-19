import "server-only";

import { apiFetch } from "./http";
import type { CompanyView } from "./types";

export type CompanyOption = { id: number; name: string };

/**
 * Company names are an optional enhancement.
 *
 * The backend exposes no public company endpoint: `/api/v1/companies` requires a
 * signed-in user and `/api/admin/companies` requires `ROLE_ADMIN`. A public-only
 * frontend therefore has no sanctioned way to turn a `companyId` into a name.
 *
 * If — and only if — `JOBRADAR_ADMIN_EMAIL` and `JOBRADAR_ADMIN_PASSWORD` are set,
 * this module logs in server-side and caches the id → name map so the UI can show
 * real names. The credentials and the token never leave this process. With the
 * variables unset (the default) every lookup fails open and the UI falls back to
 * the `Company.fallback` label, which is why nothing in the app awaits this on
 * the critical path.
 */
const ADMIN_EMAIL = process.env.JOBRADAR_ADMIN_EMAIL?.trim();
const ADMIN_PASSWORD = process.env.JOBRADAR_ADMIN_PASSWORD;

const COMPANY_CACHE_MS = 5 * 60 * 1000;
const TOKEN_SAFETY_MARGIN_MS = 60 * 1000;

type TokenResponse = { accessToken: string; tokenType: string; expiresAt: string };

let tokenCache: { token: string; expiresAtMs: number } | null = null;
let companyCache: { options: CompanyOption[]; expiresAtMs: number } | null = null;
let inFlight: Promise<CompanyOption[]> | null = null;
let warned = false;

export function companyNamesEnabled(): boolean {
  return Boolean(ADMIN_EMAIL && ADMIN_PASSWORD);
}

/**
 * Returns the known companies, or an empty list when name resolution is disabled
 * or the backend refuses. Never throws — callers render ids instead.
 */
export async function listCompanies(): Promise<CompanyOption[]> {
  if (!companyNamesEnabled()) {
    return [];
  }
  const now = Date.now();
  if (companyCache && companyCache.expiresAtMs > now) {
    return companyCache.options;
  }
  inFlight ??= loadCompanies().finally(() => {
    inFlight = null;
  });
  return inFlight;
}

async function loadCompanies(): Promise<CompanyOption[]> {
  try {
    const token = await accessToken();
    const companies = await apiFetch<CompanyView[]>({
      path: "/api/admin/companies",
      accessToken: token,
    });
    const options = companies
      .map((company) => ({ id: company.id, name: company.name }))
      .sort((left, right) => left.name.localeCompare(right.name, "ko"));
    companyCache = { options, expiresAtMs: Date.now() + COMPANY_CACHE_MS };
    return options;
  } catch (error) {
    tokenCache = null;
    if (!warned) {
      warned = true;
      console.warn(
        "[jobradar] Skipping company name lookup; postings will show the company id.",
        error instanceof Error ? error.message : error,
      );
    }
    // Fail open: an empty map degrades the label, never the page.
    companyCache = { options: [], expiresAtMs: Date.now() + COMPANY_CACHE_MS };
    return [];
  }
}

async function accessToken(): Promise<string> {
  const now = Date.now();
  if (tokenCache && tokenCache.expiresAtMs > now) {
    return tokenCache.token;
  }
  const tokens = await apiFetch<TokenResponse>({
    path: "/api/v1/auth/login",
    method: "POST",
    body: { email: ADMIN_EMAIL, password: ADMIN_PASSWORD },
  });
  const expiresAtMs = Date.parse(tokens.expiresAt) - TOKEN_SAFETY_MARGIN_MS;
  tokenCache = {
    token: tokens.accessToken,
    expiresAtMs: Number.isNaN(expiresAtMs) ? now + 60_000 : expiresAtMs,
  };
  return tokens.accessToken;
}
