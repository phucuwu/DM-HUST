import type { Me, Role, StudentHome } from '../api/types'

// Mock accounts for local work without a backend. Test values only.
export const MOCK_PASSWORD = 'matkhau123'

export interface MockAccount {
  me: Me
  home?: StudentHome
}

function student(
  id: string,
  email: string,
  fullName: string | null,
  status: Me['profileStatus'],
  studentId: string | null,
  changedAt: string | null = null,
): MockAccount {
  return {
    me: { accountId: id, email, classification: 'STUDENT', fullName, roles: ['STUDENT'], mustChangePassword: false, profileStatus: status },
    home: {
      profile: { studentId, fullName, profileStatus: status },
      room: { state: 'UNASSIGNED' },
      adminChangeNotice: changedAt ? { changedAt } : null,
    },
  }
}

function staff(id: string, email: string, fullName: string, roles: Role[], mustChangePassword = false): MockAccount {
  return { me: { accountId: id, email, classification: 'STAFF', fullName, roles, mustChangePassword, profileStatus: null } }
}

export const accounts: MockAccount[] = [
  student('a1f0c2d4-0001-4000-8000-000000000001', 'an.nv213001@sis.hust.edu.vn', 'Nguyễn Văn An', 'APPROVED', '20213001'),
  student('a1f0c2d4-0005-4000-8000-000000000005', 'chau.lm214502@sis.hust.edu.vn', 'Lê Minh Châu', 'APPROVED', '20214502', '2026-11-20T09:15:00+07:00'),
  student('a1f0c2d4-0002-4000-8000-000000000002', 'minhthu.dang@gmail.com', null, 'NOT_SUBMITTED', null),
  student('a1f0c2d4-0003-4000-8000-000000000003', 'mai.tt225510@sis.hust.edu.vn', 'Trần Thị Mai', 'PENDING', '20225510'),
  student('a1f0c2d4-0004-4000-8000-000000000004', 'khoa.pd226133@sis.hust.edu.vn', 'Phan Đăng Khoa', 'REJECTED', '20226133'),
  staff('b2e1d3c5-0001-4000-8000-000000000101', 'ha.pt@ktx.hust.edu.vn', 'Phạm Thu Hà', ['HOUSING_MANAGER']),
  staff('b2e1d3c5-0002-4000-8000-000000000102', 'huy.dq@ktx.hust.edu.vn', 'Đỗ Quang Huy', ['ACCOMMODATION_STAFF']),
  staff('b2e1d3c5-0003-4000-8000-000000000103', 'lan.vt@ktx.hust.edu.vn', 'Vũ Thị Lan', ['FINANCE_STAFF']),
  staff('b2e1d3c5-0004-4000-8000-000000000104', 'tung.hv@ktx.hust.edu.vn', 'Hoàng Văn Tùng', ['MAINTENANCE_STAFF']),
  staff('b2e1d3c5-0005-4000-8000-000000000105', 'long.bd@ktx.hust.edu.vn', 'Bùi Đức Long', ['SYSTEM_ADMINISTRATOR']),
  staff('b2e1d3c5-0006-4000-8000-000000000106', 'binh.nt@ktx.hust.edu.vn', 'Ngô Thanh Bình', ['HOUSING_MANAGER', 'ACCOMMODATION_STAFF'], true),
]

export const occupancy = {
  reference: '2026-11-24T08:00:00+07:00',
  source: 'SYNTHETIC_DEV_ONLY' as const,
  buildings: [
    { building: 'B5', totalBeds: 320, reserved: 0, physical: 0, freeCapacity: 320 },
    { building: 'B6', totalBeds: 288, reserved: 0, physical: 0, freeCapacity: 288 },
    { building: 'B9', totalBeds: 400, reserved: 0, physical: 0, freeCapacity: null },
  ],
  rooms: [
    { roomId: null, building: 'B5', floor: 3, roomNumber: '305', roomStatus: 'Available' as const, roomType: 'Phòng 8 người', typeStatus: 'ACTIVE', allocatableNow: true, totalBeds: 8, reserved: 0, physical: 0, freeCapacity: 8 },
    { roomId: null, building: 'B5', floor: 3, roomNumber: '306', roomStatus: 'UnderMaintenance' as const, roomType: 'Phòng 8 người', typeStatus: 'ACTIVE', allocatableNow: false, totalBeds: 8, reserved: 0, physical: 0, freeCapacity: 8 },
    { roomId: null, building: 'B6', floor: 1, roomNumber: '101', roomStatus: 'Inactive' as const, roomType: 'Phòng 4 người', typeStatus: 'ACTIVE', allocatableNow: false, totalBeds: 4, reserved: 0, physical: 0, freeCapacity: null },
  ],
}

// readRoomRentHistory / readRoomCapacityHistory (S1-F10). One future entry per list.
export const rentHistory = {
  source: 'SYNTHETIC_DEV_ONLY' as const,
  entries: [
    { building: 'B5', floor: 3, roomNumber: '305', roomType: 'Phòng 8 người', effectiveFrom: '2025-09-01T00:00:00+07:00', monthlyRentVnd: 300000 },
    { building: 'B5', floor: 3, roomNumber: '305', roomType: 'Phòng 8 người', effectiveFrom: '2026-09-01T00:00:00+07:00', monthlyRentVnd: 350000 },
    { building: 'B6', floor: 1, roomNumber: '101', roomType: 'Phòng 4 người', effectiveFrom: '2026-09-01T00:00:00+07:00', monthlyRentVnd: 900000 },
    { building: 'B6', floor: 1, roomNumber: '101', roomType: 'Phòng 4 người', effectiveFrom: '2099-01-01T00:00:00+07:00', monthlyRentVnd: 950000 },
  ],
}

export const capacityHistory = {
  source: 'SYNTHETIC_DEV_ONLY' as const,
  entries: [
    { building: 'B5', floor: 3, roomNumber: '305', roomType: 'Phòng 8 người', effectiveFrom: '2025-09-01T00:00:00+07:00', beds: 8 },
    { building: 'B6', floor: 1, roomNumber: '101', roomType: 'Phòng 4 người', effectiveFrom: '2026-09-01T00:00:00+07:00', beds: 4 },
    { building: 'B6', floor: 1, roomNumber: '101', roomType: 'Phòng 4 người', effectiveFrom: '2099-01-01T00:00:00+07:00', beds: 3 },
  ],
}
