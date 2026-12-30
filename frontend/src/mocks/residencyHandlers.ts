import { http, HttpResponse, type HttpHandler } from 'msw'
import type { AllocationCandidate, Me, ResidencyEvent, RoomAssignment, SkipReason } from '../api/types'
import { applicationData, day, type MockApplication } from './applications'
import { housingData } from './housing'
import { assignment, event, isLive, overlaps, pendingRequest, request as newRequest, residencyData, roomLabel, toOwnAssignment, toStaffRequest } from './residency'
import { currentAccount, mockState } from './state'

// Routes S-1 to S-4 and T-1 to T-19 of specs/014-s2-allocation-residency/contracts. Mock only.
const CSRF = 'mock-csrf-token'

const ok = <T,>(data: T, status = 200) => HttpResponse.json({ success: true, data, message: null }, { status })
const fail = (status: number, code: string, field?: string) =>
  HttpResponse.json({ success: false, data: null, error: { code, message: code, details: field ? [{ field, code: 'INVALID', message: code }] : [] } }, { status })

const me = (): Me | null => (mockState.session && mockState.accessValid ? (currentAccount()?.me ?? null) : null)

function denied(request: Request, student = false) {
  if (request.method !== 'GET' && request.headers.get('X-XSRF-TOKEN') !== CSRF) return fail(403, 'CSRF_INVALID')
  const caller = me()
  if (!caller) return fail(401, 'AUTH_REQUIRED')
  const allowed = student ? caller.classification === 'STUDENT' : caller.roles.includes('ACCOMMODATION_STAFF')
  return allowed ? null : fail(403, 'FORBIDDEN')
}

function page<T>(items: T[], request: Request) {
  const query = new URL(request.url).searchParams
  const p = Number(query.get('page') ?? 0)
  const size = Number(query.get('size') ?? 20)
  return { items: items.slice(p * size, p * size + size), page: p, size, totalElements: items.length, totalPages: Math.ceil(items.length / size) }
}

const now = () => new Date().toISOString()
const inScope = (x: { room: { buildingId: string } }) => residencyData.staffBuildings.includes(x.room.buildingId)
const find = (id: unknown) => residencyData.assignments.find((a) => a.id === id && inScope(a))
const own = (id: unknown) => residencyData.assignments.find((a) => a.id === id && a.student.accountId === me()!.accountId)
const badReason = (reason: unknown, required = true) => {
  const length = [...String(reason ?? '').trim()].length
  return (required && length === 0) || length > 1000
}

async function bodyOf(request: Request) {
  return (await request.json().catch(() => ({}))) as Record<string, string | undefined>
}

const isFuture = (time: string) => Date.parse(time) > Date.now()

function change(a: RoomAssignment, fields: Partial<RoomAssignment>) {
  Object.assign(a, fields, { version: a.version + 1 })
}

const record = (...args: Parameters<typeof event>) => {
  const e = { ...event(...args), recordedAt: now() }
  residencyData.events.push(e)
  return e
}

const isFull = (roomId: string, from: string, to: string) =>
  residencyData.assignments.filter((a) => a.room.roomId === roomId && overlaps(a, from, to)).length >= housingData.rooms.find((r) => r.id === roomId)!.bedCapacity

function skipReason(a: MockApplication, roomId: string): SkipReason | null {
  if (residencyData.notStudying.includes(a.studentAccountId)) return 'NOT_STUDYING'
  if (residencyData.assignments.some((x) => x.student.accountId === a.studentAccountId && overlaps(x, a.stayStart, a.stayEnd))) return 'OVERLAPPING_ASSIGNMENT'
  return isFull(roomId, a.stayStart, a.stayEnd) ? 'NO_CAPACITY_FOR_STAY' : null
}

// Approved, not allocated, allocation still open; score first, then application time.
function queue(roomId: string): AllocationCandidate[] {
  const score = (a: MockApplication) => a.reviews[a.reviews.length - 1]?.score ?? 0
  const closesAt = (a: MockApplication) => applicationData.intakes.find((i) => i.id === a.intakeId)!.allocationClosesAt!
  return applicationData.applications
    .filter((a) => a.status === 'APPROVED' && !a.allocated && Date.parse(closesAt(a)) > Date.now())
    .sort((a, b) => score(b) - score(a) || a.applicationTime.localeCompare(b.applicationTime))
    .map((a, i) => {
      const reason = skipReason(a, roomId)
      return {
        applicationId: a.id,
        applicationRevision: a.revision,
        reference: a.reference,
        position: i + 1,
        score: score(a),
        applicationTime: a.applicationTime,
        stayStart: a.stayStart,
        stayEnd: a.stayEnd,
        preferences: a.preferences,
        allocationClosesAt: closesAt(a),
        student: { accountId: a.studentAccountId, studentId: a.studentId, fullName: a.studentName },
        result: reason ? 'SKIPPED' : 'QUALIFIES',
        skipReason: reason,
      }
    })
}

