import type { RoomAssignment } from '../../../api/types'

// What every dialog of the assignment page gets.
export interface AssignmentDialogProps<T> {
  assignment: RoomAssignment
  onDone: (result: T) => void
  onRefused: (code: string) => void
  onClose: () => void
}
