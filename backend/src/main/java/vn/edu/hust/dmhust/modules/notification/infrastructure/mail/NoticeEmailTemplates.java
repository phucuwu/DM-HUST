package vn.edu.hust.dmhust.modules.notification.infrastructure.mail;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import vn.edu.hust.dmhust.modules.notification.domain.NoticeKind;

/**
 * Business-email text per notice kind, in Vietnamese: the action, the record reference and the next
 * step only. Amounts, reasons and other details stay in the authorized source record
 * (AC-S2-F17-001-05; research R-05).
 */
public final class NoticeEmailTemplates {

  /** The next step every email ends with. */
  public static final String NEXT_STEP = "Mở DMS để xem chi tiết.";

  /** One email: subject and body. */
  public record Email(String subject, String body) {}

  private static final Map<NoticeKind, String> ACTIONS = new EnumMap<>(NoticeKind.class);

  static {
    ACTIONS.put(NoticeKind.APPLICATION_APPROVED, "Đơn đăng ký ở ký túc xá của bạn đã được duyệt");
    ACTIONS.put(
        NoticeKind.APPLICATION_REJECTED, "Đơn đăng ký ở ký túc xá của bạn không được duyệt");
    ACTIONS.put(NoticeKind.APPEAL_DECIDED, "Phúc khảo đơn đăng ký của bạn đã có kết quả");
    ACTIONS.put(NoticeKind.ROOM_ALLOCATED, "Bạn đã được xếp phòng");
    ACTIONS.put(NoticeKind.ROOM_TRANSFERRED, "Phòng ở của bạn đã được chuyển");
    ACTIONS.put(NoticeKind.ASSIGNMENT_CANCELLED, "Chỗ ở của bạn đã bị hủy");
    ACTIONS.put(NoticeKind.CANCELLATION_REQUEST_DECIDED, "Yêu cầu hủy chỗ ở của bạn đã có kết quả");
    ACTIONS.put(NoticeKind.REMINDER_BEFORE_DUE, "Hóa đơn của bạn sẽ đến hạn sau 3 ngày");
    ACTIONS.put(NoticeKind.REMINDER_FIRST_OVERDUE, "Hóa đơn của bạn đã quá hạn thanh toán");
  }

  private NoticeEmailTemplates() {}

  /** The email of a notice of {@code kind} about the record {@code recordRef}. */
  // TRACE: US-S2-F17-003 AC-S2-F17-003-01 AC-S2-F17-001-05
  public static Email of(NoticeKind kind, String recordRef) {
    String action = Objects.requireNonNull(ACTIONS.get(kind), () -> "No template for " + kind);
    return new Email(
        "[DMS] " + action,
        action + ".\nMã tham chiếu: " + Objects.requireNonNull(recordRef) + "\n" + NEXT_STEP);
  }
}
