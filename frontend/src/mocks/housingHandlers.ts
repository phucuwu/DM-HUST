import { http, HttpResponse, type HttpHandler } from 'msw'
import type { RentChanges, Role, RoomTypeChanges } from '../api/types'
import { housingData } from './housing'
import { currentAccount, mockState } from './state'

// Directory reads and housing mutations of housing-api.md (S1-F09). Mock only.
const CSRF = 'mock-csrf-token'

const ok = <T,>(data: T, status = 200, message: string | null = null) =>
  HttpResponse.json({ success: true, data, message }, { status })
const fail = (status: number, code: string, details: unknown[] = []) =>
  HttpResponse.json({ success: false, data: null, error: { code, message: code, details } }, { status })

const roles = (): Role[] | null => (mockState.session && mockState.accessValid ? currentAccount()?.me.roles ?? null : null)
const has = (r: Role[], ...want: Role[]) => want.some((w) => r.includes(w))
const DIRECTORY: Role[] = ['HOUSING_MANAGER', 'ACCOMMODATION_STAFF', 'FINANCE_STAFF', 'MAINTENANCE_STAFF']
const TYPE_READ: Role[] = ['HOUSING_MANAGER', 'ACCOMMODATION_STAFF', 'FINANCE_STAFF']
const RENT_READ: Role[] = TYPE_READ

function page<T>(items: T[], url: URL) {
  const p = Number(url.searchParams.get('page') ?? 0)
  const size = Number(url.searchParams.get('size') ?? 20)
  const sorted = [...items].sort((a, b) => String((a as { id: string }).id).localeCompare(String((b as { id: string }).id)))
  if (url.searchParams.get('sort') === 'id,desc') sorted.reverse()
  return { items: sorted.slice(p * size, p * size + size), page: p, size, totalElements: items.length, totalPages: Math.ceil(items.length / size) }
}

// monthlyRent is omitted without CURRENT_RENT_READ; rentEffectiveFrom is then null.
function withRent<T extends { monthlyRent: number }>(r: Role[], item: T) {
  if (has(r, ...RENT_READ)) return item
  const copy: Record<string, unknown> = { ...item }
  delete copy.monthlyRent
  if ('rentEffectiveFrom' in copy) copy.rentEffectiveFrom = null
  return copy
}

function publicBuilding(b: (typeof housingData.buildings)[number]) {
  const copy: Record<string, unknown> = { ...b }
  delete copy.deleted
  delete copy.everHadRoom
  return copy
}

async function guardWrite(request: Request) {
  if (request.headers.get('X-XSRF-TOKEN') !== CSRF) return fail(403, 'CSRF_INVALID')
  const r = roles()
  if (!r) return fail(401, 'AUTH_REQUIRED')
  if (!r.includes('HOUSING_MANAGER')) return fail(403, 'FORBIDDEN')
  return null
}

const liveBuildings = () => housingData.buildings.filter((b) => !b.deleted)
const findBuilding = (id: string) => liveBuildings().find((b) => b.id === id)
const findType = (id: string) => housingData.roomTypes.find((t) => t.id === id)
const findRoom = (id: string) => housingData.rooms.find((r) => r.id === id)

const guardManager = () => {
  const r = roles()
  if (!r) return fail(401, 'AUTH_REQUIRED')
  return r.includes('HOUSING_MANAGER') ? null : fail(403, 'FORBIDDEN')
}

// The date and the reservations every scheduled change of the mock uses.
const NEXT_MONTH = '2027-01-01'
const RESERVED_BEDS = 3

function rentChanges(t: (typeof housingData.roomTypes)[number]): RentChanges {
  const pending = housingData.pendingRents[t.id]
  const entries: RentChanges['entries'] = [{ monthlyRent: t.monthlyRent, effectiveFrom: t.rentEffectiveFrom ?? '2026-09-01', status: 'CURRENT' }]
  if (pending) entries.push({ monthlyRent: pending, effectiveFrom: NEXT_MONTH, status: 'PENDING' })
  return { entries, nextEffectiveFrom: pending ? null : NEXT_MONTH, latestBilledMonth: null }
}

