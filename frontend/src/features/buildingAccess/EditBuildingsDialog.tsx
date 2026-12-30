import { useRef, useState } from 'react'
import { ErrorCode, isApiError } from '../../api/errors'
import type { Building, StaffBuildingAccess, StaffBuildingChange } from '../../api/types'
import { accountArea, accountDetail, messageFor, pages } from '../../shared/messages'
import { Notice, TextArea } from '../../shared/ui/form'
import { FormDialog } from '../staffAccounts/FormDialog'
import { changeBuildings } from './api'

interface Props {
  member: StaffBuildingAccess
  buildings: Building[]
  onDone: (result: StaffBuildingChange) => void
  onRefused: (message: string) => void
  onClose: () => void
}

export function EditBuildingsDialog({ member, buildings, onDone, onRefused, onClose }: Props) {
  const held = member.buildings.map((b) => b.id)
  const [chosen, setChosen] = useState(held)
  const [reason, setReason] = useState('')
  const [reasonError, setReasonError] = useState<string | null>(null)
  const [problem, setProblem] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)
  const busyRef = useRef(false)
  const t = accountArea.buildings

  // A held building that the list no longer has can still be removed.
  const options = [
    ...buildings.map((b) => ({ id: b.id, label: b.status === 'ACTIVE' ? b.code : `${b.code} (${t.inactive})` })),
    ...member.buildings.filter((b) => !buildings.some((x) => x.id === b.id)).map((b) => ({ id: b.id, label: b.code })),
  ]

  const submit = async () => {
    if (busyRef.current) return
    const add = chosen.filter((id) => !held.includes(id))
    const remove = held.filter((id) => !chosen.includes(id))
    const text = reason.trim()
    const nothing = !add.length && !remove.length ? t.nothingChanged : null
    const bad = !text ? pages.common.reasonRequired : [...text].length > 500 ? pages.common.reasonTooLong : null
    setProblem(nothing)
    setReasonError(bad)
    if (nothing || bad) return

    busyRef.current = true
    setBusy(true)
    try {
      onDone(await changeBuildings(member.accountId, { add, remove, reason: text }))
    } catch (cause) {
      const details = isApiError(cause) ? cause.details : []
      const onReason = details.find((d) => d.field === 'reason')
      if (onReason) {
        setReasonError(accountDetail(onReason.code))
        busyRef.current = false
        setBusy(false)
      } else if (details.length) onRefused(accountDetail(details[0].code))
      else onRefused(messageFor(isApiError(cause) ? cause.code : ErrorCode.UNKNOWN))
    }
  }

  return (
    <FormDialog title={t.editTitle(member.fullName)} confirmLabel={t.save} busy={busy} onSubmit={() => void submit()} onClose={onClose}>
      {problem && <Notice tone="danger">{problem}</Notice>}
      <fieldset>
        <legend className="text-sm font-medium">{t.building}</legend>
        <div className="mt-1.5 grid max-h-52 grid-cols-2 gap-x-3 overflow-y-auto">
          {options.map((b) => (
            <label key={b.id} className="flex min-h-9 max-md:min-h-11 items-center gap-2 break-words text-sm">
              <input
                type="checkbox"
                className="size-4 shrink-0 accent-primary"
                checked={chosen.includes(b.id)}
                onChange={(e) => setChosen(e.target.checked ? [...chosen, b.id] : chosen.filter((id) => id !== b.id))}
              />
              {b.label}
            </label>
          ))}
        </div>
      </fieldset>
      <TextArea label={accountArea.reason} value={reason} error={reasonError} maxLength={500} onChange={(e) => setReason(e.target.value)} />
    </FormDialog>
  )
}
