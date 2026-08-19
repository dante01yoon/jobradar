/**
 * Raised when the backend rejects the session itself rather than the request.
 * Pages turn a 401 into a redirect to the login screen; a 403 means the account
 * is authenticated but not `ROLE_ADMIN`, which re-logging-in will not fix.
 *
 * The message is developer-facing and deliberately untranslated — the status is
 * the contract, and every screen turns it into its own wording via
 * `describeApiError`.
 */
export class AdminAuthError extends Error {
  constructor(readonly status: 401 | 403) {
    super(status === 401 ? "Admin session expired" : "Admin permission required");
    this.name = "AdminAuthError";
  }
}
