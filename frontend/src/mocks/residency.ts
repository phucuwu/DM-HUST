import type { Clearance, ClearanceReviewItem, OwnRoomAssignment, ResidencyEvent, RoomAssignment, RoomLabel, StaffCancellationRequest, StudentLabel } from '../api/types'
import { addQueue, at, day, STUDENTS } from './applications'
import { BUILDING_B5, BUILDING_B6, housingData, ROOM_B5_305, roomB5402 } from './housing'

// Assignments, requests, events and clearances of the mock backend (S2-F24). Mock only.

export type MockRequest = Omit<StaffCancellationRequest, 'room' | 'student' | 'startDate' | 'expectedEndDate'>

interface ResidencyData {
  // The buildings of the signed-in Accommodation Staff.
  staffBuildings: string[]
  // Students who no longer study.
  notStudying: string[]
  heldRooms: string[]
  assignments: RoomAssignment[]
  events: ResidencyEvent[]
  requests: MockRequest[]
  clearances: Clearance[]
  reviewItems: ClearanceReviewItem[]
}

export const residencyData: ResidencyData = {
  staffBuildings: [],
  notStudying: [],
  heldRooms: [],
  assignments: [],
  events: [],
  requests: [],
  clearances: [],
  reviewItems: [],
}

const id = (prefix: string, n: number) => `${prefix}-0000-4000-8000-${String(n).padStart(12, '0')}`

export const STAY_AN = id('b1000001', 1)
export const RESERVED_AN = id('b1000002', 2)
export const LEFT_AN = id('b1000003', 3)
export const RESERVED_THAO = id('b1000004', 4)
export const NO_SHOW = id('b1000005', 5)
export const OVERSTAY = id('b1000006', 6)
export const NOT_STUDYING = id('b1000007', 7)
export const LEFT_CHAU = id('b1000008', 8)
export const REQUEST_PENDING = id('b2000001', 1)
export const REQUEST_REJECTED = id('b2000002', 2)
export const CLEARANCE_FINAL = id('b3000001', 1)
export const CLEARANCE_PENDING = id('b3000002', 2)
export const REVIEW_ITEM = id('b4000001', 1)
export const EVENT_CHECK_IN_AN = id('b5000001', 1)

const STAFF = 'b2e1d3c5-0002-4000-8000-000000000102'

const label = (r: (typeof housingData)['rooms'][number]): RoomLabel => ({ roomId: r.id, buildingId: r.buildingId, buildingCode: r.buildingCode, floor: r.floor, roomNumber: r.roomNumber })
export const roomLabel = (roomId: string) => label(housingData.rooms.find((x) => x.id === roomId)!)

export const studentLabel = (who: (typeof STUDENTS)['AN']): StudentLabel => ({ accountId: who.studentAccountId, studentId: who.studentId, fullName: who.studentName })

type Seed = Partial<RoomAssignment> & Pick<RoomAssignment, 'id' | 'room' | 'student' | 'startDate' | 'expectedEndDate'>

export function assignment(seed: Seed): RoomAssignment {
  return {
    version: 1,
    status: 'ALLOCATED',
    applicationId: null,
    previousAssignmentId: null,
    reservedFrom: seed.startDate,
    reservedUntil: seed.expectedEndDate,
    checkedInAt: null,
    checkedOutAt: null,
    cancelledAt: null,
    endReason: null,
    cancellationKind: null,
    skips: [],
    createdAt: at(-120),
    ...seed,
  }
}

export function event(a: Pick<RoomAssignment, 'id'>, type: ResidencyEvent['type'], effectiveAt: string, seed: Partial<ResidencyEvent> = {}): ResidencyEvent {
  return {
    id: crypto.randomUUID(),
    assignmentId: a.id,
    stayId: type === 'ALLOCATED' || type === 'CANCELLED' ? null : a.id,
    stayRevision: null,
    type,
    effectiveAt,
    recordedAt: effectiveAt,
    actorAccountId: STAFF,
    reason: null,
    targetEventId: null,
    linkedEventId: null,
    oldValues: null,
    newValues: null,
    ...seed,
  }
}

export function request(assignmentId: string, seed: Partial<MockRequest> = {}): MockRequest {
  return {
    id: crypto.randomUUID(),
    assignmentId,
    status: 'PENDING',
    reason: 'Em chuyển ra ở cùng gia đình',
    submittedAt: at(-1),
    withdrawnAt: null,
    decidedAt: null,
    decisionReason: null,
    decidedBy: null,
    ...seed,
  }
}

