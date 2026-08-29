/**
 * Central API client configuration.
 *
 * Vite env:
 *   VITE_API_BASE_URL   e.g. http://127.0.0.1:8000  (default)
 *   VITE_API_TOKEN      optional bearer token for server mode
 */

const DEFAULT_BASE = "http://127.0.0.1:8000";

function trimSlash(url: string): string {
  return url.replace(/\/+$/, "");
}

export function getApiBaseUrl(): string {
  const fromEnv = import.meta.env.VITE_API_BASE_URL as string | undefined;
  const forceDirect = import.meta.env.VITE_API_DIRECT === "1";

  // Vite dev server proxies /api → backend; same-origin avoids CORS/multipart issues.
  if (import.meta.env.DEV && !forceDirect) {
    return "";
  }

  if (fromEnv && fromEnv.length > 0) {
    return trimSlash(fromEnv);
  }
  return DEFAULT_BASE;
}

export function getApiToken(): string | undefined {
  const token = import.meta.env.VITE_API_TOKEN as string | undefined;
  return token && token.length > 0 ? token : undefined;
}

export function apiHeaders(init?: HeadersInit): Headers {
  const headers = new Headers(init);
  const token = getApiToken();
  if (token && !headers.has("Authorization")) {
    headers.set("Authorization", `Bearer ${token}`);
  }
  return headers;
}

export async function apiFetch(path: string, init: RequestInit = {}): Promise<Response> {
  const url = path.startsWith("http")
    ? path
    : `${getApiBaseUrl()}${path.startsWith("/") ? path : `/${path}`}`;
  const headers = apiHeaders(init.headers);
  return fetch(url, { ...init, headers });
}
