import { ChevronDown, ChevronLeft, ChevronRight } from 'lucide-react'
import { memo, useId, type SelectHTMLAttributes } from 'react'
import { useLanguage } from '../language'
import { localize, pages } from '../messages'

interface SelectProps extends Omit<SelectHTMLAttributes<HTMLSelectElement>, 'id'> {
  label: string
  options: Record<string, string>
  error?: string | null
  allowEmpty?: boolean
  hideLabel?: boolean
}

// Not drawn again while `options` is the same object: a list of all meters or claims has thousands.
const OptionList = memo(function OptionList({ options }: { options: Record<string, string> }) {
  useLanguage() // label objects from messages keep their identity when the language changes
  return Object.entries(options).map(([value, text]) => (
    <option key={value} value={value}>
      {text}
    </option>
  ))
})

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
        <OptionList options={options} />
        </select>
        <ChevronDown className="pointer-events-none absolute right-3 top-1/2 size-4 -translate-y-1/2 text-muted" aria-hidden />
      </span>
      {error && <p className="mt-1.5 text-xs text-danger">{localize(error)}</p>}
    </div>
  )
}

// Page numbers to show: first, last, the current one and, on wider screens, its neighbours.
function pageSet(page: number, total: number, neighbours: boolean): number[] {
  const around = neighbours ? [page - 1, page, page + 1] : [page]
  return [...new Set([0, ...around, total - 1])].filter((p) => p >= 0 && p < total).sort((x, y) => x - y)
}

// One row for both widths: each number and gap says whether it shows on phones, from md, or both.
// Phones (below md) get 44 px targets, so they show first, current and last only, with 16 px gaps:
// at most 5 targets of 44 px, 2 gaps and 6 spaces of 4 px = 276 px, inside the 288 px of a 320 px
// screen minus the page padding. From md the five-number window is unchanged (S3-F20
// AC-S3-F20-005-04, PR #298 review).
type PagerItem = { kind: 'page' | 'gap'; page: number; phone: boolean; desktop: boolean }

function pagerItems(page: number, total: number): PagerItem[] {
  const desktop = pageSet(page, total, true)
  const phone = pageSet(page, total, false)
  const items: PagerItem[] = []
  desktop.forEach((p, i) => {
    const desktopGap = i > 0 && p - desktop[i - 1] > 1
    const phoneIndex = phone.indexOf(p)
    const phoneGap = phoneIndex > 0 && p - phone[phoneIndex - 1] > 1
    if (desktopGap || phoneGap) items.push({ kind: 'gap', page: p, phone: phoneGap, desktop: desktopGap })
    items.push({ kind: 'page', page: p, phone: phoneIndex >= 0, desktop: true })
  })
  return items
}

const visibility = (item: PagerItem) => (item.phone && item.desktop ? '' : item.phone ? 'md:hidden' : 'max-md:hidden')

export function Pager({ page, totalPages, onPage }: { page: number; totalPages: number; onPage: (page: number) => void }) {
  if (totalPages <= 1) return null
  const arrow = 'grid size-9 max-md:size-11 shrink-0 place-items-center rounded-lg hover:bg-item-hover disabled:opacity-40 disabled:hover:bg-transparent'
  return (
    <nav aria-label={pages.common.pagination} className="mt-4 flex items-center justify-center gap-1 text-sm">
      <button type="button" aria-label={pages.common.prev} className={arrow} disabled={page === 0} onClick={() => onPage(page - 1)}>
        <ChevronLeft className="size-4" aria-hidden />
      </button>
      {pagerItems(page, totalPages).map((item) =>
        item.kind === 'gap' ? (
          <span key={`gap-${item.page}`} className={`grid h-9 w-4 shrink-0 place-items-center text-muted md:w-9 ${visibility(item)}`} aria-hidden>
            …
          </span>
        ) : (
          <button
            key={item.page}
            type="button"
            aria-current={item.page === page ? 'page' : undefined}
            aria-label={pages.common.page(item.page + 1, totalPages)}
            onClick={() => onPage(item.page)}
            className={`h-9 min-w-9 max-md:h-11 max-md:min-w-11 shrink-0 rounded-lg px-2 tabular-nums ${visibility(item)} ${item.page === page ? 'bg-primary-light font-medium text-primary' : 'hover:bg-item-hover'}`}
          >
            {item.page + 1}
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
