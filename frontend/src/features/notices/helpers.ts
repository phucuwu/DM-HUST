import { ErrorCode, isApiError } from '../../api/errors'
import type { NoticeTarget, NoticeTeam, Role } from '../../api/types'
import { messageFor, notices, pages, text } from '../../shared/messages'
import { paths } from '../auth/permissions'

export const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i

// The page of a notice's record, or null when the record has no page.
export function noticeTarget({ recordType, recordRef }: NoticeTarget): string | null {
  const ref = encodeURIComponent(recordRef)
  switch (recordType) {
    case 'APPLICATION':
      return paths.myApplication(ref)
    case 'APPEAL':
      return paths.myApplications
    case 'ROOM_ASSIGNMENT':
      return paths.myAssignment(ref)
    case 'CANCELLATION_REQUEST':
    case 'RESIDENCY_EVENT':
      return paths.myRoom
    case 'INVOICE':
      // The issue notice names the invoice id; a reminder names its reference, so it opens the list.
      return UUID.test(recordRef) ? paths.myInvoice(ref) : paths.myInvoices
    default:
      return null
  }
}

const named = (names: Record<string, string>, code: string, otherwise: string) => (code in names ? names[code] : otherwise)

export const kindText = (kind: string) => named(notices.kind, kind, notices.unknownKind)
export const recordTypeText = (type: string) => named(notices.recordType, type, type)

const codeOf = (error: unknown) => (isApiError(error) ? error.code : ErrorCode.UNKNOWN)

export const refusalText = (error: unknown) => (codeOf(error) === ErrorCode.VALIDATION_FAILED ? pages.common.checkInput : messageFor(codeOf(error)))

// Under "could not load": what went wrong.
export const loadProblem = (error: unknown) => (codeOf(error) === ErrorCode.NETWORK_ERROR ? text.checkNetwork : refusalText(error))

// The teams whose records the signed-in staff may see.
export const teamsOf = (roles: Role[]): NoticeTeam[] => [
  ...(roles.includes('ACCOMMODATION_STAFF') ? (['ACCOMMODATION'] as const) : []),
  ...(roles.includes('FINANCE_STAFF') ? (['FINANCE'] as const) : []),
]
