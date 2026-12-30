import { ApiError, ErrorCode } from './errors'

// The one place the frontend calls fetch (S3-F20 DEF-04, PR #298 review). The deadline and the
// caller's signal cover the whole exchange, headers and body: the body is read into memory before
// the response is returned, so no later read of it can hang. Every network failure, time-out or
// abort, before or during the body, becomes NETWORK_ERROR.
export async function boundedFetch(
  url: string,
  init: RequestInit,
  { timeoutMs, signal }: { timeoutMs: number; signal?: AbortSignal },
): Promise<Response> {
  if (signal?.aborted) throw new ApiError(0, ErrorCode.NETWORK_ERROR, 'Request aborted')
  const controller = new AbortController()
  const timer = setTimeout(() => controller.abort(), timeoutMs)
  const onCallerAbort = () => controller.abort()
  signal?.addEventListener('abort', onCallerAbort, { once: true })
  try {
    const response = await fetch(url, { ...init, signal: controller.signal })
    return await buffered(response)
  } catch {
    throw new ApiError(0, ErrorCode.NETWORK_ERROR, 'Network error')
  } finally {
    clearTimeout(timer)
    signal?.removeEventListener('abort', onCallerAbort)
  }
}

// A copy of the response whose body is already in memory. Statuses without a body keep none.
async function buffered(response: Response): Promise<Response> {
  const init = { status: response.status, statusText: response.statusText, headers: response.headers }
  if ([204, 205, 304].includes(response.status)) return new Response(null, init)
  return new Response(await response.arrayBuffer(), init)
}
