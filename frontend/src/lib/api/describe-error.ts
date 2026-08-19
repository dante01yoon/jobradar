import "server-only";

import { getTranslations } from "next-intl/server";

import { AdminAuthError } from "./admin-error";
import { ApiResponseError, ApiUnreachableError, API_BASE_URL } from "./http";

export type ErrorNotice = {
  tone: "warning" | "critical";
  title: string;
  detail: string;
  correlationId: string | null;
};

/**
 * Turns a thrown API error into something a reader can act on. The correlation
 * id is surfaced deliberately — it is the same id the backend logged, so a local
 * failure can be traced without guessing.
 *
 * Async because the wording comes from the request's message catalogue; the
 * errors themselves carry only status codes and whatever text the API returned.
 */
export async function describeApiError(error: unknown): Promise<ErrorNotice> {
  const t = await getTranslations("Errors");

  if (error instanceof ApiUnreachableError) {
    return {
      tone: "critical",
      title: t("unreachableTitle"),
      detail: t("unreachableDetail", { baseUrl: API_BASE_URL }),
      correlationId: null,
    };
  }
  if (error instanceof AdminAuthError) {
    return error.status === 403
      ? {
          tone: "warning",
          title: t("forbiddenTitle"),
          detail: t("forbiddenDetail"),
          correlationId: null,
        }
      : {
          tone: "warning",
          title: t("sessionExpiredTitle"),
          detail: t("sessionExpiredDetail"),
          correlationId: null,
        };
  }
  if (error instanceof ApiResponseError) {
    if (error.code === "SEARCH_UNAVAILABLE") {
      return {
        tone: "warning",
        title: t("searchUnavailableTitle"),
        detail: t("searchUnavailableDetail"),
        correlationId: error.correlationId,
      };
    }
    return {
      tone: "critical",
      title: t("requestFailedTitle", { status: error.status, code: error.code }),
      // The API's own wording when it gave one — it is more specific than ours.
      detail: error.message.trim() === "" ? t("requestFailedFallback") : error.message,
      correlationId: error.correlationId,
    };
  }
  return {
    tone: "critical",
    title: t("unknownTitle"),
    detail: error instanceof Error ? error.message : String(error),
    correlationId: null,
  };
}
