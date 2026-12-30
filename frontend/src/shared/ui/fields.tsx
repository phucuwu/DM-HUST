import { ChevronDown, ChevronLeft, ChevronRight } from 'lucide-react'
import { useId, type SelectHTMLAttributes } from 'react'
import { localize, pages } from '../messages'

interface SelectProps extends Omit<SelectHTMLAttributes<HTMLSelectElement>, 'id'> {
  label: string
  options: Record<string, string>
  error?: string | null
  allowEmpty?: boolean
  hideLabel?: boolean
}

// Select from a fixed list (enum values from the contract, labels from messages).
export function SelectField({ label, options, error, allowEmpty = true, hideLabel = false, className = '', ...props }: SelectProps) {
  const id = useId()
  return (
    <div className={className}>
      <label htmlFor={id} className={hideLabel ? 'sr-only' : 'text-sm font-medium'}>
        {label}
      </label>
      <span className={`relative block ${hideLabel ? '' : 'mt-1.5'}`}>
        <select
        id={id}
        aria-invalid={error ? true : undefined}
        className={`h-11 w-full appearance-none rounded-xl border bg-surface pl-3 pr-9 text-sm outline-none focus:border-border-focus focus:ring-3 focus:ring-ring-focus ${
          error ? 'border-danger' : 'border-border-strong'
        }`}
        {...props}
      >
        {allowEmpty && <option value="">{pages.common.notSet}</option>}
        {Object.entries(options).map(([value, text]) => (
          <option key={value} value={value}>
            {text}
          </option>
        ))}
        </select>
        <ChevronDown className="pointer-events-none absolute right-3 top-1/2 size-4 -translate-y-1/2 text-muted" aria-hidden />
      </span>
      {error && <p className="mt-1.5 text-xs text-danger">{localize(error)}</p>}
    </div>
  )
}

// Page numbers to show: first, last, the current one and its neighbours; null is a gap.
function pageWindow(page: number, total: number): (number | null)[] {
  const shown = [...new Set([0, page - 1, page, page + 1, total - 1])].filter((p) => p >= 0 && p < total).sort((x, y) => x - y)
  return shown.flatMap((p, i) => (i > 0 && p - shown[i - 1] > 1 ? [null, p] : [p]))
}

export function Pager({ page, totalPages, onPage }: { page: number; totalPages: number; onPage: (page: number) => void }) {
  if (totalPages <= 1) return null
  const arrow = 'grid size-9 max-md:size-11 place-items-center rounded-lg hover:bg-item-hover disabled:opacity-40 disabled:hover:bg-transparent'
  return (
    <nav aria-label={pages.common.pagination} className="mt-4 flex items-center justify-center gap-1 text-sm">
      <button type="button" aria-label={pages.common.prev} className={arrow} disabled={page === 0} onClick={() => onPage(page - 1)}>
        <ChevronLeft className="size-4" aria-hidden />
      </button>
      {pageWindow(page, totalPages).map((p, i) =>
        p === null ? (
          <span key={`gap-${i}`} className="grid size-9 max-md:size-11 place-items-center text-muted" aria-hidden>
            …
          </span>
        ) : (
          <button
            key={p}
            type="button"
            aria-current={p === page ? 'page' : undefined}
            aria-label={pages.common.page(p + 1, totalPages)}
            onClick={() => onPage(p)}
            className={`h-9 min-w-9 max-md:h-11 max-md:min-w-11 rounded-lg px-2 tabular-nums ${p === page ? 'bg-primary-light font-medium text-primary' : 'hover:bg-item-hover'}`}
          >
            {p + 1}
          </button>
        ),
      )}
      <button type="button" aria-label={pages.common.next} className={arrow} disabled={page + 1 >= totalPages} onClick={() => onPage(page + 1)}>
        <ChevronRight className="size-4" aria-hidden />
      </button>
    </nav>
  )
}

export function StatusBadge({ tone, children }: { tone: 'muted' | 'warning' | 'success' | 'danger'; children: string }) {
  const toneClass = {
    muted: 'bg-background text-muted',
    warning: 'bg-warning-bg text-warning',
    success: 'bg-success-bg text-success',
    danger: 'bg-danger-bg text-danger',
  }[tone]
  return (
    <span className={`inline-flex h-6 shrink-0 items-center gap-1.5 whitespace-nowrap rounded-full px-2.5 text-xs font-medium ${toneClass}`}>
      <span className="size-1.5 rounded-full bg-current" aria-hidden />
      {children}
    </span>
  )
}
