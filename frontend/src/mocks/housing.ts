import type { Building, Room, RoomType } from '../api/types'

// Housing data behind the mock API (S1-F09). Rebuilt by resetHousing().

export interface HousingData {
  buildings: (Building & { deleted?: boolean; everHadRoom: boolean })[]
  roomTypes: (RoomType & { monthlyRent: number })[]
  rooms: (Room & { monthlyRent: number })[]
  // A scheduled rent by type and a scheduled type by room; at most one each.
  pendingRents: Record<string, number>
  pendingTypes: Record<string, string>
}

export const housingData: HousingData = { buildings: [], roomTypes: [], rooms: [], pendingRents: {}, pendingTypes: {} }

const id = (prefix: string, n: number) => `${prefix}-0000-4000-8000-${String(n).padStart(12, '0')}`

export const BUILDING_B5 = id('c0000005', 5)
export const BUILDING_B6 = id('c0000006', 6)
export const BUILDING_D9 = id('c0000009', 9)
export const TYPE_8 = id('d0000008', 8)
export const TYPE_4 = id('d0000004', 4)
export const TYPE_OLD = id('d0000001', 1)
export const ROOM_B5_305 = id('e0000305', 305)
export const ROOM_B5_306 = id('e0000306', 306)
export const ROOM_B5_402 = id('e0000402', 402)
export const ROOM_B6_101 = id('e0000101', 101)

export function resetHousing() {
  housingData.pendingRents = {}
  housingData.pendingTypes = {}
  housingData.buildings = [
    { id: BUILDING_B5, code: 'B5', address: 'Số 1 Đại Cồ Việt, Hai Bà Trưng, Hà Nội', floorCount: 5, status: 'ACTIVE', version: 1, everHadRoom: true },
    { id: BUILDING_B6, code: 'B6', address: 'Số 1 Đại Cồ Việt, Hai Bà Trưng, Hà Nội', floorCount: 4, status: 'ACTIVE', version: 1, everHadRoom: true },
    { id: BUILDING_D9, code: 'D9', address: 'Ngõ 17 Tạ Quang Bửu, Hai Bà Trưng, Hà Nội', floorCount: 6, status: 'INACTIVE', version: 2, everHadRoom: false },
  ]
  housingData.roomTypes = [
    { id: TYPE_8, name: 'Phòng 8 người', description: 'Giường tầng, quạt trần, vệ sinh chung tầng', status: 'ACTIVE', capacityVersion: 1, bedCapacity: 8, monthlyRent: 350000, rentEffectiveFrom: '2026-09-01', version: 1 },
    { id: TYPE_4, name: 'Phòng 4 người', description: 'Điều hòa, vệ sinh khép kín', status: 'ACTIVE', capacityVersion: 1, bedCapacity: 4, monthlyRent: 900000, rentEffectiveFrom: '2026-09-01', version: 1 },
    { id: TYPE_OLD, name: 'Phòng 10 người (cũ)', description: null, status: 'INACTIVE', capacityVersion: 2, bedCapacity: 10, monthlyRent: 250000, rentEffectiveFrom: '2025-09-01', version: 3 },
  ]
  housingData.rooms = [
    { id: ROOM_B5_305, buildingId: BUILDING_B5, buildingCode: 'B5', floor: '3', roomNumber: '305', status: 'AVAILABLE', roomTypeId: TYPE_8, roomTypeName: 'Phòng 8 người', capacityVersion: 1, bedCapacity: 8, monthlyRent: 350000, version: 1 },
    { id: ROOM_B5_306, buildingId: BUILDING_B5, buildingCode: 'B5', floor: '3', roomNumber: '306', status: 'UNDER_MAINTENANCE', roomTypeId: TYPE_8, roomTypeName: 'Phòng 8 người', capacityVersion: 1, bedCapacity: 8, monthlyRent: 350000, version: 2 },
    { id: ROOM_B6_101, buildingId: BUILDING_B6, buildingCode: 'B6', floor: '1', roomNumber: '101', status: 'INACTIVE', roomTypeId: TYPE_4, roomTypeName: 'Phòng 4 người', capacityVersion: 1, bedCapacity: 4, monthlyRent: 900000, version: 1 },
  ]
}

// A second available room (S2-F24).
export const roomB5402 = (): HousingData['rooms'][number] => ({ id: ROOM_B5_402, buildingId: BUILDING_B5, buildingCode: 'B5', floor: '4', roomNumber: '402', status: 'AVAILABLE', roomTypeId: TYPE_4, roomTypeName: 'Phòng 4 người', capacityVersion: 1, bedCapacity: 4, monthlyRent: 900000, version: 1 })

resetHousing()
