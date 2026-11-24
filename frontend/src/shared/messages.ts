import type { ProfileStatus, Role } from '../api/types'

// Every visible text lives here, so a second language can be added later (FR-003, FE-05).

export const roleLabel: Record<Role, string> = {
  STUDENT: 'Sinh viên',
  HOUSING_MANAGER: 'Quản lý nhà ở',
  ACCOMMODATION_STAFF: 'Nhân viên lưu trú',
  FINANCE_STAFF: 'Nhân viên tài chính',
  MAINTENANCE_STAFF: 'Nhân viên bảo trì',
  SYSTEM_ADMINISTRATOR: 'Quản trị hệ thống',
}

export const profileStatusLabel: Record<ProfileStatus, string> = {
  NOT_SUBMITTED: 'Chưa nộp hồ sơ',
  PENDING: 'Đang chờ duyệt',
  APPROVED: 'Đã duyệt',
  REJECTED: 'Bị từ chối',
}

// One text per error code. Server `message` is never shown for these codes (FR-003).
export const errorText: Record<string, string> = {
  AUTH_INVALID_CREDENTIALS: 'Email hoặc mật khẩu không đúng.',
  ACCOUNT_NOT_ELIGIBLE: 'Tài khoản này không dùng được. Hãy liên hệ Ban quản lý ký túc xá.',
  CSRF_INVALID: 'Phiên làm việc đã được làm mới. Hãy thử lại.',
  EMAIL_ALREADY_USED: 'Email này đã được dùng.',
  RATE_LIMITED: 'Bạn thử quá nhiều lần. Hãy thử lại sau.',
  FORBIDDEN: 'Bạn không có quyền làm việc này.',
  NETWORK_ERROR: 'Không kết nối được tới hệ thống. Hãy thử lại.',
  INTERNAL_ERROR: 'Hệ thống đang gặp lỗi. Hãy thử lại.',
}

export const genericError = 'Đã có lỗi xảy ra. Hãy thử lại.'

export function messageFor(code: string): string {
  return errorText[code] ?? genericError
}

export const text = {
  brand: 'KTX Bách khoa',
  appTitle: 'Ký túc xá Bách khoa',
  loadingSession: 'Đang kiểm tra đăng nhập',
  sessionLoadFailed: 'Không tải được thông tin đăng nhập',
  checkNetwork: 'Kiểm tra kết nối mạng rồi thử lại.',
  sessionExpired: 'Phiên đăng nhập đã hết hạn. Hãy đăng nhập lại.',
  forgotPassword: 'Quên mật khẩu? Liên hệ Ban quản lý ký túc xá để được cấp mật khẩu tạm.',
  registered: 'Đã tạo tài khoản. Hãy đăng nhập.',
  signOut: 'Đăng xuất',
  signingOut: 'Đang đăng xuất…',
  signOutFailed: 'Chưa đăng xuất được. Hãy thử lại.',
  changePassword: 'Đổi mật khẩu',
  nav: { home: 'Trang chủ', profile: 'Hồ sơ của tôi' },
  openMenu: 'Mở menu',
  closeMenu: 'Đóng menu',
  mainNav: 'Điều hướng chính',
  retry: 'Thử lại',
  backHome: 'Về trang chủ',
  forbiddenTitle: 'Bạn không có quyền xem trang này',
  forbiddenDetail: 'Trang này dành cho vai trò khác trong hệ thống. Nếu bạn cần truy cập, hãy liên hệ Ban quản lý ký túc xá.',
  notFoundTitle: 'Không tìm thấy trang',
  notFoundDetail: 'Đường dẫn không đúng hoặc trang đã được chuyển đi.',
  emptyValue: 'Chưa cập nhật',
  loading: 'Đang tải',
}
