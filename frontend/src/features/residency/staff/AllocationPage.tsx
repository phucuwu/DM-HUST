import { useQueryClient } from '@tanstack/react-query'
import { KeyRound } from 'lucide-react'
import { useCallback, useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router'
import { ErrorCode, isApiError } from '../../../api/errors'
import type { AllocationCandidate, CandidatePage } from '../../../api/types'
import { formatDate, formatDateTime } from '../../../shared/format'
import { messageFor, pages, residency, text } from '../../../shared/messages'
import { EmptyState } from '../../../shared/ui/EmptyState'
import { ErrorState } from '../../../shared/ui/ErrorState'
import { StatusBadge } from '../../../shared/ui/fields'
import { Notice } from '../../../shared/ui/form'
import { PageTitle } from '../../../shared/ui/PageTitle'
import { card } from '../../applications/helpers'
import { paths } from '../../auth/permissions'
import { cell, primary, rowClass } from '../../housing/helpers'
import { Table } from '../../housing/shared'
import { allocateRoom, residencyKeys, useCandidates } from '../api'
import { CommandDialog } from '../CommandDialog'
import { Feedback, type FeedbackState } from '../Feedback'
import { roomText, usePageParam } from '../helpers'
import { PagedList } from '../PagedList'
import { linkClass, Student } from './Labels'
import { RoomPicker } from './RoomPicker'

const t = residency.allocation
const stay = (c: AllocationCandidate) => residency.dates(formatDate(c.stayStart), formatDate(c.stayEnd))

// The room itself cannot be used: another one has to be chosen (AC-S2-F24-003-06).
function roomRefusal(cause: unknown): string | null {
  if (!isApiError(cause)) return null
  if (cause.code === ErrorCode.NOT_FOUND) return t.roomNotFound
  return cause.code === ErrorCode.ROOM_NOT_ALLOCATABLE || cause.code === ErrorCode.ALLOCATION_HELD ? messageFor(cause.code) : null
}

function Queue({ data, onAllocate }: { data: CandidatePage; onAllocate: (candidate: AllocationCandidate) => void }) {
  const next = data.firstQualifyingApplicationId
  return (
    <div className="grid gap-4">
      {!next && <Notice tone="warning">{t.noneQualifies}</Notice>}
      {next && !data.items.some((c) => c.applicationId === next) && <Notice tone="info">{t.elsewhere}</Notice>}
      <Table head={[t.position, residency.field.student, t.result, t.reference, t.score, t.applicationTime, residency.field.stay, t.preferences, t.closesAt]}>
        {data.items.map((c) => (
          <tr key={c.applicationId} className={rowClass}>
            <td className={`${cell} tabular-nums`}>{c.position}</td>
            <td className={`${cell} whitespace-nowrap`}>
              <Student student={c.student} />
            </td>
            <td className={`${cell} min-w-44`}>
              <StatusBadge tone={c.result === 'QUALIFIES' ? 'success' : 'muted'}>{c.skipReason ? residency.skip[c.skipReason] : t.qualifies}</StatusBadge>
              {c.applicationId === next && (
                <button type="button" className={`${primary} mt-2 block`} onClick={() => onAllocate(c)}>
                  {t.allocate}
                </button>
              )}
            </td>
            <td className={cell}>
              <Link to={paths.reviewApplication(c.applicationId)} className={`${linkClass} whitespace-nowrap tabular-nums`}>
                {c.reference}
              </Link>
            </td>
            <td className={`${cell} tabular-nums`}>{c.score}</td>
            <td className={`${cell} whitespace-nowrap`}>{formatDateTime(c.applicationTime)}</td>
            <td className={`${cell} whitespace-nowrap`}>{stay(c)}</td>
            <td className={`${cell} min-w-48 break-words`}>{c.preferences ?? text.emptyValue}</td>
            <td className={`${cell} whitespace-nowrap`}>{formatDateTime(c.allocationClosesAt)}</td>
          </tr>
        ))}
      </Table>
    </div>
  )
}

// The next room for the next qualifying application (AC-S2-F24-003-01 to 003-06).
export function AllocationPage() {
  const [params, setParams] = useSearchParams()
  const [page, setPage] = usePageParam()
  const buildingId = params.get('building') ?? ''
  const roomId = params.get('room') ?? ''
  const list = useCandidates(roomId, page)
  const queryClient = useQueryClient()
  const navigate = useNavigate()
  const [chosen, setChosen] = useState<AllocationCandidate | null>(null)
  const [feedback, setFeedback] = useState<FeedbackState>(null)
  const close = useCallback(() => setChosen(null), [])
  const refused = list.isError ? roomRefusal(list.error) : null

  const choose = (building: string, room: string) => {
    setFeedback(null)
    setParams({ ...(building && { building }), ...(room && { room }) })
  }
  const reload = () => queryClient.invalidateQueries({ queryKey: residencyKeys.staff })

  return (
    <section>
      <PageTitle icon={KeyRound} kind="rooms">
        {residency.nav.allocation}
      </PageTitle>
      <div className="mt-5 grid gap-4">
        <section aria-labelledby="room-choice" className={card}>
          <h2 id="room-choice" className="mb-4 font-medium">
            {t.chooseRoom}
          </h2>
          <RoomPicker buildingId={buildingId} roomId={roomId} onChange={choose} />
        </section>
        {refused ? <Notice tone="danger">{refused}</Notice> : <Feedback state={feedback} staff />}
        {!roomId ? (
          <EmptyState>{t.chooseHint}</EmptyState>
        ) : refused ? null : list.isError ? (
          <ErrorState title={pages.common.loadFailed} detail={text.checkNetwork} onRetry={() => void list.refetch()} />
        ) : (
          <div className="min-w-0">
            {list.data && (
              <p className="mb-2 text-sm text-muted">
                {roomText(list.data.room)} · {t.evaluatedAt(formatDateTime(list.data.evaluatedAt))}
              </p>
            )}
            <PagedList query={list} page={page} onPage={setPage} empty={t.emptyQueue}>
              {(_, data) => <Queue data={data} onAllocate={setChosen} />}
            </PagedList>
          </div>
        )}
      </div>
      {chosen && list.data && (
        <CommandDialog
          title={t.confirmTitle}
          detail={
            <dl className="grid gap-2 text-foreground">
              {[
                [residency.field.student, `${chosen.student.fullName ?? residency.unknown} (${chosen.student.studentId ?? residency.unknown})`],
                [residency.field.room, roomText(list.data.room)],
                [residency.field.stay, stay(chosen)],
              ].map(([label, value]) => (
                <div key={label}>
                  <dt className="text-xs text-muted">{label}</dt>
                  <dd>{value}</dd>
                </div>
              ))}
            </dl>
          }
          confirmLabel={t.allocate}
          send={() => allocateRoom({ roomId, applicationId: chosen.applicationId, applicationRevision: chosen.applicationRevision })}
          onDone={(created) => {
            void reload()
            void navigate(paths.assignment(created.id), { state: { feedback: { text: t.done } } })
          }}
          onRefused={(code) => {
            setChosen(null)
            setFeedback({ refused: code })
            void reload()
          }}
          onClose={close}
        />
      )}
    </section>
  )
}
