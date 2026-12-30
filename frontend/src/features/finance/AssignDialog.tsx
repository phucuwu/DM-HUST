import { useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import type { Meter, MeterAssignment } from '../../api/types'
import { fromLocalInput } from '../../shared/format'
import { finance as t } from '../../shared/messages'
import { SelectField } from '../../shared/ui/fields'
import { TextInput } from '../../shared/ui/form'
import { useBuildings } from '../housing/api'
import { useBuildingRooms } from '../residency/api'
import { financeKeys, post } from './api'
import { evidenceProblem, useEvidence } from './evidence'
import { FileField } from './FileField'
import { FinanceDialog } from './FinanceDialog'
import { useRequestId } from './useRequestId'

export function AssignDialog({ meter, onClose }: { meter: Meter; onClose: () => void }) {
  const client = useQueryClient()
  const run = useRequestId()
  const upload = useEvidence()
  const [buildingId, setBuildingId] = useState('')
  const [roomId, setRoomId] = useState('')
  const [from, setFrom] = useState('')
  const [to, setTo] = useState('')
  const [file, setFile] = useState<File | null>(null)
  const [tried, setTried] = useState(false)
  const buildings = useBuildings({ page: 0, size: 100 })
  const rooms = useBuildingRooms(buildingId)

  const check = () => {
    setTried(true)
    return !!roomId && !!from && !evidenceProblem(file)
  }

  const send = async () => {
    const evidence = await upload('REPLACEMENT', file!)
    const body = {
      roomId,
      effectiveFrom: fromLocalInput(from),
      effectiveTo: to ? fromLocalInput(to) : null,
      evidenceReference: evidence.id,
      expectedRevision: meter.revision,
    }
    return run(body, ({ requestId }) => post<MeterAssignment>(`/meters/${meter.id}/assignments`, { requestId, ...body }))
  }

  return (
    <FinanceDialog
      title={t.assignment.assign}
      confirmLabel={t.assignment.assign}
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
          <SelectField
            label={t.assignment.building}
            options={Object.fromEntries((buildings.data?.items ?? []).map((b) => [b.id, b.code]))}
            value={buildingId}
            onChange={(e) => {
              setBuildingId(e.target.value)
              setRoomId('')
            }}
          />
          <SelectField
            label={t.assignment.room}
            disabled={!buildingId}
            options={Object.fromEntries((rooms.data ?? []).map((r) => [r.id, r.roomNumber]))}
            value={roomId}
            error={errors.roomId ?? (tried && !roomId ? t.required : null)}
            onChange={(e) => setRoomId(e.target.value)}
          />
          <TextInput label={t.assignment.from} type="datetime-local" value={from} error={errors.effectiveFrom ?? (tried && !from ? t.required : null)} onChange={(e) => setFrom(e.target.value)} />
          <TextInput label={t.assignment.toOptional} type="datetime-local" value={to} error={errors.effectiveTo} onChange={(e) => setTo(e.target.value)} />
          <FileField label={t.evidence} file={file} onFile={setFile} error={tried ? evidenceProblem(file) : null} />
        </>
      )}
    </FinanceDialog>
  )
}
