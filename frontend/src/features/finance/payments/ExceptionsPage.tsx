import { ArrowLeftRight } from 'lucide-react'
import { useCallback, useState } from 'react'
import { ErrorCode, isApiError } from '../../../api/errors'
import { formatDateTime } from '../../../shared/format'
import { messageFor, payments } from '../../../shared/messages'
import { Notice } from '../../../shared/ui/form'
import { PageTitle } from '../../../shared/ui/PageTitle'
import { saveAs } from '../../applications/files'
import { button, cell, primary, rowClass } from '../../housing/helpers'
import { Table } from '../../housing/shared'
import { usePageParam } from '../../residency/helpers'
import { PagedList } from '../../residency/PagedList'
import { useRequestId } from '../useRequestId'
import { bankEvidence, useExceptions } from './api'
import { CorrectionBlock } from './CorrectionBlock'
import { ExceptionForm } from './ExceptionForm'

type Message = { tone: 'success' | 'danger'; text: string }

export function ExceptionsPage() {
  const t = payments.exceptions
  const [page, setPage] = usePageParam()
  const exceptions = useExceptions(page)
  const [adding, setAdding] = useState(false)
  const [message, setMessage] = useState<Message | null>(null)
  const run = useRequestId()
  const close = useCallback(() => setAdding(false), [])

  const download = async (receiptId: string) => {
    setMessage(null)
    try {
      saveAs(await bankEvidence(receiptId), 'bank-extract.pdf')
    } catch (cause) {
      setMessage({ tone: 'danger', text: messageFor(isApiError(cause) ? cause.code : ErrorCode.UNKNOWN) })
    }
  }

  return (
    <section>
      <PageTitle icon={ArrowLeftRight} kind="rooms">
        {payments.nav.exceptions}
      </PageTitle>
      <div className="mt-5 grid grid-cols-1 gap-4">
        <div>
          <button
            type="button"
            className={primary}
            onClick={() => {
              setMessage(null)
              setAdding(true)
            }}
          >
            {t.register}
          </button>
        </div>
        {message && <Notice tone={message.tone}>{message.text}</Notice>}
        <div className="min-w-0">
          <PagedList query={exceptions} page={page} onPage={setPage} empty={t.empty}>
            {(items) => (
              <Table head={[t.openedAt, t.kindColumn, t.reason, t.claim, t.receipt, payments.claims.actions]}>
                {items.map((item) => (
                  <tr key={item.id} className={rowClass}>
                    <td className={cell}>{formatDateTime(item.openedAt)}</td>
                    <td className={cell}>{payments.exceptionKind[item.kind]}</td>
                    <td className={`${cell} break-words`}>{item.reason}</td>
                    <td className={`${cell} break-all text-xs`}>{item.claimId ?? '—'}</td>
                    <td className={`${cell} break-all text-xs`}>{item.receiptId ?? '—'}</td>
                    <td className={cell}>
                      {item.receiptId && (
                        <button type="button" className={button} onClick={() => void download(item.receiptId!)}>
                          {t.download}
                        </button>
                      )}
                    </td>
                  </tr>
                ))}
              </Table>
            )}
          </PagedList>
        </div>
        <CorrectionBlock />
      </div>
      {adding && (
        <ExceptionForm
          run={run}
          onSaved={() => {
            setAdding(false)
            setMessage({ tone: 'success', text: t.saved })
          }}
          onClose={close}
        />
      )}
    </section>
  )
}