function roomRefusal(roomId: string | null | undefined) {
  const room = housingData.rooms.find((r) => r.id === roomId)
  if (!room || !residencyData.staffBuildings.includes(room.buildingId)) return fail(404, 'NOT_FOUND')
  if (room.status !== 'AVAILABLE') return fail(409, 'ROOM_NOT_ALLOCATABLE')
  return residencyData.heldRooms.includes(room.id) ? fail(409, 'ALLOCATION_HELD') : null
}

type Command = (a: RoomAssignment, body: Record<string, string | undefined>) => Response

const command = (path: string, run: Command) =>
  http.post(`/api/room-assignments/:id/${path}`, async ({ request, params }) => {
    const refused = denied(request)
    if (refused) return refused
    const a = find(params.id)
    if (!a) return fail(404, 'NOT_FOUND')
    const body = await bodyOf(request)
    if (body.effectiveAt && isFuture(body.effectiveAt)) return fail(409, 'EFFECTIVE_TIME_IN_FUTURE')
    return run(a, body)
  })

const staffList = (path: string, items: (query: URLSearchParams) => unknown[]) =>
  http.get(path, ({ request }) => denied(request) ?? ok(page(items(new URL(request.url).searchParams), request)))

const cancelAssignment = (a: RoomAssignment, kind: 'STAFF' | 'STUDENT_REQUEST', at: string, reason: string | null) => {
  change(a, { status: 'CANCELLED', cancelledAt: at, cancellationKind: kind })
  record(a, 'CANCELLED', at, { reason })
}

const decide = (decision: 'approve' | 'reject') =>
  http.post(`/api/cancellation-requests/:id/${decision}`, async ({ request, params }) => {
    const refused = denied(request)
    if (refused) return refused
    const r = residencyData.requests.find((x) => x.id === params.id && find(x.assignmentId))
    if (!r) return fail(404, 'NOT_FOUND')
    const reason = (await bodyOf(request)).reason?.trim() || null
    if (badReason(reason, false)) return fail(400, 'VALIDATION_FAILED', 'reason')
    if (r.status !== 'PENDING') return fail(409, 'CANCELLATION_REQUEST_STATE_CONFLICT')
    Object.assign(r, { status: decision === 'approve' ? 'APPROVED' : 'REJECTED', decidedAt: now(), decidedBy: me()!.accountId, decisionReason: reason })
    if (decision === 'approve') cancelAssignment(find(r.assignmentId)!, 'STUDENT_REQUEST', now(), reason)
    return ok(toStaffRequest(r))
  })

const CORRECTABLE: ResidencyEvent['type'][] = ['CHECKED_IN', 'TRANSFERRED_OUT', 'TRANSFERRED_IN', 'CONTINUED_OUT', 'CONTINUED_IN', 'CHECKED_OUT']

const eventCommand = (path: string, run: (e: ResidencyEvent, a: RoomAssignment, body: Record<string, string | undefined>) => Response) =>
  http.post(`/api/residency-events/:id/${path}`, async ({ request, params }) => {
    const refused = denied(request)
    if (refused) return refused
    const e = residencyData.events.find((x) => x.id === params.id)
    const a = e && find(e.assignmentId)
    if (!a) return fail(404, 'NOT_FOUND')
    const body = await bodyOf(request)
    return badReason(body.reason) ? fail(400, 'VALIDATION_FAILED', 'reason') : run(e, a, body)
  })

