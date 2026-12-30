import { useQueryClient } from '@tanstack/react-query'
import { ArrowLeft, Copy, UserRound, UserX } from 'lucide-react'
import { useState, type FormEvent } from 'react'
import { Link, useParams } from 'react-router'
import { ErrorCode, isApiError } from '../../api/errors'
import type { EnrollmentStatus, Gender, ProfileCorrection, StudentProfileView } from '../../api/types'
import { formatDate } from '../../shared/format'
import { accountStatusLabel, actorRoleLabel, enrollmentLabel, fieldLabel, fieldMessage, genderLabel, messageFor, pages, profileStatusLabel, text } from '../../shared/messages'
import { ConfirmDialog, Dialog } from '../../shared/ui/Dialog'
import { ErrorState } from '../../shared/ui/ErrorState'
import { Field } from '../../shared/ui/Field'
import { SelectField, StatusBadge } from '../../shared/ui/fields'
import { Notice, SubmitButton, TextInput } from '../../shared/ui/form'
import { LoadingState } from '../../shared/ui/LoadingState'
import { StatusPage } from '../../shared/ui/StatusPage'
import { paths } from '../auth/permissions'
import { useCurrentUser } from '../auth/useAuth'
import { emailError } from '../auth/validation'
import { correctStudent, resetPassword, setAccountActive, studentKey, useStudent } from './api'
import { PageTitle } from '../../shared/ui/PageTitle'

type Editable = 'fullName' | 'email' | 'faculty' | 'academicProgram' | 'enrollmentStatus' | 'gender'
const EDITABLE: Editable[] = ['fullName', 'email', 'faculty', 'academicProgram', 'enrollmentStatus', 'gender']

// Shows only the fields the response carries; a present null reads "Chưa cập nhật" (AC-S1-F08-002-01).
function display(profile: StudentProfileView, key: keyof StudentProfileView): string | null {
  const value = profile[key]
  if (value === null || value === undefined) return null
  if (key === 'enrollmentStatus') return enrollmentLabel[value as EnrollmentStatus]
  if (key === 'gender') return genderLabel[value as Gender]
  if (key === 'profileStatus') return profileStatusLabel[value as 'PENDING']
  if (key === 'accountStatus') return accountStatusLabel[value as 'ACTIVE']
  if (key === 'reviewedAt') return formatDate(String(value))
  if (key === 'reviewedByRole') return actorRoleLabel[value as 'HOUSING_MANAGER'] ?? String(value)
  return String(value)
}

const SHOWN: (keyof StudentProfileView)[] = [
  'studentId', 'fullName', 'email', 'phone', 'faculty', 'academicProgram', 'enrollmentStatus', 'gender',
  'profileStatus', 'rejectionReason', 'reviewedAt', 'reviewedByRole', 'accountStatus',
]

