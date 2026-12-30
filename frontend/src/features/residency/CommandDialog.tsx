import { useState, type ReactNode } from 'react'
import { ErrorCode, isApiError } from '../../api/errors'
import { messageFor, pages } from '../../shared/messages'
import { ConfirmDialog } from '../../shared/ui/Dialog'
import { Notice } from '../../shared/ui/form'
import { LOST, REASON_MAX, refusalText } from './helpers'

interface Props<T> {
  title: string
  detail?: ReactNode
  children?: ReactNode
  // `code`: a refusal that belongs to the reason field.
  reason?: { label: string; optional?: boolean; code?: string }
  confirmLabel: string
  danger?: boolean
  // Checks the other fields before sending; each shows its own error.
  ready?: () => boolean
  // Refusals shown in the dialog, which stays open with the input.
  keepOpen?: true | string[]
  keptNote?: string
  send: (reason: string | null) => Promise<T>
  onDone: (result: T) => void
  // Refused, or the answer was lost: the caller shows it and reloads the record.
  onRefused: (code: string) => void
  onClose: () => void
}

// One confirmed command. Nothing is ever sent again without another click (FR-002).
export function CommandDialog<T>({ title, detail, children, reason, confirmLabel, danger, ready, keepOpen, keptNote, send, onDone, onRefused, onClose }: Props<T>) {
  const [busy, setBusy] = useState(false)
  const [notice, setNotice] = useState<string | null>(null)
  const [reasonError, setReasonError] = useState<string | null>(null)

  const confirm = async (text: string) => {
    setNotice(null)
    setReasonError(null)
    if (ready && !ready()) return
    setBusy(true)
    try {
      onDone(await send(text || null))
    } catch (cause) {
      setBusy(false)
      const { status, code } = isApiError(cause) ? cause : { status: 0, code: ErrorCode.UNKNOWN }
      if (status === 0 || status >= 500) return onRefused(LOST)
      if (code === reason?.code) return setReasonError(messageFor(code))
      if (code === ErrorCode.VALIDATION_FAILED) return setNotice(pages.common.checkInput)
      const stays = status !== 409 && status !== 404
      if (stays || code === ErrorCode.CONCURRENT_RETRY || keepOpen === true || keepOpen?.includes(code)) return setNotice(refusalText(code))
      onRefused(code)
    }
  }

  return (
    <ConfirmDialog
      title={title}
      confirmLabel={confirmLabel}
      danger={danger}
      reasonLabel={reason?.label}
      reasonMax={REASON_MAX}
      reasonOptional={reason?.optional}
      reasonError={reasonError}
      busy={busy}
      onConfirm={(text) => void confirm(text)}
      onClose={onClose}
      detail={
        <div className="grid gap-4">
          {notice && (
            <Notice tone="danger">
              {notice}
              {keptNote && <p className="mt-1">{keptNote}</p>}
            </Notice>
          )}
          {detail}
          {children && <div className="grid gap-4 text-foreground">{children}</div>}
        </div>
      }
    />
  )
}
