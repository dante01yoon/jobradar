import "server-only";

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
 */
export function describeApiError(error: unknown): ErrorNotice {
  if (error instanceof ApiUnreachableError) {
    return {
      tone: "critical",
      title: "JobRadar API에 연결할 수 없습니다",
      detail: `${API_BASE_URL} 에 요청이 닿지 않았습니다. API 서버가 실행 중인지 확인하세요. (docker compose --profile apps up -d --wait)`,
      correlationId: null,
    };
  }
  if (error instanceof AdminAuthError) {
    return {
      tone: "warning",
      title: error.message,
      detail:
        error.status === 403
          ? "이 계정에는 관리자 권한이 없습니다. 다른 계정으로 로그인하세요."
          : "다시 로그인한 뒤 시도하세요.",
      correlationId: null,
    };
  }
  if (error instanceof ApiResponseError) {
    if (error.code === "SEARCH_UNAVAILABLE") {
      return {
        tone: "warning",
        title: "검색 서버를 사용할 수 없습니다",
        detail:
          "Elasticsearch가 응답하지 않아 검색 색인을 조회하지 못했습니다. MySQL 원본 목록으로 대체해 표시합니다.",
        correlationId: error.correlationId,
      };
    }
    return {
      tone: "critical",
      title: `요청이 실패했습니다 (${error.status} ${error.code})`,
      detail: error.message,
      correlationId: error.correlationId,
    };
  }
  return {
    tone: "critical",
    title: "알 수 없는 오류가 발생했습니다",
    detail: error instanceof Error ? error.message : String(error),
    correlationId: null,
  };
}
