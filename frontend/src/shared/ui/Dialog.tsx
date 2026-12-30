import { useEffect, useId, useRef, useState, type ReactNode } from 'react'
import { localize, pages } from '../messages'
import { useFocusTrap } from './useFocusTrap'

interface DialogProps {
  title: string
  children?: ReactNode
  onClose: () => void
  footer?: ReactNode
}

// Modal with a dimmed backdrop; Escape and the backdrop close it.
export function Dialog({ title, children, onClose, footer }: DialogProps) {
  const titleId = useId()
  const panelRef = useRef<HTMLDivElement>(null)
  useFocusTrap(panelRef, true)

  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onClose()
    }
    document.addEventListener('keydown', onKey)
    panelRef.current?.focus()
    return () => document.removeEventListener('keydown', onKey)
  }, [onClose])

  return (
    <div className="fixed inset-0 z-50 grid place-items-center p-4">
      <div aria-hidden onClick={onClose} className="absolute inset-0 bg-black/25" />
      <div
        ref={panelRef}
        role="dialog"
        aria-modal="true"
        aria-labelledby={titleId}
        tabIndex={-1}
        className="relative max-h-[calc(100dvh-2rem)] w-full max-w-md overflow-y-auto rounded-2xl bg-surface p-5 shadow-modal outline-none sm:p-6"
      >
        <h2 id={titleId} className="text-base font-semibold">
          {title}
        </h2>
        {children && <div className="mt-2 text-sm text-muted">{children}</div>}
        {footer && <div className="mt-5 flex justify-end gap-2">{footer}</div>}
      </div>
    </div>
  )
}

interface ConfirmProps {
  title: string
  detail?: ReactNode
  confirmLabel: string
  danger?: boolean
  // When set, a reason of 1–500 characters is required before confirming.
  reasonLabel?: string
  busy?: boolean
  onConfirm: (reason: string) => void
  onClose: () => void
}

export function ConfirmDialog({ title, detail, confirmLabel, danger, reasonLabel, busy, onConfirm, onClose }: ConfirmProps) {
  const [reason, setReason] = useState('')
  const [error, setError] = useState<string | null>(null)
  const fieldId = useId()

  const confirm = () => {
    if (busy) return
    if (reasonLabel) {
      const value = reason.trim()
      if (!value) return setError(pages.common.reasonRequired)
      if (value.length > 500) return setError(pages.common.reasonTooLong)
    }
    onConfirm(reason.trim())
  }

  return (
    <Dialog
      title={title}
      onClose={onClose}
      footer={
        <>
          <button type="button" onClick={onClose} className="h-10 max-md:h-11 rounded-xl border border-border-strong px-4 text-sm font-medium hover:bg-item-hover">
            {pages.common.cancel}
          </button>
          <button
            type="button"
            onClick={confirm}
            disabled={busy}
            aria-busy={busy}
            className={`h-10 max-md:h-11 rounded-xl px-4 text-sm font-medium disabled:opacity-60 ${
              danger ? 'bg-danger-bg text-danger hover:bg-danger-bg-hover' : 'bg-primary bg-brand text-primary-foreground transition-[filter] hover:brightness-110'
            }`}
          >
            {confirmLabel}
          </button>
        </>
      }
    >
      {detail}
      {reasonLabel && (
        <div className="mt-4">
          <label htmlFor={fieldId} className="text-sm font-medium text-foreground">
            {reasonLabel}
          </label>
          <textarea
            id={fieldId}
            rows={3}
            maxLength={500}
            value={reason}
            aria-invalid={error ? true : undefined}
            onChange={(e) => setReason(e.target.value)}
            className={`mt-1.5 w-full rounded-xl border bg-surface px-3 py-2 text-sm text-foreground outline-none focus:border-border-focus focus:ring-3 focus:ring-ring-focus ${
              error ? 'border-danger' : 'border-border-strong'
            }`}
          />
          {error && <p className="mt-1 text-xs text-danger">{localize(error)}</p>}
        </div>
      )}
    </Dialog>
  )
}
