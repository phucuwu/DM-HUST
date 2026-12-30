import { useEffect, useState } from 'react'
import { Outlet, useLocation } from 'react-router'
import { ForbiddenPage } from '../../shared/ui/ForbiddenPage'
import { setForbiddenListener } from './api'

// A FORBIDDEN answer of any finance route shows the forbidden page (AC-S2-F27-001-02).
export function FinanceGate() {
  const { pathname } = useLocation()
  const [forbiddenAt, setForbiddenAt] = useState<string | null>(null)
  useEffect(() => {
    setForbiddenListener(() => setForbiddenAt(pathname))
    return () => setForbiddenListener(null)
  }, [pathname])
  return forbiddenAt === pathname ? <ForbiddenPage /> : <Outlet />
}
