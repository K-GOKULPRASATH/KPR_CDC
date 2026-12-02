import {
  buildProblemResponse,
  proxyAuthTokenEndpoint,
  readJsonBody,
} from "../_backend";

export async function POST(request: Request) {
  const body = await readJsonBody(request);
  if (!body) {
    return buildProblemResponse(
      400,
      "MALFORMED_REQUEST",
      "Malformed Request",
      "Request body is missing or contains invalid JSON.",
      "/api/auth/login"
    );
  }

  return proxyAuthTokenEndpoint("/api/v1/auth/login", body, {
    instance: "/api/auth/login",
  });
}
