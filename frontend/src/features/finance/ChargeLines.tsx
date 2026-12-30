import { useState } from 'react'
import type { ChargeLine } from '../../api/types'
import { formatVndText } from '../../shared/format'
import { finance as t } from '../../shared/messages'
import { CalculationDetails } from './CalculationDetails'

export function LineToggle({ line, who }: { line: ChargeLine; who?: string }) {
  const [open, setOpen] = useState(false)
  return (
    <div className="min-w-0">
      <button
        type="button"
        aria-expanded={open}
        aria-label={who ? `${t.kind[line.kind]} – ${who}` : undefined}
        onClick={() => setOpen((v) => !v)}
        className="min-h-9 text-left font-medium text-primary underline-offset-2 hover:underline max-md:min-h-11"
      >
        {who ? `${t.kind[line.kind]}: ${formatVndText(line.amountVnd)}` : t.kind[line.kind]}
      </button>
      {open && <CalculationDetails line={line} />}
    </div>
  )
}