function CorrectionForm({ profile, onDone }: { profile: StudentProfileView; onDone: (notice: string) => void }) {
  const queryClient = useQueryClient()
  const initial = Object.fromEntries(EDITABLE.map((f) => [f, (profile[f] as string | null | undefined) ?? ''])) as Record<Editable, string>
  const [values, setValues] = useState(initial)
  const [errors, setErrors] = useState<Partial<Record<Editable, string>>>({})
  const [notice, setNotice] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  const submit = async (event: FormEvent) => {
    event.preventDefault()
    if (busy) return
    const found: Partial<Record<Editable, string>> = {}
    if (!values.fullName.trim()) found.fullName = pages.common.required
    else if (values.fullName.trim().length > 200) found.fullName = pages.common.tooLong(200)
    const mail = emailError(values.email)
    if (mail) found.email = mail
    for (const f of ['faculty', 'academicProgram'] as const) if (values[f].trim().length > 200) found[f] = pages.common.tooLong(200)
    setErrors(found)
    setNotice(null)
    if (Object.keys(found).length) return

    // Only changed fields, plus the version (AC-S1-F08-003-01). Never Student ID or phone.
    const body: ProfileCorrection = { version: profile.version ?? 0 }
    for (const f of EDITABLE) {
      const next = values[f].trim()
      if (next !== initial[f]) (body as unknown as Record<string, string | null>)[f] = next || null
    }
    if (Object.keys(body).length === 1) return setNotice(pages.students.noChange)

    setBusy(true)
    try {
      const saved = await correctStudent(profile.accountId, body)
      queryClient.setQueryData(studentKey(profile.accountId), saved)
      onDone(pages.students.saved)
    } catch (cause) {
      const code = isApiError(cause) ? cause.code : ErrorCode.UNKNOWN
      if (code === ErrorCode.EMAIL_ALREADY_USED) setErrors({ email: pages.students.emailUsed })
      else if (code === ErrorCode.PROFILE_VERSION_CONFLICT) {
        await queryClient.invalidateQueries({ queryKey: studentKey(profile.accountId) })
        onDone(pages.students.versionConflict)
      } else if (code === ErrorCode.PROFILE_STATE_CONFLICT) setNotice(pages.students.stateConflict)
      else if (code === ErrorCode.VALIDATION_FAILED && isApiError(cause)) {
        setErrors(Object.fromEntries(cause.details.map((d) => [d.field, fieldMessage(d.code)])))
      } else setNotice(messageFor(code))
    } finally {
      setBusy(false)
    }
  }

  const set = (f: Editable) => (e: { target: { value: string } }) => setValues((v) => ({ ...v, [f]: e.target.value }))

  return (
    <form noValidate onSubmit={(e) => void submit(e)} className="grid gap-4 rounded-xl border border-border-strong bg-surface p-5 sm:p-6">
      {notice && <Notice tone="danger">{notice}</Notice>}
      <div className="grid gap-4 sm:grid-cols-2">
        <TextInput label={fieldLabel.studentId} value={profile.studentId ?? ''} readOnly disabled />
        <TextInput label={fieldLabel.phone} value={profile.phone ?? ''} readOnly disabled />
        <TextInput label={`${fieldLabel.fullName} *`} value={values.fullName} error={errors.fullName} onChange={set('fullName')} />
        <TextInput label={`${fieldLabel.email} *`} type="email" value={values.email} error={errors.email} onChange={set('email')} />
        <TextInput label={fieldLabel.faculty} value={values.faculty} error={errors.faculty} onChange={set('faculty')} />
        <TextInput label={fieldLabel.academicProgram} value={values.academicProgram} error={errors.academicProgram} onChange={set('academicProgram')} />
        <SelectField label={fieldLabel.enrollmentStatus} options={enrollmentLabel} value={values.enrollmentStatus} onChange={set('enrollmentStatus')} />
        <SelectField label={fieldLabel.gender} options={genderLabel} value={values.gender} onChange={set('gender')} />
      </div>
      <div className="sm:max-w-xs">
        <SubmitButton busy={busy} busyLabel={pages.students.saving}>
          {pages.students.save}
        </SubmitButton>
      </div>
    </form>
  )
}

type Action = 'archive' | 'reactivate' | 'reset' | null