export function resetResidency() {
  const { AN, CHAU, OTHER, VINH, BAO } = STUDENTS
  const b305 = roomLabel(ROOM_B5_305)
  const b402 = label(roomB5402())
  residencyData.staffBuildings = [BUILDING_B5, BUILDING_B6]
  residencyData.notStudying = [VINH.studentAccountId]
  residencyData.heldRooms = []
  const stay = assignment({ id: STAY_AN, status: 'CHECKED_IN', room: b305, student: studentLabel(AN), startDate: day(-90), expectedEndDate: day(30), checkedInAt: at(-89) })
  const left = assignment({ id: LEFT_AN, status: 'CHECKED_OUT', room: b402, student: studentLabel(AN), startDate: day(-400), expectedEndDate: day(-200), checkedInAt: at(-399), checkedOutAt: at(-201), endReason: 'DEPARTURE', createdAt: at(-420) })
  const gone = assignment({ id: LEFT_CHAU, status: 'CHECKED_OUT', room: b305, student: studentLabel(CHAU), startDate: day(-200), expectedEndDate: day(-20), checkedInAt: at(-199), checkedOutAt: at(-21), endReason: 'DEPARTURE', createdAt: at(-210) })
  const overstay = assignment({ id: OVERSTAY, status: 'CHECKED_IN', room: b402, student: studentLabel(BAO), startDate: day(-300), expectedEndDate: day(-3), checkedInAt: at(-299), createdAt: at(-310) })
  residencyData.assignments = [
    stay,
    assignment({ id: RESERVED_AN, room: b402, student: studentLabel(AN), startDate: day(40), expectedEndDate: day(200), createdAt: at(-10) }),
    left,
    assignment({ id: RESERVED_THAO, room: b305, student: studentLabel(OTHER), startDate: day(-2), expectedEndDate: day(150), createdAt: at(-9) }),
    assignment({ id: NO_SHOW, room: b305, student: studentLabel(CHAU), startDate: day(-190), expectedEndDate: day(-60), createdAt: at(-195) }),
    overstay,
    assignment({ id: NOT_STUDYING, room: b305, student: studentLabel(VINH), startDate: day(-180), expectedEndDate: day(-1), createdAt: at(-181), reservedUntil: day(5) }),
    gone,
  ]
  residencyData.events = [
    ...residencyData.assignments.map((a) => event(a, 'ALLOCATED', a.createdAt)),
    ...[stay, left, gone, overstay].map((a) => event(a, 'CHECKED_IN', a.checkedInAt!, a === stay ? { id: EVENT_CHECK_IN_AN } : {})),
    ...[left, gone].map((a) => event(a, 'CHECKED_OUT', a.checkedOutAt!, { reason: 'Hết kỳ ở' })),
  ]
  residencyData.requests = [
    request(RESERVED_THAO, { id: REQUEST_PENDING }),
    request(RESERVED_AN, { id: REQUEST_REJECTED, status: 'REJECTED', reason: 'Muốn đổi phòng', submittedAt: at(-6), decidedAt: at(-5), decisionReason: 'Hãy xin chuyển phòng sau khi nhận phòng', decidedBy: STAFF }),
  ]
  residencyData.clearances = [
    { id: CLEARANCE_FINAL, stayId: LEFT_AN, status: 'FINAL', openedAt: at(-201), blockingCategories: [], referenceTime: at(-190), finalizedAt: at(-190), room: left.room, student: left.student },
    { id: CLEARANCE_PENDING, stayId: LEFT_CHAU, status: 'PENDING', openedAt: at(-21), blockingCategories: ['POSITIVE_POSTED_BALANCE', 'FINANCE_INCOMPLETE'], referenceTime: at(-1), finalizedAt: null, room: gone.room, student: gone.student },
  ]
  residencyData.reviewItems = [
    { id: REVIEW_ITEM, clearanceId: CLEARANCE_FINAL, stayId: LEFT_AN, raisedAt: at(-2), blockingCategories: ['POSITIVE_POSTED_BALANCE'], resolvedAt: null, resolvedBy: null, note: null, room: left.room, student: left.student },
  ]
}

// The room and the queue that the residency pages need, on top of the data of the other pages.
export function addResidencyDemo() {
  housingData.rooms.push(roomB5402())
  addQueue()
}

const last = (a: RoomAssignment) => a.expectedEndDate ?? '9999-12-31'
export const isLive = (a: RoomAssignment) => a.status === 'ALLOCATED' || a.status === 'CHECKED_IN'
export const overlaps = (a: RoomAssignment, from: string, to: string) => isLive(a) && a.startDate <= to && last(a) >= from

export const pendingRequest = (assignmentId: string) => residencyData.requests.find((r) => r.assignmentId === assignmentId && r.status === 'PENDING')

// What the student gets: no staff identity, reserved period or skipped candidates.
export function toOwnAssignment(a: RoomAssignment): OwnRoomAssignment {
  return {
    id: a.id,
    status: a.status,
    room: a.room,
    startDate: a.startDate,
    expectedEndDate: a.expectedEndDate,
    upcoming: a.status === 'ALLOCATED' && (a.reservedUntil ?? '9999-12-31') >= day(0),
    checkedInAt: a.checkedInAt,
    checkedOutAt: a.checkedOutAt,
    cancelledAt: a.cancelledAt,
    cancellationRequests: residencyData.requests
      .filter((r) => r.assignmentId === a.id)
      .sort((x, y) => y.submittedAt.localeCompare(x.submittedAt))
      .map(({ id: requestId, assignmentId, status, reason, submittedAt, withdrawnAt, decidedAt, decisionReason }) => ({ id: requestId, assignmentId, status, reason, submittedAt, withdrawnAt, decidedAt, decisionReason })),
  }
}

export function toStaffRequest(r: MockRequest): StaffCancellationRequest {
  const a = residencyData.assignments.find((x) => x.id === r.assignmentId)!
  return { ...r, room: a.room, student: a.student, startDate: a.startDate, expectedEndDate: a.expectedEndDate }
}

resetResidency()
