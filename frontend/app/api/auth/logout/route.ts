import { cookies } from "next/headers";
import { NextResponse } from "next/server";
import { SESSION_COOKIE_NAME } from "@/lib/auth/routeConfig";
import { clearRefreshCookie, postToBackend } from "../_backend";

export async function POST() {
  const cookieStore = await cookies();
  const refreshToken = cookieStore.get(SESSION_COOKIE_NAME)?.value;

  if (refreshToken) {
    // Best-effort server-side revocation; always clear the browser cookie afterwards.
    await postToBackend("/api/v1/auth/logout", { refreshToken });
  }

  const response = new NextResponse(null, { status: 204 });
  clearRefreshCookie(response);
  return response;
}
