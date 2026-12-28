export const API_BASE = '/api';

// Keep the short-lived access token in memory only (not localStorage).
// The long-lived refresh token lives in an HttpOnly cookie scoped to /api/auth.
let accessToken: string | null = null;
let refreshInFlight: Promise<string | null> | null = null;

// Clean up any legacy token left over from before the refresh-token migration.
try {
  localStorage.removeItem('lamplight-token');
} catch {}

export function getToken(): string | null {
  return accessToken;
}

export function setToken(token: string | null) {
  accessToken = token;
}

/** JWT `exp` in ms, or null when the token is opaque/malformed (demo builds). */
function tokenExpiry(token: string): number | null {
  try {
    const payload = token.split('.')[1];
    if (!payload) return null;
    const json = JSON.parse(atob(payload.replace(/-/g, '+').replace(/_/g, '/')));
    return typeof json.exp === 'number' ? json.exp * 1000 : null;
  } catch {
    return null;
  }
}

function isExpired(token: string): boolean {
  const expiry = tokenExpiry(token);
  return expiry !== null && expiry <= Date.now();
}

/** Exposed so the auth provider can drop an expired token on page load. */
export const isTokenExpired = isExpired;

/** Clears the stored session and lets `AuthProvider` fall back to the login screen. */
function endSession(message: string): never {
  setToken(null);
  try {
    localStorage.removeItem('lamplight-username');
  } catch {}
  window.dispatchEvent(new Event('auth:unauthorized'));
  throw new Error(message);
}

function isAuthPath(path: string): boolean {
  return path === '/auth/login' || path === '/auth/refresh' || path === '/auth/logout';
}

/**
 * Requests a new access token using the HttpOnly `refresh_token` cookie.
 * Concurrent callers share a single in-flight request to avoid duplicate refreshes.
 */
export async function refreshAccessToken(): Promise<string | null> {
  if (refreshInFlight) return refreshInFlight;

  refreshInFlight = (async () => {
    try {
      const res = await fetch(`${API_BASE}/auth/refresh`, {
        method: 'POST',
        credentials: 'include',
      });
      if (!res.ok) return null;
      const data = await res.json();
      if (!data || typeof data.accessToken !== 'string' || !data.accessToken) {
        return null;
      }
      setToken(data.accessToken);
      return data.accessToken;
    } catch {
      return null;
    } finally {
      refreshInFlight = null;
    }
  })();

  return refreshInFlight;
}

export interface ApiRequestOptions extends Omit<RequestInit, 'body'> {
  body?: any;
}

export async function apiRequest<T = any>(path: string, options: ApiRequestOptions = {}): Promise<T> {
  const authCall = isAuthPath(path);
  const headers: Record<string, string> = {
    ...(options.headers as Record<string, string>),
  };

  let token = getToken();
  // Avoid sending an already-expired access token; try refreshing first.
  if (!authCall && token && isExpired(token)) {
    const refreshed = await refreshAccessToken();
    if (!refreshed) {
      endSession('Your session expired. Please sign in again.');
    }
    token = refreshed;
  }
  if (!authCall && token) {
    headers['Authorization'] = `Bearer ${token}`;
  }

  let body = options.body;
  if (body && typeof body === 'object' && !(body instanceof FormData)) {
    headers['Content-Type'] = 'application/json';
    body = JSON.stringify(body);
  }

  const doFetch = async (activeHeaders: Record<string, string>): Promise<Response> => {
    try {
      return await fetch(`${API_BASE}${path}`, {
        ...options,
        headers: activeHeaders,
        body,
        credentials: options.credentials ?? (authCall ? 'include' : undefined),
      });
    } catch {
      // Browser-level failure: the dev server / backend is down, DNS failed, offline, etc.
      // Without this the login form shows the opaque "NetworkError when attempting to fetch".
      throw new Error(`Cannot reach the API at ${API_BASE} — is the backend running?`);
    }
  };

  let res = await doFetch(headers);

  if (res.status === 401 && !authCall) {
    const refreshed = await refreshAccessToken();
    if (refreshed) {
      res = await doFetch({ ...headers, Authorization: `Bearer ${refreshed}` });
    }
  }

  if (res.status === 401 && !authCall) {
    endSession('Session expired. Please sign in again.');
  }

  const contentType = res.headers.get('content-type') || '';
  const data = contentType.includes('application/json') ? await res.json() : await res.text();

  if (!res.ok) {
    const errorMsg = (data && (data.message || data.error)) || `Request failed with status ${res.status}`;
    throw new Error(errorMsg);
  }

  return data as T;
}

function parseDownloadFilename(disposition: string | null, fallback: string): string {
  if (!disposition) return fallback;
  const utf8Match = /filename\*=UTF-8''([^;]+)/i.exec(disposition);
  if (utf8Match?.[1]) {
    try {
      return decodeURIComponent(utf8Match[1].trim());
    } catch {
      return utf8Match[1].trim();
    }
  }
  const plainMatch = /filename="?([^";]+)"?/i.exec(disposition);
  return plainMatch?.[1]?.trim() || fallback;
}

export async function downloadCsv(path: string, fallbackFilename: string): Promise<string> {
  const headers: Record<string, string> = {};
  let token = getToken();
  if (token && isExpired(token)) {
    const refreshed = await refreshAccessToken();
    if (!refreshed) {
      endSession('Your session expired. Please sign in again.');
    }
    token = refreshed;
  }
  if (token) {
    headers['Authorization'] = `Bearer ${token}`;
  }

  const doFetch = async (activeHeaders: Record<string, string>): Promise<Response> => {
    try {
      return await fetch(`${API_BASE}${path}`, { headers: activeHeaders });
    } catch {
      throw new Error(`Cannot reach the API at ${API_BASE} — is the backend running?`);
    }
  };

  let res = await doFetch(headers);

  if (res.status === 401) {
    const refreshed = await refreshAccessToken();
    if (refreshed) {
      res = await doFetch({ ...headers, Authorization: `Bearer ${refreshed}` });
    }
  }

  if (res.status === 401) {
    endSession('Session expired. Please sign in again.');
  }
  if (!res.ok) {
    const text = await res.text().catch(() => '');
    throw new Error(text || `Export failed with status ${res.status}`);
  }

  const blob = await res.blob();
  const filename = parseDownloadFilename(res.headers.get('content-disposition'), fallbackFilename);
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = filename;
  document.body.appendChild(link);
  link.click();
  link.remove();
  URL.revokeObjectURL(url);
  return filename;
}

