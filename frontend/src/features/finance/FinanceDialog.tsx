import { useRef, useState, type ReactNode } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { ErrorCode, isApiError } from '../../api/errors'
import { fieldMessage, finance as t, pages } from '../../shared/messages'
import { ConfirmDialog } from '../../shared/ui/Dialog'
import { Notice } from '../../shared/ui/form'
import { financeKeys } from './api'
import { isRetryable, refusalText } from './errors'

export type FieldErrors = Record<string, string>

interface Props<T> {
  title: string
  detail?: ReactNode
  children?: ReactNode | ((errors: FieldErrors) => ReactNode)
  confirmLabel: string
  danger?: boolean
  // Checks the input before anything is sent; false leaves the dialog as it is.
  check?: () => boolean
  send: () => Promise<T>
  onDone: (result: T) => void
  onClose: () => void
}

// One confirmed command. A refusal stays in the dialog with the input and reloads what is shown; an
// open outcome offers the same request again. Nothing is sent without a click.
export function FinanceDialog<T>({ title, detail, children, confirmLabel, danger, check, send, onDone, onClose }: Props<T>) {
  const client = useQueryClient()
  const [busy, setBusy] = useState(false)
  const [failure, setFailure] = useState<unknown>(null)
  const [errors, setErrors] = useState<FieldErrors>({})
  const running = useRef(false)

  const confirm = async () => {
    if (running.current) return
    setFailure(null)
    setErrors({})
    if (check && !check()) return
    running.current = true
    setBusy(true)
    try {
      onDone(await send())
    } catch (cause) {
      setFailure(cause)
      if (isApiError(cause) && cause.code === ErrorCode.VALIDATION_FAILED) {
        setErrors(Object.fromEntries(cause.details.map((d) => [d.field, fieldMessage(d.code)])))
      } else if (!isRetryable(cause)) {
        void client.invalidateQueries({ queryKey: financeKeys.all })
      }
    } finally {
      running.current = false
      setBusy(false)
    }
  }

  const invalid = isApiError(failure) && failure.code === ErrorCode.VALIDATION_FAILED

  return (
    <ConfirmDialog
      title={title}
      confirmLabel={failure && isRetryable(failure) ? t.retry : confirmLabel}
      danger={danger}
      busy={busy}
      onConfirm={() => void confirm()}
      onClose={onClose}
      detail={
        <div className="grid gap-4">
          {failure !== null && <Notice tone="danger">{invalid ? pages.common.checkInput : refusalText(failure)}</Notice>}
          {detail}
          {children && <div className="grid gap-4 text-foreground">{typeof children === 'function' ? children(errors) : children}</div>}
        </div>
      }
    />
  )
}
