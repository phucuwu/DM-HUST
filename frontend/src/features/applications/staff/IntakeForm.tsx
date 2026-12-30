import { useState, type FormEvent } from 'react'
import type { Intake, IntakeDraft, PriorityCategory } from '../../../api/types'
import { fromLocalInput, toLocalInput } from '../../../shared/format'
import { applications, pages } from '../../../shared/messages'
import { Notice, SubmitButton, TextArea, TextInput } from '../../../shared/ui/form'
import { commandError } from '../helpers'

const t = applications.intakeForm
const lines = (value: string) => value.split('\n').map((l) => l.trim()).filter(Boolean)

function start(intake?: Intake) {
  const time = (iso: string | null | undefined) => (iso ? toLocalInput(iso) : '')
  const documents = (c: PriorityCategory) => (intake?.documentRules?.[c] ?? []).join('\n')
  return {
    name: intake?.name ?? '',
    opensAt: time(intake?.opensAt),
    closesAt: time(intake?.closesAt),
    stayStart: intake?.stayStart ?? '',
    stayEnd: intake?.stayEnd ?? '',
    reviewDeadline: time(intake?.reviewDeadline),
    allocationClosesAt: time(intake?.allocationClosesAt),
    eligibilityText: intake?.eligibilityText ?? '',
    DISABILITY: documents('DISABILITY'),
    FINANCIAL_HARDSHIP: documents('FINANCIAL_HARDSHIP'),
  }
}

type Values = ReturnType<typeof start>
type Errors = Partial<Record<keyof Values, string>>

// The rules of IntakeDraft in http-api.md: only the name is needed, present fields must be in order.
function check(v: Values): Errors {
  const errors: Errors = {}
  if (!v.name.trim()) errors.name = pages.common.required
  else if (v.name.trim().length > 200) errors.name = pages.common.tooLong(200)
  if (v.opensAt && v.closesAt && v.opensAt >= v.closesAt) errors.closesAt = t.afterOpens
  if (v.stayStart && v.stayEnd && v.stayStart > v.stayEnd) errors.stayEnd = applications.form.dateOrder
  if (v.closesAt && v.reviewDeadline && v.closesAt >= v.reviewDeadline) errors.reviewDeadline = t.afterCloses
  const before = v.reviewDeadline || v.closesAt
  if (before && v.allocationClosesAt && before >= v.allocationClosesAt) errors.allocationClosesAt = v.reviewDeadline ? t.afterReview : t.afterCloses
  if (v.eligibilityText.length > 2000) errors.eligibilityText = pages.common.tooLong(2000)
  for (const c of ['DISABILITY', 'FINANCIAL_HARDSHIP'] as const) {
    const documents = lines(v[c])
    if (documents.length > 20 || documents.some((d) => d.length > 200)) errors[c] = t.documentsLimit
  }
  return errors
}

function toDraft(v: Values): IntakeDraft {
  const time = (value: string) => (value ? fromLocalInput(value) : null)
  const rules: IntakeDraft['documentRules'] = {}
  for (const c of ['DISABILITY', 'FINANCIAL_HARDSHIP'] as const) {
    const documents = lines(v[c])
    if (documents.length) rules[c] = documents
  }
  return {
    name: v.name.trim(),
    opensAt: time(v.opensAt),
    closesAt: time(v.closesAt),
    stayStart: v.stayStart || null,
    stayEnd: v.stayEnd || null,
    reviewDeadline: time(v.reviewDeadline),
    allocationClosesAt: time(v.allocationClosesAt),
    eligibilityText: v.eligibilityText.trim() || null,
    documentRules: rules,
  }
}

// Create or edit a draft intake (AC-S2-F18-005-01). Times are entered in Vietnam time.
export function IntakeForm({ intake, send }: { intake?: Intake; send: (draft: IntakeDraft) => Promise<void> }) {
  const [values, setValues] = useState(() => start(intake))
  const [errors, setErrors] = useState<Errors>({})
  const [notice, setNotice] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  const field = (name: keyof Values, label: string) => ({
    label,
    value: values[name],
    error: errors[name],
    onChange: (e: { target: { value: string } }) => setValues((v) => ({ ...v, [name]: e.target.value })),
  })

  const submit = async (event: FormEvent) => {
    event.preventDefault()
    if (busy) return
    const found = check(values)
    setErrors(found)
    setNotice(null)
    if (Object.keys(found).length) return
    setBusy(true)
    try {
      await send(toDraft(values))
    } catch (cause) {
      const err = commandError(cause)
      const known = Object.fromEntries(
        Object.entries(err.fields)
          .map(([f, m]) => [f.replace('documentRules.', ''), m])
          .filter(([f]) => f in values),
      )
      setErrors(known)
      setNotice(err.notice ?? (Object.keys(known).length ? null : pages.common.checkInput))
    } finally {
      setBusy(false)
    }
  }

  return (
    <form noValidate onSubmit={(e) => void submit(e)} className="grid gap-4">
      {notice && <Notice tone="danger">{notice}</Notice>}
      <TextInput {...field('name', t.name)} />
      <p className="text-sm text-muted">{t.draftNote}</p>
      <div className="grid gap-4 sm:grid-cols-2">
        <TextInput type="datetime-local" {...field('opensAt', t.opensAt)} />
        <TextInput type="datetime-local" {...field('closesAt', t.closesAt)} />
        <TextInput type="date" {...field('stayStart', applications.field.stayStart)} />
        <TextInput type="date" {...field('stayEnd', applications.field.stayEnd)} />
        <TextInput type="datetime-local" hint={t.reviewHint} {...field('reviewDeadline', applications.intake.reviewDeadline)} />
        <TextInput type="datetime-local" {...field('allocationClosesAt', applications.intake.allocationClosesAt)} />
      </div>
      <TextArea {...field('eligibilityText', applications.intake.eligibility)} />
      <TextArea hint={t.documentsHint} {...field('DISABILITY', t.documentsFor(applications.category.DISABILITY))} />
      <TextArea hint={t.documentsHint} {...field('FINANCIAL_HARDSHIP', t.documentsFor(applications.category.FINANCIAL_HARDSHIP))} />
      <div className="sm:max-w-xs">
        <SubmitButton busy={busy} busyLabel={applications.mine.saving}>
          {t.save}
        </SubmitButton>
      </div>
    </form>
  )
}
