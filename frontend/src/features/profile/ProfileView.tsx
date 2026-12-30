import { useQueryClient } from '@tanstack/react-query'
import { useRef, useState, type FormEvent } from 'react'
import { Link } from 'react-router'
import { ErrorCode, isApiError } from '../../api/errors'
import type { StudentProfile } from '../../api/types'
import { applications, enrollmentLabel, fieldLabel, genderLabel, messageFor, pages } from '../../shared/messages'
import { Field } from '../../shared/ui/Field'
import { Notice, TextInput } from '../../shared/ui/form'
import { paths } from '../auth/permissions'
import { ownProfileKey, submitOwnProfile } from './api'

// Approved profile: everything read-only except the phone (AC-S1-F07-002-01, 002-02).
export function ProfileView({ profile }: { profile: StudentProfile }) {
  const queryClient = useQueryClient()
  const [phone, setPhone] = useState(profile.phone ?? '')
  const [error, setError] = useState<string | null>(null)
  const [notice, setNotice] = useState<{ tone: 'success' | 'danger'; text: string } | null>(null)
  const [busy, setBusy] = useState(false)
  const busyRef = useRef(false)

  const save = async (event: FormEvent) => {
    event.preventDefault()
    if (busyRef.current) return
    const value = phone.trim()
    if (value.length > 20) return setError(pages.common.tooLong(20))
    setError(null)
    setNotice(null)
    busyRef.current = true
    setBusy(true)
    try {
      // Every other field goes back unchanged; only the phone may change after approval.
      const saved = await submitOwnProfile({
        studentId: profile.studentId,
        fullName: profile.fullName,
        phone: value || null,
        faculty: profile.faculty,
        academicProgram: profile.academicProgram,
        enrollmentStatus: profile.enrollmentStatus,
        gender: profile.gender,
      })
      queryClient.setQueryData(ownProfileKey, saved)
      setNotice({ tone: 'success', text: pages.profile.phoneSaved })
    } catch (cause) {
      if (isApiError(cause) && cause.code === ErrorCode.VALIDATION_FAILED) setError(pages.common.tooLong(20))
      else setNotice({ tone: 'danger', text: messageFor(isApiError(cause) ? cause.code : ErrorCode.UNKNOWN) })
    } finally {
      busyRef.current = false
      setBusy(false)
    }
  }

  return (
    <div className="grid gap-4">
      <p className="text-sm text-muted">{pages.profile.approvedNote}</p>
      <dl className="grid grid-cols-1 gap-x-4 gap-y-3 rounded-xl border border-border-strong bg-surface p-5 sm:grid-cols-2 sm:p-6">
        <Field label={fieldLabel.studentId} value={profile.studentId} />
        <Field label={fieldLabel.fullName} value={profile.fullName} />
        <Field label={fieldLabel.email} value={profile.email} />
        <Field label={fieldLabel.faculty} value={profile.faculty} />
        <Field label={fieldLabel.academicProgram} value={profile.academicProgram} />
        <Field label={fieldLabel.enrollmentStatus} value={profile.enrollmentStatus && enrollmentLabel[profile.enrollmentStatus]} />
        <Field label={fieldLabel.gender} value={profile.gender && genderLabel[profile.gender]} />
      </dl>

      <form noValidate onSubmit={(e) => void save(e)} className="grid gap-3 rounded-xl border border-border-strong bg-surface p-5 sm:p-6">
        {notice && <Notice tone={notice.tone}>{notice.text}</Notice>}
        <TextInput label={fieldLabel.phone} name="phone" inputMode="tel" value={phone} error={error} onChange={(e) => setPhone(e.target.value)} />
        <button
          type="submit"
          disabled={busy}
          className="h-10 w-fit rounded-xl bg-primary bg-brand px-4 text-sm font-medium text-primary-foreground transition-[filter] hover:brightness-110 disabled:opacity-60"
        >
          {busy ? pages.profile.saving : pages.profile.savePhone}
        </button>
      </form>

      <div className="flex flex-wrap gap-2">
        <Link to={paths.documents} className="inline-flex h-10 items-center rounded-xl border border-border-strong bg-surface px-4 text-sm font-medium hover:bg-item-hover">
          {applications.documents.title}
        </Link>
        <Link to={paths.correctionRequest} className="inline-flex h-10 items-center rounded-xl border border-border-strong bg-surface px-4 text-sm font-medium hover:bg-item-hover">
          {pages.profile.requestCorrection}
        </Link>
        <Link to={paths.history} className="inline-flex h-10 items-center rounded-xl border border-border-strong bg-surface px-4 text-sm font-medium hover:bg-item-hover">
          {pages.profile.viewHistory}
        </Link>
      </div>
    </div>
  )
}
