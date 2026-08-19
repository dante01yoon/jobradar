import "server-only";

import { randomUUID } from "node:crypto";

import type { ApiErrorBody } from "./types";

/**
 * The Spring API base URL. Only ever read on the server: the browser talks to
 * this Next server, and this server talks to the API.
 */
export const API_BASE_URL = (
  process.env.JOBRADAR_API_BASE_URL ?? "http://localhost:8080"
).replace(/\/+$/, "");

const DEFAULT_TIMEOUT_MS = Number(process.env.JOBRADAR_API_TIMEOUT_MS ?? 8000);

/** The API answered, but with a non-2xx status. Carries the `ApiError` body. */
export class ApiResponseError extends Error {
  constructor(
    readonly status: number,
    readonly code: string,
    message: string,
    readonly correlationId: string | null,
  ) {
    super(message);
    this.name = "ApiResponseError";
  }
}

/**
 * The API could not be reached at all — down, DNS, or timed out.
 *
 * The message is developer-facing and deliberately untranslated: readers see the
 * wording `describeApiError` produces, which is the same text in their language.
 */
export class ApiUnreachableError extends Error {
  constructor(readonly cause: unknown) {
    super(`Cannot reach the JobRadar API (${API_BASE_URL})`);
    this.name = "ApiUnreachableError";
  }
}

export type QueryValue = string | number | boolean | null | undefined;

export type ApiRequest = {
  path: string;
  query?: Record<string, QueryValue>;
  method?: "GET" | "POST" | "PUT" | "PATCH" | "DELETE";
  body?: unknown;
  accessToken?: string;
  /** Extra headers — the auth flow uses this for `Cookie` and `X-CSRF-Token`. */
  headers?: Record<string, string>;
  /** Seconds to cache the response. Omit for always-fresh. */
  revalidate?: number;
};

function buildUrl(path: string, query?: Record<string, QueryValue>): string {
  const url = new URL(path, `${API_BASE_URL}/`);
  for (const [key, value] of Object.entries(query ?? {})) {
    if (value === null || value === undefined || value === "") {
      continue;
    }
    url.searchParams.set(key, String(value));
  }
  return url.toString();
}

/**
 * Sends the request and returns the raw `Response`, along with the correlation id
 * that was sent. Only the auth flow needs this level — it has to read
 * `Set-Cookie` off the login response.
 *
 * Throws only when the API cannot be reached; a non-2xx comes back as a normal
 * response for the caller to interpret.
 */
export async function apiRequest(
  request: ApiRequest,
): Promise<{ response: Response; correlationId: string }> {
  const correlationId = randomUUID();
  const headers: Record<string, string> = {
    Accept: "application/json",
    "X-Correlation-Id": correlationId,
    ...request.headers,
  };
  if (request.accessToken) {
    headers.Authorization = `Bearer ${request.accessToken}`;
  }
  if (request.body !== undefined) {
    headers["Content-Type"] = "application/json";
  }

  try {
    const response = await fetch(buildUrl(request.path, request.query), {
      method: request.method ?? "GET",
      headers,
      body: request.body === undefined ? undefined : JSON.stringify(request.body),
      signal: AbortSignal.timeout(DEFAULT_TIMEOUT_MS),
      redirect: "manual",
      cache: request.revalidate === undefined ? "no-store" : undefined,
      next: request.revalidate === undefined ? undefined : { revalidate: request.revalidate },
    });
    return { response, correlationId };
  } catch (cause) {
    throw new ApiUnreachableError(cause);
  }
}

/**
 * Calls the Spring API and returns the parsed body.
 *
 * Every request carries an `X-Correlation-Id` so a page render can be traced
 * through the backend logs, and the id is echoed back on failures.
 */
export async function apiFetch<T>(request: ApiRequest): Promise<T> {
  const { response, correlationId } = await apiRequest(request);

  if (!response.ok) {
    throw await toResponseError(response, correlationId);
  }
  if (response.status === 204) {
    return undefined as T;
  }
  return (await response.json()) as T;
}

export async function toResponseError(
  response: Response,
  fallbackCorrelationId: string,
): Promise<ApiResponseError> {
  const correlationId = response.headers.get("X-Correlation-Id") ?? fallbackCorrelationId;
  let code = `HTTP_${response.status}`;
  // Left empty when the API says nothing useful; the UI substitutes its own
  // translated wording rather than showing a raw status line.
  let message = response.statusText;
  try {
    const body = (await response.json()) as Partial<ApiErrorBody>;
    if (typeof body?.code === "string") {
      code = body.code;
    }
    if (typeof body?.message === "string" && body.message.trim() !== "") {
      message = body.message;
    }
  } catch {
    // Not every non-2xx carries an ApiError body — 401/403 are status-only.
  }
  return new ApiResponseError(response.status, code, message, correlationId);
}
