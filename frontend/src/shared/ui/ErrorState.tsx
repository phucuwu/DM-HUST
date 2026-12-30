import { text } from '../messages'
import { WifiOff } from 'lucide-react'

interface ErrorStateProps {
  title: string
  detail?: string
  onRetry?: () => void
  fullPage?: boolean
}

export function ErrorState({ title, detail, onRetry, fullPage = false }: ErrorStateProps) {
  const card = (
    <div role="alert" className="w-full rounded-xl border border-border-strong bg-surface p-6">
      <div className="flex items-start gap-3">
        <WifiOff className="mt-0.5 size-5 shrink-0 text-muted" aria-hidden />
        <div>
          <p className="font-medium">{title}</p>
          {detail && <p className="mt-1 text-sm text-muted">{detail}</p>}
          {onRetry && (
            <button
              type="button"
              onClick={onRetry}
              className="mt-4 h-9 max-md:h-11 rounded-lg border border-border-strong bg-surface px-3 text-sm font-medium hover:bg-item-hover"
            >
              {text.retry}
            </button>
          )}
        </div>
      </div>
    </div>
  )

  if (!fullPage) return card
  return <div className="mx-auto grid min-h-dvh max-w-md place-items-center px-4">{card}</div>
}
