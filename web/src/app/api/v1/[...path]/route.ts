import { NextRequest } from "next/server";

const DEFAULT_API_URL = "https://api-production-0475e4e4.up.railway.app";

function upstreamBase(): string {
  return (process.env.API_URL || process.env.NEXT_PUBLIC_API_URL || DEFAULT_API_URL).replace(/\/$/, "");
}

function blockedCrossSite(request: NextRequest): boolean {
  const site = request.headers.get("sec-fetch-site");
  return Boolean(site && site !== "same-origin" && site !== "none");
}

async function proxy(request: NextRequest, path: string[]) {
  if (request.method !== "GET" && request.method !== "HEAD" && blockedCrossSite(request)) {
    return Response.json({ detail: "Origen no permitido.", code: "FORBIDDEN" }, { status: 403 });
  }

  const search = request.nextUrl.search;
  const target = `${upstreamBase()}/api/v1/${path.join("/")}${search}`;
  const headers = new Headers();
  for (const name of ["authorization", "content-type", "accept", "cookie", "idempotency-key", "x-xsrf-token"]) {
    const value = request.headers.get(name);
    if (value) headers.set(name, value);
  }
  // The live API rejects unknown Origin values. The proxy talks server-to-server,
  // and refresh/logout still need an Origin that the current allowlist accepts.
  const pathName = `/api/v1/${path.join("/")}`;
  if (pathName === "/api/v1/auth/refresh" || pathName === "/api/v1/auth/logout") {
    headers.set("origin", process.env.API_PROXY_ORIGIN || "http://localhost:5173");
  }

  const init: RequestInit = {
    method: request.method,
    headers,
    redirect: "manual",
  };
  if (request.method !== "GET" && request.method !== "HEAD") {
    init.body = await request.arrayBuffer();
  }

  const upstream = await fetch(target, init);
  const responseHeaders = new Headers();
  const contentType = upstream.headers.get("content-type");
  if (contentType) responseHeaders.set("content-type", contentType);
  const setCookies = upstream.headers.getSetCookie();
  for (const cookie of setCookies) {
    responseHeaders.append("set-cookie", cookie.replace(/;\s*Domain=[^;]*/gi, ""));
  }

  return new Response(upstream.body, {
    status: upstream.status,
    headers: responseHeaders,
  });
}

type RouteContext = { params: Promise<{ path: string[] }> };

export async function GET(request: NextRequest, context: RouteContext) {
  return proxy(request, (await context.params).path);
}
export async function POST(request: NextRequest, context: RouteContext) {
  return proxy(request, (await context.params).path);
}
export async function PUT(request: NextRequest, context: RouteContext) {
  return proxy(request, (await context.params).path);
}
export async function PATCH(request: NextRequest, context: RouteContext) {
  return proxy(request, (await context.params).path);
}
export async function DELETE(request: NextRequest, context: RouteContext) {
  return proxy(request, (await context.params).path);
}
