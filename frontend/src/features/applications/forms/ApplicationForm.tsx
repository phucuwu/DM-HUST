import { useState, type FormEvent } from 'react'
import { Link } from 'react-router'
import type { ApplicationInput, PublishedIntake } from '../../../api/types'
import { applications, localize, pages } from '../../../shared/messages'
import { Notice, SubmitButton, TextArea, TextInput } from '../../../shared/ui/form'
import { paths } from '../../auth/permissions'
import { commandError } from '../helpers'

const FIELDS = ['stayStart', 'stayEnd', 'preferences', 'declarationAccepted'] as const
type Errors = Partial<Record<(typeof FIELDS)[number], string>>

interface Props {
  initial: ApplicationInput
  documentRules?: PublishedIntake['documentRules']
  bounds?: { min: string; max: string }
  submitLabel: string
  busyLabel: string
  // The declaration is asked once, on submission (http-api.md, EditApplicationRequest).
  askDeclaration: boolean
  send: (input: ApplicationInput) => Promise<void>
}

// Stay, preferences and priority claims of an application (AC-S2-F18-001-02 to 001-04).
export function ApplicationForm({ initial, documentRules, bounds, submitLabel, busyLabel, askDeclaration, send }: Props) {
  const [values, setValues] = useState({
    stayStart: initial.stayStart,
    stayEnd: initial.stayEnd,
    preferences: initial.preferences ?? '',
    claimsDisability: initial.claimsDisability,
    claimsHardship: initial.claimsHardship,
  })
  const [declared, setDeclared] = useState(false)
  const [errors, setErrors] = useState<Errors>({})
  const [notice, setNotice] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  const set = (patch: Partial<typeof values>) => setValues((v) => ({ ...v, ...patch }))

  const submit = async (event: FormEvent) => {
    event.preventDefault()
    if (busy) return
    const preferences = values.preferences.trim()
    const found: Errors = {}
    if (!values.stayStart) found.stayStart = pages.common.required
    if (!values.stayEnd) found.stayEnd = pages.common.required
    else if (values.stayStart && values.stayStart > values.stayEnd) found.stayEnd = applications.form.dateOrder
    if (preferences.length > 500) found.preferences = pages.common.tooLong(500)
    if (askDeclaration && !declared) found.declarationAccepted = applications.form.declarationRequired
    setErrors(found)
    setNotice(null)
    if (Object.keys(found).length) return

    setBusy(true)
    try {
      await send({ ...values, preferences: preferences || null })
    } catch (cause) {
      const err = commandError(cause)
      const known = Object.fromEntries(Object.entries(err.fields).filter(([f]) => (FIELDS as readonly string[]).includes(f)))
      setErrors(known)
      setNotice(err.notice ?? (Object.keys(known).length ? null : pages.common.checkInput))
    } finally {
      setBusy(false)
    }
  }

  const claims = [
    { key: 'claimsDisability', label: applications.form.claimsDisability, documents: documentRules?.DISABILITY },
    { key: 'claimsHardship', label: applications.form.claimsHardship, documents: documentRules?.FINANCIAL_HARDSHIP },
  ] as const

  return (
    <form noValidate onSubmit={(e) => void submit(e)} className="grid gap-4">
      {notice && <Notice tone="danger">{notice}</Notice>}
      <div className="grid gap-4 sm:grid-cols-2">
        <TextInput type="date" label={applications.field.stayStart} value={values.stayStart} error={errors.stayStart} {...bounds} onChange={(e) => set({ stayStart: e.target.value })} />
        <TextInput type="date" label={applications.field.stayEnd} value={values.stayEnd} error={errors.stayEnd} {...bounds} onChange={(e) => set({ stayEnd: e.target.value })} />
      </div>
      <TextArea
        label={applications.field.preferences}
        hint={applications.form.preferencesHint}
        value={values.preferences}
        error={errors.preferences}
        onChange={(e) => set({ preferences: e.target.value })}
      />
      <fieldset>
        <legend className="text-sm font-medium">{applications.form.claimsLegend}</legend>
        <div className="mt-2 grid gap-3">
          {claims.map(({ key, label, documents }) => (
            <div key={key}>
              <label className="flex items-center gap-2 text-sm">
                <input type="checkbox" checked={values[key]} onChange={(e) => set({ [key]: e.target.checked })} className="size-4 accent-primary" />
                {label}
              </label>
              {values[key] && !!documents?.length && (
                <p className="ml-6 mt-1 text-xs text-muted">
                  {applications.form.needs} {documents.join('; ')}
                </p>
              )}
              {values[key] && (
                <Link to={paths.documents} target="_blank" className="ml-6 mt-1 inline-block text-xs font-medium text-primary hover:underline">
                  {applications.form.openDocuments}
                </Link>
              )}
            </div>
          ))}
        </div>
      </fieldset>
      {askDeclaration && (
        <div>
          <label className="flex items-start gap-2 text-sm">
            <input
              type="checkbox"
              checked={declared}
              aria-invalid={errors.declarationAccepted ? true : undefined}
              onChange={(e) => setDeclared(e.target.checked)}
              className="mt-0.5 size-4 accent-primary"
            />
            {applications.form.declaration}
          </label>
          {errors.declarationAccepted && <p className="mt-1.5 text-xs text-danger">{localize(errors.declarationAccepted)}</p>}
        </div>
      )}
      <div className="sm:max-w-xs">
        <SubmitButton busy={busy} busyLabel={busyLabel}>
          {submitLabel}
        </SubmitButton>
      </div>
    </form>
  )
}
