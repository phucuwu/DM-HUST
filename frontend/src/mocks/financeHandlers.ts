import { http, HttpResponse, type HttpHandler } from 'msw'
import { financeData } from './finance'
import { currentAccount, mockState } from './state'

// Follows the controllers of modules/finance (statuses, closed bodies, replay, revisions). Mock only.
const CSRF = 'mock-csrf-token'
export const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i

export const ok = <T,>(data: T, status = 200) => HttpResponse.json({ success: true, data, message: null }, { status })
export const fail = (status: number, code: string, field?: string) =>
  HttpResponse.json({ success: false, data: null, error: { code, message: code, details: field ? [{ field, code: 'INVALID', message: code }] : [] } }, { status })

export class Refusal extends Error {
  readonly status: number
  readonly code: string
  readonly field?: string
  constructor(status: number, code: string, field?: string) {
    super(code)
    this.status = status
    this.code = code
    this.field = field
  }
}

export const invalid = (field: string): never => {
  throw new Refusal(400, 'VALIDATION_FAILED', field)
}
export const conflict = (code: string): never => {
  throw new Refusal(409, code)
}
export const missing = (): never => {
  throw new Refusal(404, 'NOT_FOUND')
}

export function denied(request: Request) {
  if (request.method !== 'GET' && request.headers.get('X-XSRF-TOKEN') !== CSRF) return fail(403, 'CSRF_INVALID')
  const caller = mockState.session && mockState.accessValid ? currentAccount()?.me : null
  if (!caller) return fail(401, 'AUTH_REQUIRED')
  return caller.roles.includes('FINANCE_STAFF') ? null : fail(403, 'FORBIDDEN')
}

export function paged<T>(items: T[], request: Request) {
  const query = new URL(request.url).searchParams
  const page = Number(query.get('page') ?? 0)
  const size = Number(query.get('size') ?? 20)
  if (size < 1 || size > 100) invalid('size')
  return { items: items.slice(page * size, page * size + size), page, size, totalElements: items.length, totalPages: Math.ceil(items.length / size) }
}

type Params = Record<string, string>

function answer(run: () => Response) {
  try {
    return run()
  } catch (cause) {
    if (cause instanceof Refusal) return fail(cause.status, cause.code, cause.field)
    throw cause
  }
}

export const read = (path: string, run: (params: Params, request: Request) => unknown) =>
  http.get(`/api/finance${path}`, ({ request, params }) => denied(request) ?? answer(() => ok(run(params as Params, request))))

// A command: a closed JSON body with a requestId, replayed by that id.
export const command = <B extends object = Record<string, string>>(path: string, status: number, required: string[], run: (body: B, params: Params) => unknown, optional: string[] = []) =>
  http.post(`/api/finance${path}`, async ({ request, params }) => {
    const no = denied(request)
    if (no) return no
    const body = (await request.json().catch(() => null)) as Record<string, unknown> | null
    return answer(() => {
      if (!body || required.some((k) => !(k in body)) || Object.keys(body).some((k) => !required.includes(k) && !optional.includes(k))) invalid('body')
      if (!UUID.test(String(body!.requestId))) invalid('requestId')
      const key = `${new URL(request.url).pathname}:${String(body!.requestId)}`
      const text = JSON.stringify(body)
      const seen = financeData.replays.get(key)
      if (seen) return seen.body === text ? ok(seen.data, status) : conflict('IDEMPOTENCY_CONFLICT')
      const data = run(body as B, params as Params)
      financeData.replays.set(key, { body: text, data })
      return ok(data, status)
    })
  })

export const financeHandlers: HttpHandler[] = []
