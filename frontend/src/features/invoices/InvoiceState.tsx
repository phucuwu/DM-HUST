import type { ReactNode } from 'react'
import { ErrorCode, isApiError } from '../../api/errors'
import { messageFor } from '../../shared/messages'
import { ErrorState } from '../../shared/ui/ErrorState'
import { ForbiddenPage } from '../../shared/ui/ForbiddenPage'

interface Props {
  query: { error: unknown; refetch: () => unknown }
  children: ReactNode
}

// The two refusals the invoice pages show in their own way; anything else is left to `children`.
export function InvoiceState({ query, children }: Props) {
  const code = isApiError(query.error) ? query.error.code : null
  if (code === ErrorCode.FORBIDDEN) return <ForbiddenPage />
  if (code === ErrorCode.PAYMENT_BALANCE_UNAVAILABLE) return <ErrorState title={messageFor(code)} onRetry={() => void query.refetch()} />
  return <>{children}</>
}
