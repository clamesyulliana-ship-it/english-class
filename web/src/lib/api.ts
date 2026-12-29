import { currentLocale } from "@/lib/locale";
import { translate } from "@/lib/messages";

export const DEFAULT_API_URL = "https://api-production-0475e4e4.up.railway.app";

export type Problem = {
  status?: number;
  code?: string;
  title?: string;
  detail?: string;
  fieldErrors?: { field: string; message: string }[];
};

export class ApiError extends Error {
  status: number;
  code: string;
  problem: Problem;

  constructor(status: number, problem: Problem) {
    super(problem.code || "UNKNOWN");
    this.status = status;
    this.code = problem.code || "UNKNOWN";
    this.problem = problem;
  }
}

const TOKEN_KEY = "ec_access";

export function apiBase(): string {
  if (process.env.NEXT_PUBLIC_API_DIRECT === "true") {
    return (process.env.NEXT_PUBLIC_API_URL || DEFAULT_API_URL).replace(/\/$/, "");
  }
  return "";
}

export function getAccessToken(): string | null {
  if (typeof window === "undefined") return null;
  return sessionStorage.getItem(TOKEN_KEY);
}

export function setAccessToken(token: string | null) {
  if (typeof window === "undefined") return;
  if (token) sessionStorage.setItem(TOKEN_KEY, token);
  else sessionStorage.removeItem(TOKEN_KEY);
}

async function readProblem(response: Response): Promise<Problem> {
  try {
    return (await response.json()) as Problem;
  } catch {
    return { status: response.status, code: "UNKNOWN" };
  }
}

let refreshInFlight: Promise<boolean> | null = null;

async function csrfHeader(): Promise<Record<string, string>> {
  const response = await fetch(`${apiBase()}/api/v1/auth/csrf`, { credentials: "include" });
  if (!response.ok) return {};
  const body = (await response.json()) as { token?: string; headerName?: string };
  if (!body.token) return {};
  return { [body.headerName || "X-XSRF-TOKEN"]: body.token };
}

export async function refreshSession(): Promise<boolean> {
  if (!refreshInFlight) {
    refreshInFlight = (async () => {
      try {
        const headers = await csrfHeader();
        const response = await fetch(`${apiBase()}/api/v1/auth/refresh`, {
          method: "POST",
          credentials: "include",
          headers,
        });
        if (!response.ok) return false;
        const body = (await response.json()) as { accessToken?: string };
        if (!body.accessToken) return false;
        setAccessToken(body.accessToken);
        return true;
      } catch {
        return false;
      } finally {
        refreshInFlight = null;
      }
    })();
  }
  return refreshInFlight;
}

type RequestOptions = {
  method?: string;
  body?: unknown;
  auth?: boolean;
  retry?: boolean;
};

export async function api<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const headers = new Headers();
  if (options.body !== undefined) headers.set("Content-Type", "application/json");
  const token = getAccessToken();
  if (options.auth !== false && token) headers.set("Authorization", `Bearer ${token}`);

  const response = await fetch(`${apiBase()}/api/v1${path}`, {
    method: options.method || "GET",
    credentials: "include",
    headers,
    body: options.body === undefined ? undefined : JSON.stringify(options.body),
  });

  if (response.status === 401 && options.auth !== false && options.retry !== false) {
    const refreshed = await refreshSession();
    if (refreshed) return api<T>(path, { ...options, retry: false });
    setAccessToken(null);
    if (typeof window !== "undefined" && !window.location.pathname.startsWith("/login")) {
      window.location.assign("/login");
    }
  }

  if (response.status === 204) return undefined as T;
  if (!response.ok) throw new ApiError(response.status, await readProblem(response));
  if (response.headers.get("content-type")?.includes("application/json")) {
    return (await response.json()) as T;
  }
  return undefined as T;
}

function mapped(code: string | undefined, locale = currentLocale()): string | null {
  if (!code) return null;
  const key = `error.${code}`;
  const text = translate(locale, key);
  return text === key ? null : text;
}

export function loginErrorMessage(error: unknown, locale = currentLocale()): string {
  if (error instanceof ApiError) {
    if (error.status === 403 && error.code === "EMAIL_NOT_CONFIRMED") return translate(locale, "error.unconfirmed");
    if (error.status === 401) return translate(locale, "error.login");
    if (error.status === 429) return translate(locale, "error.rate");
    return mapped(error.code, locale) || translate(locale, "error.generic");
  }
  return translate(locale, "error.network");
}

export function errorMessage(error: unknown, locale = currentLocale()): string {
  if (error instanceof ApiError) {
    return mapped(error.code, locale) || translate(locale, "error.generic");
  }
  return translate(locale, "error.network");
}