export const residencyHandlers: HttpHandler[] = [
  // Student
  http.get('/api/me/room-assignments', ({ request }) => {
    const refused = denied(request, true)
    if (refused) return refused
    const mine = residencyData.assignments.filter((a) => a.student.accountId === me()!.accountId).sort((a, b) => b.startDate.localeCompare(a.startDate))
    return ok(page(mine.map(toOwnAssignment), request))
  }),
  http.get('/api/me/room-assignments/:id', ({ request, params }) => {
    const refused = denied(request, true)
    if (refused) return refused
    const a = own(params.id)
    return a ? ok(toOwnAssignment(a)) : fail(404, 'NOT_FOUND')
  }),
  http.post('/api/me/room-assignments/:id/cancellation-requests', async ({ request, params }) => {
    const refused = denied(request, true)
    if (refused) return refused
    const a = own(params.id)
    if (!a) return fail(404, 'NOT_FOUND')
    const reason = (await bodyOf(request)).reason
    if (badReason(reason)) return fail(400, 'VALIDATION_FAILED', 'reason')
    if (a.status !== 'ALLOCATED') return fail(409, 'ASSIGNMENT_STATE_CONFLICT')
    if (pendingRequest(a.id)) return fail(409, 'CANCELLATION_REQUEST_PENDING')
    residencyData.requests.push(newRequest(a.id, { reason: reason!.trim(), submittedAt: now() }))
    return ok(toOwnAssignment(a).cancellationRequests[0], 201)
  }),
  http.post('/api/me/cancellation-requests/:id/withdraw', ({ request, params }) => {
    const refused = denied(request, true)
    if (refused) return refused
    const r = residencyData.requests.find((x) => x.id === params.id && own(x.assignmentId))
    if (!r) return fail(404, 'NOT_FOUND')
    if (r.status !== 'PENDING') return fail(409, 'CANCELLATION_REQUEST_STATE_CONFLICT')
    Object.assign(r, { status: 'WITHDRAWN', withdrawnAt: now() })
    return ok(toOwnAssignment(own(r.assignmentId)!).cancellationRequests.find((x) => x.id === r.id))
  }),

  // Allocation
  http.get('/api/allocation-candidates', ({ request }) => {
    const roomId = new URL(request.url).searchParams.get('roomId')
    const refused = denied(request) ?? roomRefusal(roomId)
    if (refused) return refused
    const all = queue(roomId!)
    return ok({ ...page(all, request), room: roomLabel(roomId!), evaluatedAt: now(), firstQualifyingApplicationId: all.find((c) => c.result === 'QUALIFIES')?.applicationId ?? null })
  }),
  http.post('/api/room-assignments', async ({ request }) => {
    const refused = denied(request)
    if (refused) return refused
    const body = (await request.json()) as { roomId: string; applicationId: string; applicationRevision: number }
    const room = roomRefusal(body.roomId)
    if (room) return room
    const a = applicationData.applications.find((x) => x.id === body.applicationId)
    if (!a) return fail(404, 'NOT_FOUND')
    if (a.revision !== body.applicationRevision) return fail(409, 'APPLICATION_REVISION_CHANGED')
    if (a.status !== 'APPROVED') return fail(409, 'APPLICATION_NOT_APPROVED')
    if (a.allocated) return fail(409, 'APPLICATION_ALREADY_ALLOCATED')
    const all = queue(body.roomId)
    const index = all.findIndex((c) => c.applicationId === a.id)
    if (index < 0) return fail(409, 'ALLOCATION_CLOSED')
    if (all.findIndex((c) => c.result === 'QUALIFIES') !== index) return fail(409, 'CANDIDATE_OUT_OF_ORDER')
    a.allocated = true
    const created = assignment({
      id: crypto.randomUUID(),
      room: roomLabel(body.roomId),
      student: all[index].student,
      applicationId: a.id,
      startDate: a.stayStart,
      expectedEndDate: a.stayEnd,
      createdAt: now(),
      skips: all.slice(0, index).map((c) => ({ applicationId: c.applicationId, queuePosition: c.position, reasonCode: c.skipReason! })),
    })
    residencyData.assignments.push(created)
    record(created, 'ALLOCATED', created.createdAt)
    return ok(created, 201)
  }),

  // Assignments
  staffList('/api/room-assignments', (query) => {
    const [field, direction] = (query.get('sort') ?? 'startDate,desc').split(',') as ['startDate' | 'createdAt', string]
    return residencyData.assignments
      .filter(inScope)
      .filter((a) => !query.get('roomId') || a.room.roomId === query.get('roomId'))
      .filter((a) => !query.get('buildingId') || a.room.buildingId === query.get('buildingId'))
      .filter((a) => !query.get('status') || a.status === query.get('status'))
      .filter((a) => !query.get('studentAccountId') || a.student.accountId === query.get('studentAccountId'))
      .sort((a, b) => (direction === 'asc' ? 1 : -1) * a[field].localeCompare(b[field]))
  }),
  http.get('/api/room-assignments/:id', ({ request, params }) => {
    const refused = denied(request)
    if (refused) return refused
    const a = find(params.id)
    if (!a) return fail(404, 'NOT_FOUND')
    return ok({
      assignment: a,
      events: residencyData.events.filter((e) => e.assignmentId === a.id),
      cancellationRequests: residencyData.requests.filter((r) => r.assignmentId === a.id).map(toStaffRequest),
    })
  }),
  command('check-in', (a, body) => {
    if (a.status === 'CHECKED_IN') return ok({ assignment: a, alreadyCompleted: true })
    if (a.status !== 'ALLOCATED') return fail(409, 'ASSIGNMENT_STATE_CONFLICT')
    if (pendingRequest(a.id)) return fail(409, 'CHECK_IN_PENDING_CANCELLATION')
    const time = body.effectiveAt ?? now()
    if (time.slice(0, 10) < a.reservedFrom || (a.reservedUntil && time.slice(0, 10) > a.reservedUntil)) return fail(409, 'ARRIVAL_OUTSIDE_RESERVATION')
    const before = residencyData.assignments.find((x) => x.student.accountId === a.student.accountId && x.status === 'CHECKED_IN')
    if (before) {
      change(before, { status: 'CHECKED_OUT', checkedOutAt: time, endReason: 'CONTINUATION' })
      record(before, 'CONTINUED_OUT', time)
    }
    change(a, { status: 'CHECKED_IN', checkedInAt: time, previousAssignmentId: before?.id ?? a.previousAssignmentId })
    record(a, before ? 'CONTINUED_IN' : 'CHECKED_IN', time)
    return ok({ assignment: a, alreadyCompleted: false })
  }),
  command('checkout', (a, body) => {
    if (a.status !== 'CHECKED_IN') return fail(409, 'ASSIGNMENT_STATE_CONFLICT')
    const time = body.effectiveAt ?? now()
    if (time < a.checkedInAt!) return fail(409, 'EFFECTIVE_TIME_OUT_OF_ORDER')
    if (a.expectedEndDate && time.slice(0, 10) < a.expectedEndDate && !body.reason?.trim()) return fail(409, 'CHECKOUT_REASON_REQUIRED')
    change(a, { status: 'CHECKED_OUT', checkedOutAt: time, endReason: 'DEPARTURE' })
    record(a, 'CHECKED_OUT', time, { reason: body.reason?.trim() || null })
    const clearance = { id: crypto.randomUUID(), stayId: a.id, status: 'PENDING' as const, openedAt: now(), blockingCategories: null, referenceTime: null, finalizedAt: null, room: a.room, student: a.student }
    residencyData.clearances.push(clearance)
    return ok({ assignment: a, clearance: { id: clearance.id, stayId: a.id, status: clearance.status, openedAt: clearance.openedAt } })
  }),
  command('cancel', (a, body) => {
    if (badReason(body.reason)) return fail(400, 'VALIDATION_FAILED', 'reason')
    if (a.status !== 'ALLOCATED') return fail(409, 'ASSIGNMENT_STATE_CONFLICT')
    if (pendingRequest(a.id)) return fail(409, 'CANCELLATION_REQUEST_PENDING')
    cancelAssignment(a, 'STAFF', body.effectiveAt ?? now(), body.reason!.trim())
    return ok(a)
  }),
  command('transfer', (a, body) => {
    if (badReason(body.reason)) return fail(400, 'VALIDATION_FAILED', 'reason')
    if (a.status !== 'CHECKED_IN') return fail(409, 'ASSIGNMENT_STATE_CONFLICT')
    if (body.targetRoomId === a.room.roomId) return fail(409, 'TRANSFER_TARGET_INVALID')
    const room = roomRefusal(body.targetRoomId)
    if (room) return room
    const end = body.revisedExpectedEndDate ?? a.expectedEndDate
    if (end && ((a.expectedEndDate && end > a.expectedEndDate) || end < day(0))) return fail(409, 'REVISED_END_INVALID')
    if (isFull(body.targetRoomId!, day(0), end ?? '9999-12-31')) return fail(409, 'ROOM_CAPACITY_EXCEEDED')
    const time = body.effectiveAt ?? now()
    const reason = body.reason!.trim()
    change(a, { status: 'CHECKED_OUT', checkedOutAt: time, endReason: 'TRANSFER' })
    const created = assignment({ id: crypto.randomUUID(), status: 'CHECKED_IN', room: roomLabel(body.targetRoomId!), student: a.student, applicationId: a.applicationId, previousAssignmentId: a.id, startDate: time.slice(0, 10), expectedEndDate: end, checkedInAt: time, createdAt: now() })
    residencyData.assignments.push(created)
    const out = record(a, 'TRANSFERRED_OUT', time, { reason })
    record(created, 'TRANSFERRED_IN', time, { reason, linkedEventId: out.id })
    return ok({ closed: a, created }, 201)
  }),

  // Cancellation requests, oldest first
  staffList('/api/cancellation-requests', (query) =>
    residencyData.requests
      .filter((r) => find(r.assignmentId) && (!query.get('status') || r.status === query.get('status')))
      .sort((a, b) => a.submittedAt.localeCompare(b.submittedAt))
      .map(toStaffRequest),
  ),
  decide('approve'),
  decide('reject'),

  // Work lists
  staffList('/api/no-show-review', () =>
    residencyData.assignments.filter((a) => inScope(a) && a.status === 'ALLOCATED' && a.reservedUntil && a.reservedUntil < day(0)).sort((a, b) => a.reservedUntil!.localeCompare(b.reservedUntil!)),
  ),
  staffList('/api/overstay-conflicts', () =>
    [...new Set(residencyData.assignments.filter(inScope).map((a) => a.room.roomId))].flatMap((roomId) => {
      const inRoom = residencyData.assignments.filter((a) => a.room.roomId === roomId && isLive(a))
      const overstaying = inRoom.filter((a) => a.status === 'CHECKED_IN' && a.expectedEndDate && a.expectedEndDate < day(0))
      const conflicting = inRoom.filter((a) => a.status === 'ALLOCATED' && (a.reservedUntil ?? '9999') >= day(0))
      return overstaying.length && conflicting.length ? [{ room: inRoom[0].room, overstaying, conflicting }] : []
    }),
  ),
  staffList('/api/enrollment-review', () => residencyData.assignments.filter((a) => inScope(a) && a.status === 'ALLOCATED' && residencyData.notStudying.includes(a.student.accountId))),

  // Corrections
  eventCommand('corrections', (e, a, body) => {
    if (!CORRECTABLE.includes(e.type)) return fail(409, 'RESIDENCY_EVENT_NOT_CORRECTABLE')
    const time = body.correctedEffectiveAt!
    if (isFuture(time)) return fail(409, 'EFFECTIVE_TIME_IN_FUTURE')
    if (Date.parse(time) === Date.parse(e.effectiveAt)) return fail(409, 'CORRECTION_UNCHANGED')
    change(a, e.type === 'CHECKED_OUT' || e.type.endsWith('_OUT') ? { checkedOutAt: time } : { checkedInAt: time })
    return ok(record(a, 'CORRECTED', time, { reason: body.reason!.trim(), targetEventId: e.id, oldValues: { effectiveAt: e.effectiveAt }, newValues: { effectiveAt: time } }), 201)
  }),
  eventCommand('reversal', (e, a, body) => {
    if (!CORRECTABLE.includes(e.type) && e.type !== 'CANCELLED') return fail(409, 'RESIDENCY_EVENT_NOT_CORRECTABLE')
    const later = residencyData.events.some((x) => x.assignmentId === a.id && (CORRECTABLE.includes(x.type) || x.type === 'CANCELLED') && x.effectiveAt > e.effectiveAt && !residencyData.events.some((r) => r.type === 'REVERSED' && r.targetEventId === x.id))
    if (later) return fail(409, 'REVERSAL_BLOCKED_BY_LATER_EVENT')
    const old = a.status
    if (e.type === 'CANCELLED') change(a, { status: 'ALLOCATED', cancelledAt: null, cancellationKind: null })
    else if (e.type === 'CHECKED_IN') change(a, { status: 'ALLOCATED', checkedInAt: null })
    else if (e.type.endsWith('_IN')) change(a, { status: 'REVERSED' })
    else change(a, { status: 'CHECKED_IN', checkedOutAt: null, endReason: null })
    return ok(record(a, 'REVERSED', now(), { reason: body.reason!.trim(), targetEventId: e.id, oldValues: { status: old }, newValues: { status: a.status } }), 201)
  }),

  // Clearances, oldest first
  staffList('/api/clearances', (query) =>
    residencyData.clearances.filter((c) => inScope(c) && (!query.get('status') || c.status === query.get('status'))).sort((a, b) => a.openedAt.localeCompare(b.openedAt)),
  ),
  staffList('/api/clearance-review-items', () => residencyData.reviewItems.filter((i) => inScope(i) && !i.resolvedAt)),
  http.post('/api/clearance-review-items/:id/resolve', async ({ request, params }) => {
    const refused = denied(request)
    if (refused) return refused
    const item = residencyData.reviewItems.find((i) => i.id === params.id && inScope(i))
    if (!item) return fail(404, 'NOT_FOUND')
    const note = (await bodyOf(request)).note?.trim() || null
    if (badReason(note, false)) return fail(400, 'VALIDATION_FAILED', 'note')
    if (item.resolvedAt) return fail(409, 'CLEARANCE_REVIEW_ITEM_RESOLVED')
    Object.assign(item, { resolvedAt: now(), resolvedBy: me()!.accountId, note })
    return ok(item)
  }),
]
