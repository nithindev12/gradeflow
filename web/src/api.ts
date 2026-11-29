import { useCallback, useEffect, useMemo, useRef, useState, useSyncExternalStore } from 'react'
import { useAuthBridge } from './auth'

export const API_URL = (import.meta.env.VITE_API_URL as string | undefined)?.replace(/\/+$/, '') || 'http://localhost:8080'

/** An error from the API, with the server's plain-language message and any per-field messages. */
export class ApiError extends Error {
  readonly status: number
  readonly fieldErrors: Record<string, string>

  constructor(status: number, message: string, fieldErrors: Record<string, string> = {}) {
    super(message)
    this.status = status
    this.fieldErrors = fieldErrors
  }
}

// ---------------------------------------------------------------- "server is waking up"
// Free hosting puts the server to sleep when nobody uses it; the first request
// can take up to a minute. Requests are retried while it starts, and the layout
// shows a banner so nobody thinks the site is broken.

let waking = false
const wakeListeners = new Set<() => void>()

function setWaking(value: boolean) {
  if (waking !== value) {
    waking = value
    wakeListeners.forEach((listener) => listener())
  }
}

export function useServerWaking(): boolean {
  return useSyncExternalStore(
    (listener) => {
      wakeListeners.add(listener)
      return () => wakeListeners.delete(listener)
    },
    () => waking,
  )
}

const RETRY_WINDOW_MS = 120_000
const sleep = (ms: number) => new Promise((resolve) => setTimeout(resolve, ms))

async function fetchWithWake(url: string, init: RequestInit): Promise<Response> {
  const started = Date.now()
  let delay = 2000
  for (;;) {
    // A sleeping server often just holds the request while it starts, so a slow answer also shows the banner.
    const slow = setTimeout(() => setWaking(true), 4000)
    try {
      const response = await fetch(url, init).finally(() => clearTimeout(slow))
      // Hosting proxies answer 502/503/504 while the server is still starting
      if ([502, 503, 504].includes(response.status) && Date.now() - started < RETRY_WINDOW_MS
          && !response.headers.get('content-type')?.includes('application/json')) {
        setWaking(true)
      } else {
        setWaking(false)
        return response
      }
    } catch (error) {
      if (Date.now() - started >= RETRY_WINDOW_MS) {
        setWaking(false)
        throw new ApiError(0, 'The GradeFlow server could not be reached. Check your internet connection and try again.')
      }
      setWaking(true)
    }
    await sleep(delay)
    delay = Math.min(delay * 1.5, 8000)
  }
}

async function errorFrom(response: Response): Promise<ApiError> {
  let message = `The request failed (${response.status}).`
  let fieldErrors: Record<string, string> = {}
  try {
    const body = await response.json()
    if (body && typeof body.message === 'string' && body.message) message = body.message
    if (body && body.fieldErrors && typeof body.fieldErrors === 'object') fieldErrors = body.fieldErrors
  } catch {
    // not JSON
  }
  if (response.status === 401) message = 'Your session has ended. Please sign in again.'
  return new ApiError(response.status, message, fieldErrors)
}

function fileNameFrom(response: Response, fallback: string): string {
  const header = response.headers.get('content-disposition') ?? ''
  const utf8 = /filename\*=UTF-8''([^;]+)/i.exec(header)
  if (utf8) return decodeURIComponent(utf8[1])
  const plain = /filename="?([^";]+)"?/i.exec(header)
  return plain ? plain[1] : fallback
}

export interface Api {
  get<T>(path: string): Promise<T>
  post<T>(path: string, body?: unknown): Promise<T>
  put<T>(path: string, body: unknown): Promise<T>
  del<T>(path: string): Promise<T>
  upload<T>(path: string, form: FormData): Promise<T>
  /** Fetches a file and saves it through the browser's download. */
  download(path: string, fallbackName: string): Promise<void>
  /** Fetches a file as a blob URL (e.g. to show a PDF). Revoke it when done. */
  blobUrl(path: string): Promise<string>
}

export function useApi(): Api {
  const { getToken } = useAuthBridge()

  return useMemo<Api>(() => {
    async function request(path: string, init: RequestInit = {}): Promise<Response> {
      const token = await getToken()
      const headers = new Headers(init.headers)
      if (token) headers.set('Authorization', `Bearer ${token}`)
      const response = await fetchWithWake(API_URL + path, { ...init, headers })
      if (!response.ok) throw await errorFrom(response)
      return response
    }

    async function json<T>(path: string, init: RequestInit = {}): Promise<T> {
      const response = await request(path, init)
      return (await response.json()) as T
    }

    function withBody(method: string, body: unknown): RequestInit {
      return body === undefined
        ? { method }
        : { method, body: JSON.stringify(body), headers: { 'Content-Type': 'application/json' } }
    }

    return {
      get: (path) => json(path),
      post: (path, body) => json(path, withBody('POST', body)),
      put: (path, body) => json(path, withBody('PUT', body)),
      del: (path) => json(path, { method: 'DELETE' }),
      upload: (path, form) => json(path, { method: 'POST', body: form }),
      async download(path, fallbackName) {
        const response = await request(path)
        const blob = await response.blob()
        const url = URL.createObjectURL(blob)
        const link = document.createElement('a')
        link.href = url
        link.download = fileNameFrom(response, fallbackName)
        document.body.appendChild(link)
        link.click()
        link.remove()
        setTimeout(() => URL.revokeObjectURL(url), 10_000)
      },
      async blobUrl(path) {
        const response = await request(path)
        return URL.createObjectURL(await response.blob())
      },
    }
  }, [getToken])
}

// ---------------------------------------------------------------- data loading

export interface Loaded<T> {
  data: T | null
  error: ApiError | null
  loading: boolean
  reload: () => void
}

/** Loads `path` (or nothing when null) and reloads whenever the path changes or `reload()` is called. */
export function useData<T>(path: string | null): Loaded<T> {
  const api = useApi()
  const [data, setData] = useState<T | null>(null)
  const [error, setError] = useState<ApiError | null>(null)
  const [loading, setLoading] = useState(path !== null)
  const [version, setVersion] = useState(0)
  const latest = useRef(0)

  useEffect(() => {
    if (path === null) {
      setLoading(false)
      return
    }
    const request = ++latest.current
    setLoading(true)
    api.get<T>(path)
      .then((result) => {
        if (request === latest.current) {
          setData(result)
          setError(null)
        }
      })
      .catch((err: unknown) => {
        if (request === latest.current) {
          setError(err instanceof ApiError ? err : new ApiError(0, String(err)))
        }
      })
      .finally(() => {
        if (request === latest.current) setLoading(false)
      })
  }, [api, path, version])

  const reload = useCallback(() => setVersion((v) => v + 1), [])
  return { data, error, loading, reload }
}
