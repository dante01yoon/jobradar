/**
 * Raised when the backend rejects the session itself rather than the request.
 * Pages turn a 401 into a redirect to the login screen; a 403 means the account
 * is authenticated but not `ROLE_ADMIN`, which re-logging-in will not fix.
 */
export class AdminAuthError extends Error {
  constructor(readonly status: 401 | 403) {
    super(status === 401 ? "세션이 만료되었습니다" : "관리자 권한이 없습니다");
    this.name = "AdminAuthError";
  }
}
