import { Link } from 'react-router'
import type { AssignmentStatus, RoomAssignment, StudentLabel } from '../../../api/types'
import { residency } from '../../../shared/messages'
import { StatusBadge } from '../../../shared/ui/fields'
import { paths } from '../../auth/permissions'
import { cell, rowClass } from '../../housing/helpers'
import { Table } from '../../housing/shared'
import { assignmentTone, roomText, stayDates } from '../helpers'

export const linkClass = 'font-medium text-primary hover:underline'

// A student with the ID below; a missing value says that it is unknown (AC-S2-F24-004-04).
export function Student({ student, to }: { student: StudentLabel; to?: string }) {
  const name = student.fullName ?? residency.unknown
  return (
    <>
      {to ? (
        <Link to={to} className={linkClass}>
          {name}
        </Link>
      ) : (
        name
      )}
      <span className="block text-xs tabular-nums text-muted">{student.studentId ?? residency.unknown}</span>
    </>
  )
}

export function AssignmentStatusBadge({ status }: { status: AssignmentStatus }) {
  return <StatusBadge tone={assignmentTone[status]}>{residency.status[status]}</StatusBadge>
}

// Assignments as rows; each opens its own page.
export function AssignmentTable({ items }: { items: RoomAssignment[] }) {
  const f = residency.field
  return (
    <Table head={[f.student, f.room, f.stay, f.status]}>
      {items.map((a) => (
        <tr key={a.id} className={rowClass}>
          <td className={cell}>
            <Student student={a.student} to={paths.assignment(a.id)} />
          </td>
          <td className={cell}>{roomText(a.room)}</td>
          <td className={cell}>{stayDates(a)}</td>
          <td className={cell}>
            <AssignmentStatusBadge status={a.status} />
          </td>
        </tr>
      ))}
    </Table>
  )
}
