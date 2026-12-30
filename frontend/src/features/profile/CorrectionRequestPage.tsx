import { FilePen } from 'lucide-react'
import { useQueryClient } from '@tanstack/react-query'
import { useRef, useState, type FormEvent } from 'react'
import { ErrorCode, isApiError } from '../../api/errors'
import type { CorrectableField, CorrectionRequest } from '../../api/types'
import { formatDate } from '../../shared/format'
import { enrollmentLabel, fieldLabel, genderLabel, localize, messageFor, pages, requestStatusLabel, text } from '../../shared/messages'
import { ErrorState } from '../../shared/ui/ErrorState'
import { SelectField, StatusBadge } from '../../shared/ui/fields'
import { Notice, SubmitButton, TextInput } from '../../shared/ui/form'
import { LoadingState } from '../../shared/ui/LoadingState'
import { emailError, serverFieldErrors, type FieldErrors } from '../auth/validation'
import { valueText } from './valueText'
import { correctionSubmission, submitCorrectionRequest, useOwnRequests } from './api'
import { PageTitle } from '../../shared/ui/PageTitle'

// Student ID and phone are never offered (AC-S1-F07-003-01).
const FIELDS: CorrectableField[] = ['fullName', 'email', 'faculty', 'academicProgram', 'enrollmentStatus', 'gender']
const LIMITS: Partial<Record<CorrectableField, number>> = { fullName: 200, faculty: 200, academicProgram: 200 }
const statusTone = { OPEN: 'warning', APPROVED: 'success', REJECTED: 'danger' } as const


function RequestCard({ request }: { request: CorrectionRequest }) {
  return (
    <li className="rounded-xl border border-border-strong bg-surface p-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <StatusBadge tone={statusTone[request.status]}>{requestStatusLabel[request.status]}</StatusBadge>
        <span className="text-xs text-muted">{formatDate(request.submittedAt)}</span>
      </div>
      <dl className="mt-3 grid gap-1 text-sm">
        {Object.entries(request.changes).map(([field, value]) => (
          <div key={field} className="flex flex-wrap gap-x-2">
            <dt className="text-muted">{fieldLabel[field]}:</dt>
            <dd className="break-words">{valueText(field, value)}</dd>
          </div>
        ))}
      </dl>
      <p className="mt-2 break-words text-sm">
        <span className="text-muted">{pages.common.reason}: </span>
        {request.reason}
      </p>
      {request.decisionReason && (
        <p className="mt-1 break-words text-sm">
          <span className="text-muted">{pages.correction.decision}: </span>
          {request.decisionReason}
        </p>
      )}
    </li>
  )
}

