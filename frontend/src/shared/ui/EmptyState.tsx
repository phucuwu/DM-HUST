import { Inbox } from 'lucide-react'

// Empty list or table: a card with an icon and one sentence.
export function EmptyState({ children }: { children: string }) {
  return (
    <div className="rounded-xl border border-border-strong bg-surface px-6 py-12 text-center">
      <span className="mx-auto grid size-10 place-items-center rounded-xl bg-background text-muted">
        <Inbox className="size-5" aria-hidden />
      </span>
      <p className="mt-4 text-sm text-muted">{children}</p>
    </div>
  )
}
