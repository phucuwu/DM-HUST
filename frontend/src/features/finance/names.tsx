import type { StudentProfileView } from '../../api/types'
import { useRoomText } from './queries'

export function RoomName({ id }: { id: string }) {
  return <>{useRoomText(id)}</>
}

export function StudentName({ id, student }: { id: string; student: StudentProfileView | undefined }) {
  return (
    <>
      {student?.fullName ?? id}
      {student?.studentId && <span className="block text-xs tabular-nums text-muted">{student.studentId}</span>}
    </>
  )
}
