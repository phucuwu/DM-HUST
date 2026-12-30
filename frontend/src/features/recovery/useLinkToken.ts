import { useEffect, useState } from 'react'
import { useLocation, useNavigate, useSearchParams } from 'react-router'

// The token of an email link: taken from the address at once and kept in memory only.
export function useLinkToken(): string | null {
  const [params] = useSearchParams()
  const { pathname, search } = useLocation()
  const navigate = useNavigate()
  const [token] = useState(() => params.get('token'))

  useEffect(() => {
    if (search) navigate(pathname, { replace: true })
  }, [search, pathname, navigate])

  return token
}
