import { text } from '../messages'
import type { ReactNode } from 'react'

// One label/value pair inside a <dl>. Empty values show text.emptyValue. `className` places the
// pair in the grid; wrapping a Field in another <div> breaks the <dl> structure (S3-F20 AC-005-02).
export function Field({ label, value, className = '' }: { label: string; value: ReactNode | null | undefined; className?: string }) {
  const empty = value === null || value === undefined || value === ''
  return (
    <div className={`min-w-0 ${className}`.trim()}>
      <dt className="text-xs text-muted">{label}</dt>
      <dd className={`mt-0.5 break-words text-sm ${empty ? 'text-muted' : ''}`}>{empty ? text.emptyValue : value}</dd>
    </div>
  )
}
