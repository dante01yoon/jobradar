import { cookies } from "next/headers";
import { NextResponse, type NextRequest } from "next/server";

import { refreshSession, sanitizeNextPath } from "@/lib/admin/auth";
import { SESSION_COOKIE, SESSION_COOKIE_OPTIONS } from "@/lib/admin/session";

export const dynamic = "force-dynamic";

/**
 * Server Components cannot write cookies, so a page whose access token is about
 * to expire bounces through here: rotate, then continue to where the reader was
 * going. One redirect roughly every 15 minutes.
 */
export async function GET(request: NextRequest) {
  const next = sanitizeNextPath(request.nextUrl.searchParams.get("next"));
  const refreshed = await refreshSession();

  const target = refreshed
    ? next
    : `/admin/login?reason=expired&next=${encodeURIComponent(next)}`;
  const response = NextResponse.redirect(new URL(target, request.nextUrl.origin));

  // Copy the rotated cookie onto the redirect explicitly — a `Set-Cookie` written
  // through the request jar is easy to lose on a redirect response.
  const rotated = (await cookies()).get(SESSION_COOKIE);
  if (refreshed && rotated !== undefined) {
    response.cookies.set({
      name: SESSION_COOKIE,
      value: rotated.value,
      ...SESSION_COOKIE_OPTIONS,
    });
  }
  if (!refreshed) {
    response.cookies.delete({ name: SESSION_COOKIE, path: SESSION_COOKIE_OPTIONS.path });
  }
  return response;
}
