import { Banknote } from 'lucide-react'
import { useState } from 'react'
import type { QueueClaim } from '../../../api/types'
import { formatDate, formatDateTime, formatVndText } from '../../../shared/format'
import { payments } from '../../../shared/messages'
import { Notice } from '../../../shared/ui/form'
import { PageTitle } from '../../../shared/ui/PageTitle'
import { button, cell, rowClass } from '../../housing/helpers'
import { Table } from '../../housing/shared'
import { usePageParam } from '../../residency/helpers'
import { PagedList } from '../../residency/PagedList'
import { useRequestId } from '../useRequestId'
import { useClaims } from './api'
import { ClaimPanel } from './ClaimPanel'

type Message = { tone: 'success' | 'danger'; text: string }

export function ClaimQueuePage() {
  const t = payments.claims
  const [page, setPage] = usePageParam()
  const claims = useClaims(page)
  const [chosen, setChosen] = useState<QueueClaim | null>(null)
  const [message, setMessage] = useState<Message | null>(null)
  // Held here, so that a send with a lost answer keeps its id when the panel is closed.
  const confirmRun = useRequestId()
  const rejectRun = useRequestId()

  return (
    <section>
      <PageTitle icon={Banknote} kind="rooms">
        {payments.nav.claims}
      </PageTitle>
      <div className="mt-5 grid grid-cols-1 gap-4">
        {message && <Notice tone={message.tone}>{message.text}</Notice>}
        <div className={`grid grid-cols-1 items-start gap-4 ${chosen ? 'xl:grid-cols-[minmax(0,1fr)_minmax(0,28rem)]' : ''}`}>
          <div className="min-w-0">
            <PagedList query={claims} page={page} onPage={setPage} empty={t.empty}>
              {(items) => (
                <Table head={[t.submittedAt, t.reportedDate, t.reportedAmount, t.reportedReference, t.actions]}>
                  {items.map((claim) => (
                    <tr key={claim.id} className={rowClass}>
                      <td className={cell}>{formatDateTime(claim.submittedAt)}</td>
                      <td className={cell}>{formatDate(claim.reportedDate)}</td>
                      <td className={`${cell} whitespace-nowrap tabular-nums`}>{formatVndText(claim.reportedAmountVnd)}</td>
                      <td className={`${cell} break-all`}>{claim.reportedReference}</td>
                      <td className={cell}>
                        <button
                          type="button"
                          className={button}
                          aria-label={t.openLabel(claim.reportedReference)}
                          onClick={() => {
                            setMessage(null)
                            setChosen(claim)
                          }}
                        >
                          {t.open}
                        </button>
                      </td>
                    </tr>
                  ))}
                </Table>
              )}
            </PagedList>
          </div>
          {chosen && (
            <ClaimPanel
              key={chosen.id}
              claim={chosen}
              confirmRun={confirmRun}
              rejectRun={rejectRun}
              onClose={() => setChosen(null)}
              onDecided={(next) => {
                setChosen(null)
                setMessage(next)
              }}
            />
          )}
        </div>
      </div>
    </section>
  )
}
