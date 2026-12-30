import { useState, type ReactNode } from 'react'
import { isApiError } from '../../../api/errors'
import { messageFor, pages } from '../../../shared/messages'
import { Dialog } from '../../../shared/ui/Dialog'
import { Notice, TextArea } from '../../../shared/ui/form'
import { button, primary } from '../../housing/helpers'
import { commandError } from '../helpers'

interface Props {
  title: string
  detail?: ReactNode
  children?: ReactNode
  text?: { label: string; max: number; required?: boolean }
  confirmLabel: string
  danger?: boolean
  // Checked before sending; the caller shows its own message.
  ready?: () => boolean
  send: (text: string | null) => Promise<unknown>
  onDone: () => void
  // The backend refused the command: the record changed, so the page reloads it.
  onRefused: (message: string) => void
  onClose: () => void
}

// A command with at most one text (reason or note). A refusal closes it; other errors keep the input.
export function CommandDialog({ title, detail, children, text, confirmLabel, danger, ready, send, onDone, onRefused, onClose }: Props) {
  const [value, setValue] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [notice, setNotice] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  const confirm = async () => {
    if (busy) return
    const trimmed = value.trim()
    const problem = !text ? null : text.required && !trimmed ? pages.common.required : trimmed.length > text.max ? pages.common.tooLong(text.max) : null
    setError(problem)
    setNotice(null)
    const complete = ready?.() ?? true
    if (problem || !complete) return
    setBusy(true)
    try {
      await send(trimmed || null)
      onDone()
    } catch (cause) {
      setBusy(false)
      if (isApiError(cause) && (cause.status === 409 || cause.status === 404)) return onRefused(messageFor(cause.code))
      setNotice(commandError(cause).notice ?? pages.common.checkInput)
    }
  }

  return (
    <Dialog
      title={title}
      onClose={onClose}
      footer={
        <>
          <button type="button" onClick={onClose} className={button}>
            {pages.common.cancel}
          </button>
          <button
            type="button"
            onClick={() => void confirm()}
            disabled={busy}
            aria-busy={busy}
            className={danger ? 'h-10 rounded-xl bg-danger-bg px-4 text-sm font-medium text-danger hover:bg-danger-bg-hover disabled:opacity-60' : primary}
          >
            {confirmLabel}
          </button>
        </>
      }
    >
      {detail}
      <div className="mt-4 grid gap-4 text-foreground">
        {notice && <Notice tone="danger">{notice}</Notice>}
        {children}
        {text && <TextArea label={text.label} hint={pages.common.tooLong(text.max)} value={value} error={error} onChange={(e) => setValue(e.target.value)} />}
      </div>
    </Dialog>
  )
}