// AC-S1-F08-003 to 005. Every action is System Administrator only.
export function StudentPage() {
  const { accountId = '' } = useParams()
  const user = useCurrentUser()
  const queryClient = useQueryClient()
  const student = useStudent(accountId)
  const isAdmin = user.roles.includes('SYSTEM_ADMINISTRATOR')
  const [editing, setEditing] = useState(false)
  const [notice, setNotice] = useState<{ tone: 'success' | 'danger' | 'info'; text: string } | null>(null)
  const [action, setAction] = useState<Action>(null)
  const [busy, setBusy] = useState(false)
  // The temporary password lives only here and is dropped when the dialog closes (AC-S1-F08-005-01).
  const [tempPassword, setTempPassword] = useState<string | null>(null)
  const [copied, setCopied] = useState(false)

  if (student.isPending) return <LoadingState />
  if (student.isError) {
    if (isApiError(student.error) && student.error.status === 404) {
      return <StatusPage icon={UserX} title={pages.students.notFound} detail={pages.students.notFoundDetail} />
    }
    return <ErrorState title={pages.common.loadFailed} detail={text.checkNetwork} onRetry={() => void student.refetch()} />
  }
  const profile = student.data
  const ownAccount = profile.accountId === user.accountId

  const run = async () => {
    if (!action || busy) return
    setBusy(true)
    try {
      if (action === 'reset') {
        const { temporaryPassword } = await resetPassword(profile.accountId)
        setTempPassword(temporaryPassword)
      } else {
        const result = await setAccountActive(profile.accountId, action === 'reactivate')
        queryClient.setQueryData<StudentProfileView>(studentKey(profile.accountId), (old) => (old ? { ...old, accountStatus: result.accountStatus } : old))
        await queryClient.invalidateQueries({ queryKey: ['students'], exact: false, refetchType: 'none' })
        setNotice({
          tone: result.changed ? 'success' : 'info',
          text:
            action === 'archive'
              ? result.changed ? pages.students.archived : pages.students.alreadyArchived
              : result.changed ? pages.students.reactivated : pages.students.alreadyActive,
        })
      }
    } catch (cause) {
      const code = isApiError(cause) ? cause.code : ErrorCode.UNKNOWN
      setNotice({ tone: 'danger', text: action === 'reset' && code === ErrorCode.FORBIDDEN ? pages.students.resetOwn : messageFor(code) })
    } finally {
      setBusy(false)
      setAction(null)
    }
  }

  const closePassword = () => {
    setTempPassword(null)
    setCopied(false)
  }

  const button = 'h-10 rounded-xl border border-border-strong bg-surface px-4 text-sm font-medium hover:bg-item-hover'

  return (
    <section className="max-w-3xl">
      <Link to={paths.students} className="inline-flex items-center gap-1 text-sm text-muted hover:text-foreground">
        <ArrowLeft className="size-4" aria-hidden />
        {pages.students.back}
      </Link>
      <div className="mt-3 flex flex-wrap items-center gap-3">
        <PageTitle icon={UserRound} kind="students" className="break-words">{profile.fullName ?? profile.studentId}</PageTitle>
        {profile.accountStatus && (
          <StatusBadge tone={profile.accountStatus === 'ACTIVE' ? 'success' : 'muted'}>{accountStatusLabel[profile.accountStatus]}</StatusBadge>
        )}
      </div>

      <div className="mt-5 grid gap-4">
        {notice && <Notice tone={notice.tone}>{notice.text}</Notice>}

        {editing ? (
          <CorrectionForm
            profile={profile}
            onDone={(message) => {
              setEditing(false)
              setNotice({ tone: message === pages.students.saved ? 'success' : 'danger', text: message })
            }}
          />
        ) : (
          <dl className="grid grid-cols-1 gap-x-4 gap-y-3 rounded-xl border border-border-strong bg-surface p-5 sm:grid-cols-2 sm:p-6">
            {SHOWN.filter((key) => key in profile).map((key) => (
              <Field key={key} label={fieldLabel[key]} value={display(profile, key)} />
            ))}
          </dl>
        )}

        {isAdmin && (
          <div className="flex flex-wrap gap-2">
            {profile.profileStatus === 'APPROVED' && !editing && (
              <button type="button" className={button} onClick={() => setEditing(true)}>
                {pages.students.edit}
              </button>
            )}
            {editing && (
              <button type="button" className={button} onClick={() => setEditing(false)}>
                {pages.common.cancel}
              </button>
            )}
            {profile.accountStatus === 'ACTIVE' ? (
              <button type="button" className={`${button} text-danger`} onClick={() => setAction('archive')}>
                {pages.students.archive}
              </button>
            ) : (
              <button type="button" className={button} onClick={() => setAction('reactivate')}>
                {pages.students.reactivate}
              </button>
            )}
            {!ownAccount && (
              <button type="button" className={button} onClick={() => setAction('reset')}>
                {pages.students.resetPassword}
              </button>
            )}
          </div>
        )}
      </div>

      {action && (
        <ConfirmDialog
          title={action === 'archive' ? pages.students.archiveTitle : action === 'reactivate' ? pages.students.reactivateTitle : pages.students.resetTitle}
          detail={action === 'archive' ? pages.students.archiveDetail : action === 'reactivate' ? pages.students.reactivateDetail : pages.students.resetDetail}
          confirmLabel={action === 'archive' ? pages.students.archive : action === 'reactivate' ? pages.students.reactivate : pages.students.resetPassword}
          danger={action === 'archive'}
          busy={busy}
          onConfirm={() => void run()}
          onClose={() => setAction(null)}
        />
      )}

      {tempPassword && (
        <Dialog
          title={pages.students.tempPasswordTitle}
          onClose={closePassword}
          footer={
            <button type="button" onClick={closePassword} className="h-10 rounded-xl bg-primary bg-brand px-4 text-sm font-medium text-primary-foreground transition-[filter] hover:brightness-110">
              {pages.common.close}
            </button>
          }
        >
          <p>{pages.students.tempPasswordNote}</p>
          <div className="mt-3 flex items-center gap-2 rounded-xl bg-background p-3">
            <code className="flex-1 break-all font-mono text-base text-foreground">{tempPassword}</code>
            <button
              type="button"
              onClick={() => {
                void navigator.clipboard?.writeText(tempPassword)
                setCopied(true)
              }}
              className="inline-flex h-9 items-center gap-1.5 rounded-lg border border-border-strong bg-surface px-3 text-sm font-medium text-foreground hover:bg-item-hover"
            >
              <Copy className="size-4" aria-hidden />
              {copied ? pages.students.copied : pages.students.copy}
            </button>
          </div>
        </Dialog>
      )}
    </section>
  )
}
