import { useQueryClient } from '@tanstack/react-query'
import { useRef, useState, type FormEvent } from 'react'
import { ErrorCode, isApiError } from '../../api/errors'
import type { EnrollmentStatus, Gender, StudentProfile } from '../../api/types'
import { enrollmentLabel, fieldLabel, genderLabel, messageFor, pages } from '../../shared/messages'
import { SelectField } from '../../shared/ui/fields'
import { Notice, SubmitButton, TextInput } from '../../shared/ui/form'
import { useAuth } from '../auth/useAuth'
import { serverFieldErrors, type FieldErrors } from '../auth/validation'
import { ownProfileKey, submitOwnProfile } from './api'

type Field = 'studentId' | 'fullName' | 'phone' | 'faculty' | 'academicProgram' | 'enrollmentStatus' | 'gender'
type Values = Record<Field, string>

// Limits from identity-api.yaml StudentProfileInput (BQ-22e).
const LIMITS: Partial<Record<Field, number>> = { studentId: 20, fullName: 200, phone: 20, faculty: 200, academicProgram: 200 }
const REQUIRED: Field[] = ['studentId', 'fullName']

function valuesFrom(profile: StudentProfile | null): Values {
  return {
    studentId: profile?.studentId ?? '',
    fullName: profile?.fullName ?? '',
    phone: profile?.phone ?? '',
    faculty: profile?.faculty ?? '',
    academicProgram: profile?.academicProgram ?? '',
    enrollmentStatus: profile?.enrollmentStatus ?? '',
    gender: profile?.gender ?? '',
  }
}

function check(values: Values): FieldErrors<Field> {
  const errors: FieldErrors<Field> = {}
  for (const field of Object.keys(values) as Field[]) {
    const value = values[field].trim()
    if (REQUIRED.includes(field) && !value) errors[field] = pages.common.required
    else if (LIMITS[field] && value.length > LIMITS[field]) errors[field] = pages.common.tooLong(LIMITS[field])
  }
  return errors
}

const orNull = (value: string) => value.trim() || null

// Submit, edit and resubmit before approval (AC-S1-F07-001-01 to 001-04).
export function ProfileForm({ profile }: { profile: StudentProfile | null }) {
  const queryClient = useQueryClient()
  const { reloadMe } = useAuth()
  const [values, setValues] = useState<Values>(() => valuesFrom(profile))
  const [errors, setErrors] = useState<FieldErrors<Field>>({})
  const [notice, setNotice] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)
  const busyRef = useRef(false)

  const set = (field: Field) => (e: { target: { value: string } }) => setValues((v) => ({ ...v, [field]: e.target.value }))

  const submit = async (event: FormEvent) => {
    event.preventDefault()
    if (busyRef.current) return
    const found = check(values)
    setErrors(found)
    setNotice(null)
    if (Object.keys(found).length) return
    busyRef.current = true
    setBusy(true)
    try {
      const saved = await submitOwnProfile({
        studentId: values.studentId.trim(),
        fullName: values.fullName.trim(),
        phone: orNull(values.phone),
        faculty: orNull(values.faculty),
        academicProgram: orNull(values.academicProgram),
        enrollmentStatus: (values.enrollmentStatus || null) as EnrollmentStatus | null,
        gender: (values.gender || null) as Gender | null,
      })
      queryClient.setQueryData(ownProfileKey, saved)
      await reloadMe()
    } catch (cause) {
      if (isApiError(cause) && cause.code === ErrorCode.STUDENT_ID_TAKEN) setErrors({ studentId: pages.profile.studentIdTaken })
      else if (isApiError(cause) && cause.code === ErrorCode.VALIDATION_FAILED) setErrors(serverFieldErrors<Field>(cause.details, {}))
      else if (isApiError(cause) && cause.status === 403) {
        // Approved while the form was open: show the approved view.
        await queryClient.invalidateQueries({ queryKey: ownProfileKey })
        await reloadMe()
      } else setNotice(messageFor(isApiError(cause) ? cause.code : ErrorCode.UNKNOWN))
    } finally {
      busyRef.current = false
      setBusy(false)
    }
  }

  const input = (field: Field, extra: { inputMode?: 'tel' } = {}) => (
    <TextInput
      label={`${fieldLabel[field]}${REQUIRED.includes(field) ? ' *' : ''}`}
      name={field}
      value={values[field]}
      error={errors[field]}
      onChange={set(field)}
      {...extra}
    />
  )

  return (
    <form noValidate onSubmit={(e) => void submit(e)} className="grid gap-4">
      {notice && <Notice tone="danger">{notice}</Notice>}
      <div className="grid gap-4 sm:grid-cols-2">
        {input('studentId')}
        {input('fullName')}
        {input('phone', { inputMode: 'tel' })}
        {input('faculty')}
        {input('academicProgram')}
        <SelectField label={fieldLabel.enrollmentStatus} name="enrollmentStatus" options={enrollmentLabel} value={values.enrollmentStatus} onChange={set('enrollmentStatus')} />
        <SelectField label={fieldLabel.gender} name="gender" options={genderLabel} value={values.gender} onChange={set('gender')} />
      </div>
      <div className="sm:max-w-xs">
        <SubmitButton busy={busy} busyLabel={pages.profile.submitting}>
          {profile ? pages.profile.resubmit : pages.profile.submit}
        </SubmitButton>
      </div>
    </form>
  )
}
