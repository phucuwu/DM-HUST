import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import type { Page, Tariff } from '../../api/types'
import { finance as t, pages } from '../../shared/messages'
import { Dialog } from '../../shared/ui/Dialog'
import { TextArea, TextInput } from '../../shared/ui/form'
import { button, cell, rowClass } from '../housing/helpers'
import { Table } from '../housing/shared'
import { PagedList } from '../residency/PagedList'
import { finance, financeKeys, post } from './api'
import { evidenceProblem, useEvidence } from './evidence'
import { FileField } from './FileField'
import { FinanceDialog } from './FinanceDialog'
import { DECIMAL, monthText } from './helpers'
import { useRequestId } from './useRequestId'

export function TariffHistoryDialog({ tariff, onClose }: { tariff: Tariff; onClose: () => void }) {
  const [page, setPage] = useState(0)
  const history = useQuery({
    queryKey: [...financeKeys.all, 'tariffHistory', tariff.id, page],
    queryFn: () => finance<Page<Tariff>>(`/utility-tariffs/${tariff.id}/history`, { query: { page, size: 20 } }),
  })
  return (
    <Dialog
      title={t.tariff.historyTitle(monthText(tariff.effectiveMonth))}
      onClose={onClose}
      footer={
        <button type="button" className={button} onClick={onClose}>
          {pages.common.close}
        </button>
      }
    >
      <PagedList query={history} page={page} onPage={setPage} empty={t.tariff.empty}>
        {(items) => (
          <Table head={[t.reading.revision, t.tariff.price, t.tariff.state]}>
            {items.map((r) => (
              <tr key={r.revision} className={rowClass}>
                <td className={`${cell} tabular-nums`}>{r.revision}</td>
                <td className={`${cell} tabular-nums`}>{r.unitPrice ?? '—'}</td>
                <td className={cell}>{r.cancelled ? t.tariff.cancelled : t.tariff.active}</td>
              </tr>
            ))}
          </Table>
        )}
      </PagedList>
    </Dialog>
  )
}

// Changes or cancels a future tariff. CORRECT_EFFECTIVE is not offered (D-07).
export function AmendDialog({ tariff, action, onClose }: { tariff: Tariff; action: 'SUPERSEDE_FUTURE' | 'CANCEL_FUTURE'; onClose: () => void }) {
  const client = useQueryClient()
  const run = useRequestId()
  const upload = useEvidence()
  const [price, setPrice] = useState('')
  const [reason, setReason] = useState('')
  const [file, setFile] = useState<File | null>(null)
  const [tried, setTried] = useState(false)
  const cancel = action === 'CANCEL_FUTURE'
  const priceOk = cancel || DECIMAL.test(price.trim())
  const title = cancel ? t.tariff.cancelTitle(monthText(tariff.effectiveMonth)) : t.tariff.changeTitle(monthText(tariff.effectiveMonth))

  const check = () => {
    setTried(true)
    return priceOk && !!reason.trim() && !evidenceProblem(file)
  }

  const send = async () => {
    const evidence = await upload('CORRECTION', file!)
    const body = { expectedRevision: tariff.revision, action, unitPrice: cancel ? null : price.trim(), reason: reason.trim(), evidenceReference: evidence.id }
    return run(body, ({ requestId, correctionId }) => post<Tariff>(`/utility-tariffs/${tariff.id}/amendments`, { requestId, sourceCorrectionId: correctionId, ...body }))
  }

  return (
    <FinanceDialog
      title={title}
      confirmLabel={cancel ? t.tariff.cancelConfirm : t.tariff.change}
      danger={cancel}
      check={check}
      send={send}
      onDone={() => {
        void client.invalidateQueries({ queryKey: financeKeys.all })
        onClose()
      }}
      onClose={onClose}
    >
      {(errors) => (
        <>
          {!cancel && <TextInput label={t.tariff.price} inputMode="decimal" value={price} error={errors.unitPrice ?? (tried && !priceOk ? t.decimal : null)} onChange={(e) => setPrice(e.target.value)} />}
          <TextArea label={t.correct.reason} maxLength={1000} value={reason} error={errors.reason ?? (tried && !reason.trim() ? t.required : null)} onChange={(e) => setReason(e.target.value)} />
          <FileField label={t.evidence} file={file} onFile={setFile} error={tried ? evidenceProblem(file) : null} />
        </>
      )}
    </FinanceDialog>
  )
}
