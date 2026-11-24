import type { AccountStatus, CorrectionRequest, HistoryEntry, StudentProfile } from '../api/types'
import { accounts } from './fixtures'

// Profile data behind the mock API (S1-F07, S1-F08). Rebuilt by resetProfiles().

interface StudentRecord {
  profile: StudentProfile | null
  accountStatus: AccountStatus
  history: HistoryEntry[]
  requests: CorrectionRequest[]
}

const details: Record<string, Partial<StudentProfile>> = {
  'an.nv213001@sis.hust.edu.vn': { phone: '0912345678', faculty: 'Trường Công nghệ Thông tin và Truyền thông', academicProgram: 'Khoa học Máy tính', enrollmentStatus: 'STUDYING', gender: 'MALE' },
  'chau.lm214502@sis.hust.edu.vn': { phone: '0987654321', faculty: 'Trường Cơ khí', academicProgram: 'Kỹ thuật Cơ điện tử', enrollmentStatus: 'STUDYING', gender: 'FEMALE' },
  'mai.tt225510@sis.hust.edu.vn': { phone: '0934567890', faculty: 'Trường Kinh tế', academicProgram: 'Quản trị Kinh doanh', enrollmentStatus: 'STUDYING', gender: 'FEMALE' },
  'khoa.pd226133@sis.hust.edu.vn': { phone: null, faculty: 'Trường Điện – Điện tử', academicProgram: null, enrollmentStatus: null, gender: 'MALE' },
}

export const students = new Map<string, StudentRecord>()

export function resetProfiles() {
  students.clear()
  for (const { me, home } of accounts) {
    if (me.classification !== 'STUDENT') continue
    const status = me.profileStatus
    const profile: StudentProfile | null =
      status === 'NOT_SUBMITTED' || !home?.profile.studentId
        ? null
        : {
            accountId: me.accountId,
            email: me.email,
            studentId: home.profile.studentId,
            fullName: home.profile.fullName ?? '',
            phone: null,
            faculty: null,
            academicProgram: null,
            enrollmentStatus: null,
            gender: null,
            ...details[me.email],
            status: status as StudentProfile['status'],
            submittedAt: '2026-11-18T08:30:00+07:00',
            rejectionReason: status === 'REJECTED' ? 'Mã sinh viên không khớp với thẻ sinh viên. Hãy kiểm tra lại.' : null,
            version: 1,
          }
    const history: HistoryEntry[] = profile
      ? [
          { occurredAt: '2026-11-18T08:30:00+07:00', event: 'PROFILE_SUBMITTED', actorRole: 'STUDENT', changes: [], reason: null },
          ...(status === 'APPROVED'
            ? [{ occurredAt: '2026-11-19T10:00:00+07:00', event: 'PROFILE_APPROVED' as const, actorRole: 'HOUSING_MANAGER' as const, changes: [], reason: null }]
            : []),
        ]
      : []
    if (me.email === 'chau.lm214502@sis.hust.edu.vn') {
      history.push({
        occurredAt: '2026-11-20T09:15:00+07:00',
        event: 'PROFILE_CORRECTED',
        actorRole: 'SYSTEM_ADMINISTRATOR',
        changes: [{ field: 'academicProgram', oldValue: 'Cơ điện tử', newValue: 'Kỹ thuật Cơ điện tử' }],
        reason: null,
      })
    }
    history.reverse()
    students.set(me.accountId, { profile, accountStatus: 'ACTIVE', history, requests: [] })
  }
  // One open correction request waiting for the System Administrator.
  const chau = [...students.values()].find((s) => s.profile?.email === 'chau.lm214502@sis.hust.edu.vn')!
  chau.requests.push({
    requestId: 'c0ffee00-0001-4000-8000-000000000001',
    status: 'OPEN',
    changes: { fullName: 'Lê Minh Châu Anh' },
    reason: 'Em đã đổi tên trong giấy khai sinh, có quyết định kèm theo.',
    submittedAt: '2026-11-22T14:00:00+07:00',
    decidedAt: null,
    decisionReason: null,
  })
}

resetProfiles()
