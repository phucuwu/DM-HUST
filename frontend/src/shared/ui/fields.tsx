import { useId, type SelectHTMLAttributes } from 'react'
import { pages } from '../messages'

interface SelectProps extends Omit<SelectHTMLAttributes<HTMLSelectElement>, 'id'> {
  label: string
  options: Record<string, string>
  error?: string | null
  allowEmpty?: boolean
}

// Select from a fixed list (enum values from the contract, labels from messages).
export function SelectField({ label, options, error, allowEmpty = true, className = '', ...props }: SelectProps) {
  const id = useId()
  return (
    <div className={className}>
      <label htmlFor={id} className="text-sm font-medium">
        {label}
      </label>
      <select
        id={id}
        aria-invalid={error ? true : undefined}
        className={`mt-1.5 h-11 w-full rounded-xl border bg-surface px-3 text-sm outline-none focus:border-border-focus focus:ring-3 focus:ring-ring-focus ${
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
      {error && <p className="mt-1.5 text-xs text-danger">{error}</p>}
    </div>
  )
}

export function Pager({ page, totalPages, onPage }: { page: number; totalPages: number; onPage: (page: number) => void }) {
  if (totalPages <= 1) return null
  const button = 'h-9 rounded-lg border border-border-strong px-3 text-sm hover:bg-item-hover disabled:opacity-50'
  return (
    <nav aria-label={pages.common.pagination} className="mt-4 flex items-center justify-between gap-2 text-sm">
      <button type="button" className={button} disabled={page === 0} onClick={() => onPage(page - 1)}>
        {pages.common.prev}
      </button>
      <span className="text-muted">{pages.common.page(page + 1, totalPages)}</span>
      <button type="button" className={button} disabled={page + 1 >= totalPages} onClick={() => onPage(page + 1)}>
        {pages.common.next}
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
    <span className={`inline-flex h-6 shrink-0 items-center gap-1.5 rounded-full px-2.5 text-xs font-medium ${toneClass}`}>
      <span className="size-1.5 rounded-full bg-current" aria-hidden />
      {children}
    </span>
  )
}
