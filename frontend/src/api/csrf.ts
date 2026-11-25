// The backend sets XSRF-TOKEN (not HttpOnly); every unsafe request echoes it in X-XSRF-TOKEN (SD-05).

const COOKIE = 'XSRF-TOKEN'
let pending: Promise<void> | null = null

export function readCsrfCookie(): string | null {
  for (const part of document.cookie.split(';')) {
    const [name, ...rest] = part.trim().split('=')
    if (name === COOKIE) return decodeURIComponent(rest.join('='))
  }
  return null
}

// GET /api/auth/csrf, shared by callers that need a token at the same time.
export function fetchCsrfToken(): Promise<void> {
  pending ??= fetch('/api/auth/csrf', { credentials: 'include' })
    .then(() => undefined)
    .finally(() => {
      pending = null
    })
  return pending
}

export async function csrfToken(): Promise<string | null> {
  const token = readCsrfCookie()
  if (token) return token
  await fetchCsrfToken()
  return readCsrfCookie()
}
