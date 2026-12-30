import { useParams } from 'react-router'
import { paths } from '../auth/permissions'
import { BackLink, DetailState } from '../housing/shared'
import { useMyAssignment } from './api'
import { OwnAssignment } from './OwnAssignment'

// One own assignment; a missing one and another student's look the same (AC-S2-F24-001-03).
export function MyAssignmentPage() {
  const { assignmentId = '' } = useParams()
  const query = useMyAssignment(assignmentId)
  return (
    <section className="max-w-3xl">
      <BackLink to={paths.myRoom} />
      <div className="mt-3">
        <DetailState query={query}>{() => <OwnAssignment key={assignmentId} assignment={query.data!} heading="h1" />}</DetailState>
      </div>
    </section>
  )
}
