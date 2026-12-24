import { useAuthStore } from '@/stores/authStore';

/** Standard error body from the backend (E00-06). */
export interface ApiErrorBody {
  code: string;
  message: string;
  status: number;
  path?: string;
  fieldErrors?: { field: string; message: string }[];
}

export class ApiError extends Error {
  readonly status: number;
  readonly code: string;
  readonly fieldErrors: { field: string; message: string }[];

  constructor(body: ApiErrorBody) {
    super(body.message);
    this.status = body.status;
    this.code = body.code;
    this.fieldErrors = body.fieldErrors ?? [];
  }

  /** Field name -> message, convenient for forms. */
  fieldMap(): Record<string, string> {
    return Object.fromEntries(this.fieldErrors.map((f) => [f.field, f.message]));
  }
}

export const API_BASE = import.meta.env.VITE_API_URL ?? '';

type Query = Record<string, string | number | boolean | null | undefined>;

export interface RequestOptions {
  method?: 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE';
  body?: unknown;
  query?: Query;
  /** Do not attach the access token (public endpoints). */
  anonymous?: boolean;
  signal?: AbortSignal;
  /** Expected content type of the answer; JSON when left out. */
  accept?: string;
}

/**
 * Called once when a request returns 401, to try to get a new access token. The auth feature registers the real
 * implementation; it returns true when the session was refreshed.
 */
type RefreshHandler = () => Promise<boolean>;
let refreshHandler: RefreshHandler | null = null;
let refreshing: Promise<boolean> | null = null;

export function setRefreshHandler(handler: RefreshHandler | null) {
  refreshHandler = handler;
}

/** Code of the error thrown when the server can't be reached. Its status is 0. */
export const OFFLINE = 'OFFLINE';

/**
 * Lets the offline feature (E28) take part in JSON requests: remember answers, and answer or queue a request when the
 * server can't be reached. Registered like the refresh handler, so this file does not depend on the feature.
 */
export interface OfflineLayer {
  /** Called before sending, e.g. to add a client id. */
  prepare: (path: string, opts: RequestOptions) => RequestOptions;
  loaded: (path: string, opts: RequestOptions, data: unknown) => void;
  /** Returns undefined when the request can't be handled offline; the caller then gets the error. */
  recover: (path: string, opts: RequestOptions) => Promise<{ value: unknown } | undefined>;
}
let offlineLayer: OfflineLayer | null = null;

export function setOfflineLayer(layer: OfflineLayer | null) {
  offlineLayer = layer;
}

export function buildUrl(path: string, query?: Query): string {
  const url = `${API_BASE}${path}`;
  if (!query) return url;
  const params = new URLSearchParams();
  Object.entries(query).forEach(([k, v]) => {
    if (v !== undefined && v !== null && v !== '') params.append(k, String(v));
  });
  const qs = params.toString();
  return qs ? `${url}?${qs}` : url;
}

async function send(path: string, opts: RequestOptions): Promise<Response> {
  const headers: Record<string, string> = { Accept: opts.accept ?? 'application/json' };
  // FormData (file uploads) sets its own multipart Content-Type with the boundary.
  const isForm = typeof FormData !== 'undefined' && opts.body instanceof FormData;
  if (opts.body !== undefined && !isForm) headers['Content-Type'] = 'application/json';
  const token = useAuthStore.getState().accessToken;
  if (token && !opts.anonymous) headers.Authorization = `Bearer ${token}`;
  try {
    return await fetch(buildUrl(path, opts.query), {
      method: opts.method ?? 'GET',
      headers,
      body: isForm ? (opts.body as FormData) : opts.body !== undefined ? JSON.stringify(opts.body) : undefined,
      signal: opts.signal,
    });
  } catch (err) {
    // fetch only rejects with a TypeError when no answer arrived at all
    if (!(err instanceof TypeError)) throw err;
    throw new ApiError({ code: OFFLINE, message: "DayOra can't reach the server. Check your connection and try again.", status: 0 });
  }
}

async function tryRefresh(): Promise<boolean> {
  if (!refreshHandler) return false;
  // share one refresh between parallel requests
  refreshing ??= refreshHandler().finally(() => {
    refreshing = null;
  });
  return refreshing;
}

async function toError(res: Response): Promise<ApiError> {
  try {
    const body = (await res.json()) as ApiErrorBody;
    if (body && body.message) return new ApiError({ ...body, status: res.status });
  } catch {
    /* not JSON */
  }
  return new ApiError({ code: 'HTTP_' + res.status, message: 'Something went wrong. Please try again.', status: res.status });
}

/** Low-level request with one automatic token refresh + retry on 401. */
export async function request(path: string, opts: RequestOptions = {}): Promise<Response> {
  let res = await send(path, opts);
  if (res.status === 401 && !opts.anonymous && useAuthStore.getState().refreshToken) {
    if (await tryRefresh()) {
      res = await send(path, opts);
    } else {
      useAuthStore.getState().clear();
    }
  }
  if (!res.ok) throw await toError(res);
  return res;
}

/** JSON request helper used by every feature. */
export async function api<T>(path: string, opts: RequestOptions = {}): Promise<T> {
  const prepared = offlineLayer?.prepare(path, opts) ?? opts;
  let res: Response;
  try {
    res = await request(path, prepared);
  } catch (err) {
    if (err instanceof ApiError && err.code === OFFLINE) {
      const recovered = await offlineLayer?.recover(path, prepared);
      if (recovered) return recovered.value as T;
    }
    throw err;
  }
  if (res.status === 204) return undefined as T;
  const text = await res.text();
  const data = (text ? JSON.parse(text) : undefined) as T;
  offlineLayer?.loaded(path, prepared, data);
  return data;
}

/** Downloads a file (PDF / CSV) with the auth header and saves it in the browser. */
export async function download(path: string, query: Query | undefined, fallbackName: string): Promise<void> {
  const res = await request(path, { query });
  const blob = await res.blob();
  const disposition = res.headers.get('Content-Disposition') ?? '';
  const match = /filename="?([^";]+)"?/.exec(disposition);
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = match?.[1] ?? fallbackName;
  document.body.appendChild(a);
  a.click();
  a.remove();
  URL.revokeObjectURL(url);
}

/** Uploads a file directly to object storage with a presigned URL (E00-10). */
export async function uploadToPresignedUrl(
  presigned: { url: string; method: string; headers: Record<string, string> },
  file: File,
): Promise<void> {
  const res = await fetch(presigned.url, { method: presigned.method, headers: presigned.headers, body: file });
  if (!res.ok) throw new ApiError({ code: 'UPLOAD_FAILED', message: 'Upload failed. Please try again.', status: res.status });
}
