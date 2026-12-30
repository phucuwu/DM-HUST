import { useId, type FormEvent, type ReactNode } from 'react'
import { pages } from '../../shared/messages'
import { Dialog } from '../../shared/ui/Dialog'
import { primary } from '../housing/helpers'

interface Props {
  title: string
  confirmLabel: string
  busy: boolean
  onSubmit: () => void
  onClose: () => void
  children: ReactNode
}

// A dialog around a form. `onClose` is handed on unchanged, so typing does not move the focus.
export function FormDialog({ title, confirmLabel, busy, onSubmit, onClose, children }: Props) {
  const formId = useId()
  const submit = (event: FormEvent) => {
    event.preventDefault()
    if (!busy) onSubmit()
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
          <button type="submit" form={formId} disabled={busy} aria-busy={busy} className={primary}>
            {confirmLabel}
          </button>
        </>
      }
    >
      <form id={formId} noValidate onSubmit={submit} className="grid gap-4 text-foreground">
        {children}
      </form>
    </Dialog>
  )
}
