import { useState } from 'react'
import type { BalanceReference } from '../../api/types'
import { fromLocalInput } from '../../shared/format'
import { finance as t } from '../../shared/messages'
import { Notice, TextInput } from '../../shared/ui/form'
import { button } from '../housing/helpers'
import { post } from './api'
import { useRequestId } from './useRequestId'
import { useSubmit } from './useSubmit'

interface Props {
  reference: string
  onChange: (reference: string) => void
}

// Figures at a past time: the backend retains them under a reference, kept in the address.
export function ReferenceControl({ reference, onChange }: Props) {
  const run = useRequestId()
  const asking = useSubmit()
  const [local, setLocal] = useState('')

  const show = () =>
    asking.submit(async () => {
      const body = { asOf: fromLocalInput(local) }
      const created = await run(body, ({ requestId }) => post<BalanceReference>('/balance-references', { requestId, ...body }))
      onChange(created.referenceId)
    })

  return (
    <div className="grid min-w-0 gap-3">
      {asking.message && <Notice tone="danger">{asking.errors.asOf ? t.reference.refused : asking.message}</Notice>}
      <div className="flex flex-wrap items-end gap-3">
        <TextInput className="min-w-0 sm:max-w-xs" type="datetime-local" label={t.reference.at} value={local} onChange={(e) => setLocal(e.target.value)} />
        <button type="button" className={button} disabled={!local || asking.busy} onClick={() => void show()}>
          {asking.retry ? t.retry : t.reference.show}
        </button>
        {(reference || asking.message) && (
          <button
            type="button"
            className={button}
            onClick={() => {
              asking.reset()
              setLocal('')
              onChange('')
            }}
          >
            {t.reference.now}
          </button>
        )}
      </div>
    </div>
  )
}
