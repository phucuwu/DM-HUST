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
  form: {
    email: 'Email',
    password: 'Mật khẩu',
    confirmPassword: 'Nhập lại mật khẩu',
    currentPassword: 'Mật khẩu hiện tại',
    newPassword: 'Mật khẩu mới',
    confirmNewPassword: 'Nhập lại mật khẩu mới',
    showPassword: 'Hiện mật khẩu',
    hidePassword: 'Ẩn mật khẩu',
    passwordHint: 'Từ 8 đến 64 ký tự.',
    emailRequired: 'Hãy nhập email.',
    emailInvalid: 'Email không đúng định dạng.',
    passwordRequired: 'Hãy nhập mật khẩu.',
    passwordLength: 'Mật khẩu phải có từ 8 đến 64 ký tự.',
    passwordMismatch: 'Hai mật khẩu không giống nhau.',
    passwordRejected: 'Mật khẩu này không dùng được (quá phổ biến hoặc sai độ dài). Hãy chọn mật khẩu khác.',
    currentPasswordWrong: 'Mật khẩu hiện tại không đúng.',
    fieldInvalid: 'Giá trị không hợp lệ.',
  },
  login: {
    title: 'Đăng nhập Ký túc xá Bách khoa',
    subtitle: 'Xem hồ sơ và thông tin ở ký túc xá.',
    submit: 'Đăng nhập',
    busy: 'Đang đăng nhập…',
    noAccount: 'Chưa có tài khoản?',
    toRegister: 'Đăng ký',
  },
  register: {
    title: 'Tạo tài khoản sinh viên',
    subtitle: 'Sau khi tạo tài khoản, bạn đăng nhập và nộp hồ sơ để Ban quản lý duyệt.',
    submit: 'Tạo tài khoản',
    busy: 'Đang tạo tài khoản…',
    hasAccount: 'Đã có tài khoản?',
    toLogin: 'Đăng nhập',
    retryAfter: (minutes: number) => `Bạn thử quá nhiều lần. Hãy thử lại sau khoảng ${minutes} phút.`,
  },
  changePasswordPage: {
    title: 'Đổi mật khẩu',
    forced: 'Bạn đang dùng mật khẩu tạm. Hãy đổi mật khẩu trước khi tiếp tục.',
    submit: 'Đổi mật khẩu',
    busy: 'Đang đổi mật khẩu…',
    done: 'Đã đổi mật khẩu. Các thiết bị khác đã bị đăng xuất.',
  },
  profileStatus: {
    title: 'Hồ sơ của tôi',
    NOT_SUBMITTED: 'Bạn chưa nộp hồ sơ. Sau khi hồ sơ được Ban quản lý duyệt, bạn mới dùng được các chức năng khác.',
    PENDING: 'Hồ sơ của bạn đang chờ Ban quản lý duyệt. Khi được duyệt, bạn sẽ dùng được các chức năng khác.',
    REJECTED: 'Hồ sơ của bạn bị từ chối. Hãy sửa hồ sơ và nộp lại.',
    APPROVED: 'Hồ sơ của bạn đã được duyệt.',
    formLater: 'Chức năng nộp và sửa hồ sơ sẽ có ở bản cập nhật tới.',
  },
  home: {
    hello: (name: string) => `Xin chào, ${name}`,
    title: 'Trang chủ',
    student: 'Mã sinh viên',
    roomTitle: 'Phòng ở',
    unassigned: 'Chưa được xếp phòng',
    unassignedDetail: 'Khi Ban quản lý xếp phòng cho bạn, thông tin phòng sẽ hiện ở đây.',
    adminChanged: (date: string) => `Ban quản lý đã cập nhật hồ sơ của bạn ngày ${date}.`,
    homeLoadFailed: 'Không tải được trang chủ',
    loadFailedDetail: 'Kiểm tra kết nối mạng rồi thử lại. Bạn vẫn đang đăng nhập.',
    yourRoles: 'Vai trò',
    pendingProfiles: 'Hồ sơ sinh viên chờ duyệt',
    openCorrections: 'Yêu cầu sửa hồ sơ chờ xử lý',
    countLoadFailed: 'Không tải được số liệu.',
  },
}
