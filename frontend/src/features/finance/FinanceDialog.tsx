import type { ReactNode } from 'react'
import { finance as t } from '../../shared/messages'
import { ConfirmDialog } from '../../shared/ui/Dialog'
import { Notice } from '../../shared/ui/form'
import { useSubmit, type FieldErrors } from './useSubmit'

interface Props<T> {
  title: string
  detail?: ReactNode
  children?: ReactNode | ((errors: FieldErrors) => ReactNode)
  confirmLabel: string
  danger?: boolean
  // Checks the input before anything is sent; false leaves the dialog as it is.
  check?: () => boolean
  send: () => Promise<T>
  refusals?: Record<string, string>
  onDone: (result: T) => void
  onClose: () => void
}

// One confirmed command. A refusal stays in the dialog with the input.
export function FinanceDialog<T>({ title, detail, children, confirmLabel, danger, check, send, refusals, onDone, onClose }: Props<T>) {
  const { busy, errors, message, retry, submit, reset } = useSubmit(refusals)

  const confirm = () => {
    reset()
    if (check && !check()) return
    void submit(async () => onDone(await send()))
  }

  return (
    <ConfirmDialog
      title={title}
      confirmLabel={retry ? t.retry : confirmLabel}
      danger={danger}
      busy={busy}
      onConfirm={confirm}
      onClose={onClose}
      detail={
        <div className="grid gap-4">
          {message && <Notice tone="danger">{message}</Notice>}
          {detail}
          {children && <div className="grid gap-4 text-foreground">{typeof children === 'function' ? children(errors) : children}</div>}
        </div>
      }
    />
  )
}
