import { text } from '../messages'
import type { ReactNode } from 'react'

// One label/value pair inside a <dl>. Empty values show text.emptyValue.
export function Field({ label, value }: { label: string; value: ReactNode | null | undefined }) {
  const empty = value === null || value === undefined || value === ''
  return (
    <div className="min-w-0">
      <dt className="text-xs text-muted">{label}</dt>
      <dd className={`mt-0.5 break-words text-sm ${empty ? 'text-muted' : ''}`}>{empty ? text.emptyValue : value}</dd>
    </div>
  )
}