function RequestForm() {
  const queryClient = useQueryClient()
  const [chosen, setChosen] = useState<CorrectableField[]>([])
  const [values, setValues] = useState<Partial<Record<CorrectableField, string>>>({})
  const [errors, setErrors] = useState<FieldErrors<CorrectableField | 'reason' | 'fields'>>({})
  const [notice, setNotice] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)
  const busyRef = useRef(false)

  const toggle = (field: CorrectableField) =>
    setChosen((c) => (c.includes(field) ? c.filter((f) => f !== field) : [...c, field]))

  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    if (busyRef.current) return
    const found: FieldErrors<CorrectableField | 'reason' | 'fields'> = {}
    if (!chosen.length) found.fields = pages.correction.noField
    for (const field of chosen) {
      const value = (values[field] ?? '').trim()
      if (!value) found[field] = pages.common.required
      else if (field === 'email' && emailError(value)) found[field] = emailError(value)!
      else if (LIMITS[field] && value.length > LIMITS[field]) found[field] = pages.common.tooLong(LIMITS[field])
    }
    const reason = String(new FormData(event.currentTarget).get('reason') ?? '')
    if (!reason.trim()) found.reason = pages.common.reasonRequired
    else if (reason.trim().length > 500) found.reason = pages.common.reasonTooLong
    setErrors(found)
    setNotice(null)
    if (Object.keys(found).length) return

    busyRef.current = true
    setBusy(true)
    const submission = correctionSubmission(queryClient)
    try {
      const changes = Object.fromEntries(chosen.map((f) => [f, (values[f] ?? '').trim()]))
      const created = await submitCorrectionRequest(changes, reason.trim())
      await submission.accept(created)
    } catch (cause) {
      if (isApiError(cause) && cause.code === ErrorCode.CORRECTION_REQUEST_ALREADY_OPEN) {
        setNotice(pages.correction.openExists)
        await submission.conflict()
      } else if (isApiError(cause) && cause.code === ErrorCode.VALIDATION_FAILED) {
        setErrors(serverFieldErrors(cause.details, {}))
      } else setNotice(messageFor(isApiError(cause) ? cause.code : ErrorCode.UNKNOWN))
    } finally {
      busyRef.current = false
      setBusy(false)
    }
  }

  return (
    <form noValidate onSubmit={(e) => void submit(e)} className="grid gap-4 rounded-xl border border-border-strong bg-surface p-5 sm:p-6">
      <p className="text-sm text-muted">{pages.correction.intro}</p>
      {notice && <Notice tone="danger">{notice}</Notice>}
      <fieldset>
        <legend className="text-sm font-medium">{pages.correction.fieldsLegend}</legend>
        <div className="mt-2 grid gap-2 sm:grid-cols-2">
          {FIELDS.map((field) => (
            <label key={field} className="flex items-center gap-2 text-sm">
              <input type="checkbox" checked={chosen.includes(field)} onChange={() => toggle(field)} className="size-4 accent-primary" />
              {fieldLabel[field]}
            </label>
          ))}
        </div>
        {errors.fields && <p className="mt-1.5 text-xs text-danger">{localize(errors.fields)}</p>}
      </fieldset>

      {chosen.map((field) =>
        field === 'enrollmentStatus' || field === 'gender' ? (
          <SelectField
            key={field}
            label={fieldLabel[field]}
            options={field === 'gender' ? genderLabel : enrollmentLabel}
            value={values[field] ?? ''}
            error={errors[field]}
            onChange={(e) => setValues((v) => ({ ...v, [field]: e.target.value }))}
          />
        ) : (
          <TextInput
            key={field}
            label={fieldLabel[field]}
            name={field}
            type={field === 'email' ? 'email' : 'text'}
            value={values[field] ?? ''}
            error={errors[field]}
            onChange={(e) => setValues((v) => ({ ...v, [field]: e.target.value }))}
          />
        ),
      )}

      <TextInput label={pages.common.reason} name="reason" error={errors.reason} />
      <div className="sm:max-w-xs">
        <SubmitButton busy={busy} busyLabel={pages.correction.sending}>
          {pages.correction.send}
        </SubmitButton>
      </div>
    </form>
  )
}

// AC-S1-F07-003-01 to 003-04.
export function CorrectionRequestPage() {
  const requests = useOwnRequests()
  const items = requests.data?.items ?? []
  const open = items.find((r) => r.status === 'OPEN')

  return (
    <section className="max-w-3xl">
      <PageTitle icon={FilePen} kind="students">{pages.correction.title}</PageTitle>
      <div className="mt-5 grid gap-5">
        {requests.isPending ? (
          <LoadingState />
        ) : requests.isError ? (
          <ErrorState title={pages.common.loadFailed} detail={text.checkNetwork} onRetry={() => void requests.refetch()} />
        ) : (
          <>
            {open ? <Notice tone="info">{pages.correction.openExists}</Notice> : <RequestForm />}
            <RequestHistory items={items} />
          </>
        )}
      </div>
    </section>
  )
}

const RECENT_COUNT = 3

function RequestHistory({ items }: { items: CorrectionRequest[] }) {
  const [expanded, setExpanded] = useState(false)
  const recent = items.filter((request, index) => index < RECENT_COUNT || request.status === 'OPEN')

  return (
    <div>
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h2 className="text-sm font-medium text-muted">{pages.correction.mine}</h2>
        {recent.length < items.length && (
          <button
            type="button"
            className="min-h-10 text-sm font-medium text-primary underline"
            aria-expanded={expanded}
            aria-controls="correction-history"
            onClick={() => setExpanded(!expanded)}
          >
            {expanded ? pages.correction.showLess : pages.correction.showAll(items.length)}
          </button>
        )}
      </div>
      {items.length === 0 ? (
        <p className="mt-2 text-sm text-muted">{pages.correction.none}</p>
      ) : (
        <ul id="correction-history" className="mt-2 grid gap-3">
          {(expanded ? items : recent).map((request) => (
            <RequestCard key={request.requestId} request={request} />
          ))}
        </ul>
      )}
    </div>
  )
}
