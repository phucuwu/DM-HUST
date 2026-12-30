import { Link } from 'react-router'
import { ErrorCode } from '../../api/errors'
import { residency } from '../../shared/messages'
import { Notice } from '../../shared/ui/form'
import { paths } from '../auth/permissions'
import { refusalText } from './helpers'

export type FeedbackState = { text: string; link?: { to: string; label: string } } | { refused: string } | null

const PENDING: string[] = [ErrorCode.CHECK_IN_PENDING_CANCELLATION, ErrorCode.CANCELLATION_REQUEST_PENDING]
const linkClass = 'mt-1 block font-medium underline'

// What the last command did. For staff, a refusal over a pending request links to the requests.
export function Feedback({ state, staff = false }: { state: FeedbackState; staff?: boolean }) {
  if (!state) return null
  if ('refused' in state) {
    return (
      <Notice tone="danger">
        {refusalText(state.refused)}
        {staff && PENDING.includes(state.refused) && (
          <Link to={paths.cancellationRequests} className={linkClass}>
            {residency.seeRequest}
          </Link>
        )}
      </Notice>
    )
  }
  return (
    <Notice tone="success">
      {state.text}
      {state.link && (
        <Link to={state.link.to} className={linkClass}>
          {state.link.label}
        </Link>
      )}
    </Notice>
  )
}
