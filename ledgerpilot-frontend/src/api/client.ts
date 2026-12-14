import axios, { AxiosError, type InternalAxiosRequestConfig } from 'axios'

const baseURL = import.meta.env.VITE_API_URL ?? '/api/v1'
export const api = axios.create({ baseURL, withCredentials: true })

let accessToken: string | null = null
export type SessionResponse = { accessToken: string; user: { id: string; email: string; displayName: string; emailVerified: boolean; activeTenantId?: string } }
let refreshPromise: Promise<SessionResponse> | null = null
let onSessionExpired: (() => void) | null = null

const cookie = (name: string) => document.cookie.split('; ').find((part) => part.startsWith(`${name}=`))?.split('=')[1]
export const setAccessToken = (token: string | null) => { accessToken = token }
export const setSessionExpiredHandler = (handler: () => void) => { onSessionExpired = handler }

// Session restoration and request retries share the same rotation, including React StrictMode mounts.
export const refreshSession = () => {
  refreshPromise ??= api.post<SessionResponse>('/auth/refresh').then(({ data }) => {
    setAccessToken(data.accessToken)
    return data
  }).finally(() => { refreshPromise = null })
  return refreshPromise
}

api.interceptors.request.use((config) => {
  if (accessToken) config.headers.Authorization = `Bearer ${accessToken}`
  const xsrf = cookie('XSRF-TOKEN')
  if (xsrf) config.headers['X-CSRF-TOKEN'] = decodeURIComponent(xsrf)
  return config
})

api.interceptors.response.use((response) => response, async (error: AxiosError) => {
  const code = (error.response?.data as { code?: string } | undefined)?.code
  if (code === 'INVALID_MFA' || code === 'MFA_REQUIRED') throw error
  const original = error.config as (InternalAxiosRequestConfig & { _retried?: boolean }) | undefined
  if (error.response?.status !== 401 || !original || original._retried || original.url?.includes('/auth/refresh') || original.url?.includes('/auth/login')) throw error
  original._retried = true
  let session: SessionResponse
  try { session = await refreshSession() }
  catch { setAccessToken(null); onSessionExpired?.(); throw error }
  original.headers.Authorization = `Bearer ${session.accessToken}`
  return api(original)
})

export const errorMessage = (error: unknown) => {
  if (axios.isAxiosError(error)) return error.response?.data?.message ?? 'The request could not be completed.'
  return 'Something went wrong.'
}