function typeChanges(x: (typeof housingData.rooms)[number]): RoomTypeChanges {
  const pending = findType(housingData.pendingTypes[x.id] ?? '')
  const entries: RoomTypeChanges['entries'] = [
    { roomTypeId: x.roomTypeId, roomTypeName: x.roomTypeName, capacityVersion: x.capacityVersion, bedCapacity: x.bedCapacity, effectiveFrom: '2026-09-01', status: 'CURRENT' },
  ]
  if (pending) entries.push({ roomTypeId: pending.id, roomTypeName: pending.name, capacityVersion: pending.capacityVersion, bedCapacity: pending.bedCapacity, effectiveFrom: NEXT_MONTH, status: 'PENDING' })
  return { entries, nextEffectiveFrom: pending ? null : NEXT_MONTH, latestBilledMonth: null, reservedBeds: pending ? null : RESERVED_BEDS }
}

export const housingHandlers: HttpHandler[] = [
  // Directory reads
  http.get('/api/buildings', ({ request }) => {
    const r = roles()
    if (!r) return fail(401, 'AUTH_REQUIRED')
    if (!has(r, ...DIRECTORY)) return fail(403, 'FORBIDDEN')
    const url = new URL(request.url)
    const status = url.searchParams.get('status')
    return ok(page(liveBuildings().filter((b) => !status || b.status === status).map(publicBuilding), url))
  }),
  http.get('/api/buildings/:id', ({ params }) => {
    const r = roles()
    if (!r) return fail(401, 'AUTH_REQUIRED')
    if (!has(r, ...DIRECTORY)) return fail(403, 'FORBIDDEN')
    const b = findBuilding(String(params.id))
    return b ? ok(publicBuilding(b)) : fail(404, 'NOT_FOUND')
  }),
  http.get('/api/room-types', ({ request }) => {
    const r = roles()
    if (!r) return fail(401, 'AUTH_REQUIRED')
    if (!has(r, ...TYPE_READ)) return fail(403, 'FORBIDDEN')
    const url = new URL(request.url)
    const status = url.searchParams.get('status')
    return ok(page(housingData.roomTypes.filter((t) => !status || t.status === status).map((t) => withRent(r, t)), url))
  }),
  http.get('/api/room-types/:id', ({ params }) => {
    const r = roles()
    if (!r) return fail(401, 'AUTH_REQUIRED')
    if (!has(r, ...TYPE_READ)) return fail(403, 'FORBIDDEN')
    const t = findType(String(params.id))
    return t ? ok(withRent(r, t)) : fail(404, 'NOT_FOUND')
  }),
  http.get('/api/rooms', ({ request }) => {
    const r = roles()
    if (!r) return fail(401, 'AUTH_REQUIRED')
    if (!has(r, ...DIRECTORY)) return fail(403, 'FORBIDDEN')
    const url = new URL(request.url)
    const q = url.searchParams
    const list = housingData.rooms
      .filter((x) => !q.get('buildingId') || x.buildingId === q.get('buildingId'))
      .filter((x) => !q.get('floor') || x.floor === q.get('floor'))
      .filter((x) => !q.get('status') || x.status === q.get('status'))
    return ok(page(list.map((x) => withRent(r, x)), url))
  }),
  http.get('/api/rooms/:id', ({ params }) => {
    const r = roles()
    if (!r) return fail(401, 'AUTH_REQUIRED')
    if (!has(r, ...DIRECTORY)) return fail(403, 'FORBIDDEN')
    const x = findRoom(String(params.id))
    return x ? ok(withRent(r, x)) : fail(404, 'NOT_FOUND')
  }),

  // Buildings
  http.post('/api/buildings', async ({ request }) => {
    const denied = await guardWrite(request)
    if (denied) return denied
    const body = (await request.json()) as { code: string; address: string; floorCount: number }
    if (liveBuildings().some((b) => b.code.toLowerCase() === body.code.trim().toLowerCase())) return fail(409, 'BUILDING_CODE_TAKEN')
    const created = { id: crypto.randomUUID(), code: body.code.trim(), address: body.address.trim(), floorCount: body.floorCount, status: 'ACTIVE' as const, version: 1, everHadRoom: false }
    housingData.buildings.push(created)
    return ok(publicBuilding(created), 201)
  }),
  http.patch('/api/buildings/:id', async ({ request, params }) => {
    const denied = await guardWrite(request)
    if (denied) return denied
    const b = findBuilding(String(params.id))
    if (!b) return fail(404, 'NOT_FOUND')
    const body = (await request.json()) as { version: number; code?: string; address?: string; floorCount?: number }
    if (body.version !== b.version) return fail(409, 'VERSION_CONFLICT')
    if (body.code && liveBuildings().some((o) => o.id !== b.id && o.code.toLowerCase() === body.code!.toLowerCase())) return fail(409, 'BUILDING_CODE_TAKEN')
    const highest = Math.max(0, ...housingData.rooms.filter((x) => x.buildingId === b.id).map((x) => Number(x.floor)))
    if (body.floorCount !== undefined && body.floorCount < highest) return fail(409, 'FLOOR_COUNT_BELOW_USED_FLOOR')
    const before = JSON.stringify([b.code, b.address, b.floorCount])
    Object.assign(b, { code: body.code ?? b.code, address: body.address ?? b.address, floorCount: body.floorCount ?? b.floorCount })
    if (before === JSON.stringify([b.code, b.address, b.floorCount])) return ok(publicBuilding(b), 200, 'No change')
    b.version += 1
    return ok(publicBuilding(b))
  }),
  ...(['deactivate', 'reactivate'] as const).map((action) =>
    http.post(`/api/buildings/:id/${action}`, async ({ request, params }) => {
      const denied = await guardWrite(request)
      if (denied) return denied
      const b = findBuilding(String(params.id))
      if (!b) return fail(404, 'NOT_FOUND')
      if (action === 'deactivate' && housingData.rooms.some((x) => x.buildingId === b.id && x.status !== 'INACTIVE')) return fail(409, 'BUILDING_HAS_ACTIVE_ROOMS')
      b.status = action === 'deactivate' ? 'INACTIVE' : 'ACTIVE'
      b.version += 1
      return ok(publicBuilding(b))
    }),
  ),
  http.delete('/api/buildings/:id', async ({ request, params }) => {
    const denied = await guardWrite(request)
    if (denied) return denied
    const b = findBuilding(String(params.id))
    if (!b) return fail(404, 'NOT_FOUND')
    if (b.everHadRoom) return fail(409, 'BUILDING_HAS_ROOMS')
    b.deleted = true
    return new HttpResponse(null, { status: 204 })
  }),

  // Room types
  http.post('/api/room-types', async ({ request }) => {
    const denied = await guardWrite(request)
    if (denied) return denied
    const body = (await request.json()) as { name: string; description?: string | null; bedCapacity: number; monthlyRent: number }
    if (housingData.roomTypes.some((t) => t.name.toLowerCase() === body.name.trim().toLowerCase())) return fail(409, 'ROOM_TYPE_NAME_TAKEN')
    const created = { id: crypto.randomUUID(), name: body.name.trim(), description: body.description ?? null, status: 'ACTIVE' as const, capacityVersion: 1, bedCapacity: body.bedCapacity, monthlyRent: body.monthlyRent, rentEffectiveFrom: '2026-11-25', version: 1 }
    housingData.roomTypes.push(created)
    return ok(created, 201)
  }),
  http.patch('/api/room-types/:id', async ({ request, params }) => {
    const denied = await guardWrite(request)
    if (denied) return denied
    const t = findType(String(params.id))
    if (!t) return fail(404, 'NOT_FOUND')
    const body = (await request.json()) as Record<string, unknown> & { version: number }
    if ('bedCapacity' in body || 'monthlyRent' in body) return fail(400, 'VALIDATION_FAILED', [{ field: 'bedCapacity' in body ? 'bedCapacity' : 'monthlyRent', code: 'FIELD_NOT_EDITABLE', message: 'x' }])
    if (body.version !== t.version) return fail(409, 'VERSION_CONFLICT')
    const name = body.name as string | undefined
    if (name && housingData.roomTypes.some((o) => o.id !== t.id && o.name.toLowerCase() === name.toLowerCase())) return fail(409, 'ROOM_TYPE_NAME_TAKEN')
    if (name !== undefined) t.name = name
    if ('description' in body) t.description = (body.description as string | null) ?? null
    t.version += 1
    return ok(t)
  }),
  http.post('/api/room-types/:id/capacity-versions', async ({ request, params }) => {
    const denied = await guardWrite(request)
    if (denied) return denied
    const t = findType(String(params.id))
    if (!t) return fail(404, 'NOT_FOUND')
    const body = (await request.json()) as { bedCapacity: number }
    if (body.bedCapacity === t.bedCapacity) return ok(t, 200, 'No change')
    if (housingData.rooms.some((x) => x.roomTypeId === t.id)) return fail(409, 'ROOM_TYPE_IN_USE')
    t.bedCapacity = body.bedCapacity
    t.capacityVersion += 1
    return ok(t, 201)
  }),
  ...(['deactivate', 'reactivate'] as const).map((action) =>
    http.post(`/api/room-types/:id/${action}`, async ({ request, params }) => {
      const denied = await guardWrite(request)
      if (denied) return denied
      const t = findType(String(params.id))
      if (!t) return fail(404, 'NOT_FOUND')
      t.status = action === 'deactivate' ? 'INACTIVE' : 'ACTIVE'
      t.version += 1
      return ok(t)
    }),
  ),

  // Scheduled changes (scheduled-changes.md)
  http.get('/api/room-types/:id/rent-changes', ({ params }) => {
    const denied = guardManager()
    if (denied) return denied
    const t = findType(String(params.id))
    return t ? ok(rentChanges(t)) : fail(404, 'NOT_FOUND')
  }),
  http.post('/api/room-types/:id/rent-changes', async ({ request, params }) => {
    const denied = await guardWrite(request)
    if (denied) return denied
    const t = findType(String(params.id))
    if (!t) return fail(404, 'NOT_FOUND')
    const body = (await request.json()) as { monthlyRent: number; effectiveFrom: string }
    if (housingData.pendingRents[t.id]) return fail(409, 'RENT_CHANGE_PENDING')
    if (t.status === 'INACTIVE') return fail(409, 'ROOM_TYPE_INACTIVE')
    if (body.monthlyRent === t.monthlyRent) return ok(rentChanges(t), 200, 'No change')
    if (body.effectiveFrom !== NEXT_MONTH) return fail(409, 'EFFECTIVE_DATE_CHANGED')
    housingData.pendingRents[t.id] = body.monthlyRent
    return ok(rentChanges(t), 201)
  }),
  http.get('/api/rooms/:id/type-changes', ({ params }) => {
    const denied = guardManager()
    if (denied) return denied
    const x = findRoom(String(params.id))
    return x ? ok(typeChanges(x)) : fail(404, 'NOT_FOUND')
  }),
  http.post('/api/rooms/:id/type-changes', async ({ request, params }) => {
    const denied = await guardWrite(request)
    if (denied) return denied
    const x = findRoom(String(params.id))
    if (!x) return fail(404, 'NOT_FOUND')
    const body = (await request.json()) as { roomTypeId: string; effectiveFrom: string }
    const t = findType(body.roomTypeId)
    if (!t) return fail(400, 'VALIDATION_FAILED', [{ field: 'roomTypeId', code: 'REFERENCE_NOT_FOUND', message: 'x' }])
    if (housingData.pendingTypes[x.id]) return fail(409, 'ROOM_TYPE_CHANGE_PENDING')
    if (t.id === x.roomTypeId) return ok(typeChanges(x), 200, 'No change')
    if (t.status === 'INACTIVE') return fail(409, 'ROOM_TYPE_INACTIVE')
    if (body.effectiveFrom !== NEXT_MONTH) return fail(409, 'EFFECTIVE_DATE_CHANGED')
    if (RESERVED_BEDS > t.bedCapacity) return fail(409, 'ROOM_CAPACITY_EXCEEDED')
    housingData.pendingTypes[x.id] = t.id
    return ok(typeChanges(x), 201)
  }),

  // Rooms
  http.post('/api/rooms', async ({ request }) => {
    const denied = await guardWrite(request)
    if (denied) return denied
    const body = (await request.json()) as Record<string, string>
    const forbidden = ['bedCapacity', 'capacity', 'monthlyRent', 'rent'].find((f) => f in body)
    if (forbidden) return fail(400, 'VALIDATION_FAILED', [{ field: forbidden, code: 'FIELD_NOT_EDITABLE', message: 'x' }])
    const b = findBuilding(body.buildingId)
    const t = findType(body.roomTypeId)
    if (!b) return fail(400, 'VALIDATION_FAILED', [{ field: 'buildingId', code: 'REFERENCE_NOT_FOUND', message: 'x' }])
    if (!t) return fail(400, 'VALIDATION_FAILED', [{ field: 'roomTypeId', code: 'REFERENCE_NOT_FOUND', message: 'x' }])
    if (!/^[1-9]\d*$/.test(body.floor) || Number(body.floor) > b.floorCount) return fail(400, 'VALIDATION_FAILED', [{ field: 'floor', code: 'FLOOR_OUT_OF_RANGE', message: 'x' }])
    if (b.status === 'INACTIVE') return fail(409, 'BUILDING_INACTIVE')
    if (t.status === 'INACTIVE') return fail(409, 'ROOM_TYPE_INACTIVE')
    if (housingData.rooms.some((x) => x.buildingId === b.id && x.roomNumber.toLowerCase() === body.roomNumber.trim().toLowerCase())) return fail(409, 'ROOM_NUMBER_TAKEN')
    const created = { id: crypto.randomUUID(), buildingId: b.id, buildingCode: b.code, floor: body.floor, roomNumber: body.roomNumber.trim(), status: 'AVAILABLE' as const, roomTypeId: t.id, roomTypeName: t.name, capacityVersion: t.capacityVersion, bedCapacity: t.bedCapacity, monthlyRent: t.monthlyRent, version: 1 }
    housingData.rooms.push(created)
    b.everHadRoom = true
    return ok(created, 201)
  }),
  http.patch('/api/rooms/:id', async ({ request, params }) => {
    const denied = await guardWrite(request)
    if (denied) return denied
    const x = findRoom(String(params.id))
    if (!x) return fail(404, 'NOT_FOUND')
    const body = (await request.json()) as Record<string, unknown> & { version: number; roomNumber?: string }
    const forbidden = ['buildingId', 'floor', 'roomTypeId', 'status', 'bedCapacity', 'capacity', 'monthlyRent', 'rent'].find((f) => f in body)
    if (forbidden) return fail(400, 'VALIDATION_FAILED', [{ field: forbidden, code: 'FIELD_NOT_EDITABLE', message: 'x' }])
    if (body.version !== x.version) return fail(409, 'VERSION_CONFLICT')
    const number = body.roomNumber?.trim() ?? x.roomNumber
    if (housingData.rooms.some((o) => o.id !== x.id && o.buildingId === x.buildingId && o.roomNumber.toLowerCase() === number.toLowerCase())) return fail(409, 'ROOM_NUMBER_TAKEN')
    if (number === x.roomNumber) return ok(x, 200, 'No change')
    x.roomNumber = number
    x.version += 1
    return ok(x)
  }),
  http.post('/api/rooms/:id/status', async ({ request, params }) => {
    const denied = await guardWrite(request)
    if (denied) return denied
    const x = findRoom(String(params.id))
    if (!x) return fail(404, 'NOT_FOUND')
    const { status } = (await request.json()) as { status: string }
    if (!['AVAILABLE', 'UNDER_MAINTENANCE', 'INACTIVE'].includes(status)) return fail(400, 'VALIDATION_FAILED', [{ field: 'status', code: 'INVALID', message: 'x' }])
    if (status === x.status) return ok(x, 200, 'No change')
    if (status === 'AVAILABLE') return fail(409, 'MAINTENANCE_COMPLETION_REQUIRED')
    const building = findBuilding(x.buildingId)
    if (x.status === 'INACTIVE' && building?.status === 'INACTIVE') return fail(409, 'BUILDING_INACTIVE')
    x.status = status as typeof x.status
    x.version += 1
    return ok(x)
  }),
]
