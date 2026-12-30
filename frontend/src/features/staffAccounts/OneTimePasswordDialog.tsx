import { Copy } from 'lucide-react'
import { useState } from 'react'
import type { TemporaryPassword } from '../../api/types'
import { formatDateTime } from '../../shared/format'
import { accountArea, pages } from '../../shared/messages'
import { Dialog } from '../../shared/ui/Dialog'

// The password is held by the caller and dropped when this closes; it is never cached or stored.
export function OneTimePasswordDialog({ issued, onClose }: { issued: TemporaryPassword; onClose: () => void }) {
  const [copied, setCopied] = useState(false)
  const t = accountArea.oneTime
  return (
    <Dialog
      title={t.title}
      onClose={onClose}
      footer={
        <button type="button" onClick={onClose} className="h-10 max-md:h-11 rounded-xl bg-primary bg-brand px-4 text-sm font-medium text-primary-foreground transition-[filter] hover:brightness-110">
          {pages.common.close}
        </button>
      }
    >
      <p>{t.note}</p>
      <p className="mt-1">{t.expires(formatDateTime(issued.expiresAt))}</p>
      <div className="mt-3 flex items-center gap-2 rounded-xl bg-background p-3">
        <code className="min-w-0 flex-1 break-all font-mono text-base text-foreground">{issued.temporaryPassword}</code>
        <button
          type="button"
          onClick={() => {
            void navigator.clipboard?.writeText(issued.temporaryPassword)
            setCopied(true)
          }}
          className="inline-flex h-9 max-md:h-11 items-center gap-1.5 rounded-lg border border-border-strong bg-surface px-3 text-sm font-medium text-foreground hover:bg-item-hover"
        >
          <Copy className="size-4" aria-hidden />
          {copied ? t.copied : t.copy}
        </button>
      </div>
    </Dialog>
  )
}
