import { text } from '../messages'
// Generic loading. Pages show skeletons shaped like their own content instead.
export function LoadingState({ label = text.loading, fullPage = false }: { label?: string; fullPage?: boolean }) {
  return (
    <div role="status" aria-live="polite" className={fullPage ? 'grid min-h-dvh place-items-center' : 'py-8'}>
      <div className="flex items-center gap-2 text-sm text-muted">
        <span className="size-4 animate-spin rounded-full border-2 border-border-strong border-t-primary motion-reduce:animate-none" aria-hidden />
        {label}…
      </div>
    </div>
  )
}

// Grey blocks in the shape of two cards, for page sections that are loading.
export function CardSkeleton({ count = 2 }: { count?: number }) {
  return (
    <div role="status" className="grid grid-cols-1 gap-4 md:grid-cols-2">
      {Array.from({ length: count }, (_, i) => (
        <div key={i} className="rounded-xl border border-border-strong bg-surface p-5">
          <div className="h-4 w-32 animate-pulse rounded bg-background" />
          <div className="mt-4 h-3 w-full animate-pulse rounded bg-background" />
          <div className="mt-2 h-3 w-2/3 animate-pulse rounded bg-background" />
        </div>
      ))}
      <span className="sr-only">{text.loading}</span>
    </div>
  )
}
