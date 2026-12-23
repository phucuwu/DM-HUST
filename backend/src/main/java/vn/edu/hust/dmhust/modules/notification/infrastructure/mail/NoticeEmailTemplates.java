package vn.edu.hust.dmhust.modules.notification.infrastructure.mail;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.modules.notification.application.delivery.port.EmailText;
import vn.edu.hust.dmhust.modules.notification.application.delivery.port.NoticeEmailText;
import vn.edu.hust.dmhust.modules.notification.domain.NoticeKind;
import vn.edu.hust.dmhust.modules.notification.domain.NoticeSource;

/**
 * The Vietnamese email of each notice kind (S2-F17 T115). A text names the action, the record
 * reference and the next step, "Mở DMS để xem chi tiết" (AC-S2-F17-001-05). The record reference is
 * the only variable; no template holds an amount, a reason or a placeholder for one.
 *
 * <p><b>Due date (reminders only).</b> The two reminder kinds may also name the invoice's due date
 * (record 19 Q-11), as their one extra variable. Without a due date their text leaves it out. Every
 * other kind ignores a due date.
 */
// TRACE: US-S2-F17-001 AC-S2-F17-001-05
// TRACE: US-S2-F17-003 AC-S2-F17-003-01
@Component
public final class NoticeEmailTemplates implements NoticeEmailText {

  private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
  private static final String NEXT_STEP = "Mở DMS để xem chi tiết.";
  private static final String FOOTER =
      "Đây là email tự động của DMS. Bạn có thể tắt email nghiệp vụ trong phần cài đặt thông báo"
          + " của DMS; thông báo trong DMS vẫn được giữ.";

  /** The action of each kind, as a subject and as the first sentence of the body. */
  private record Action(String subject, String sentence) {}

  private static final Map<NoticeKind, Action> ACTIONS = new EnumMap<>(NoticeKind.class);

  static {
    ACTIONS.put(
        NoticeKind.APPLICATION_APPROVED,
        new Action("Đơn đăng ký đã được duyệt", "Đơn đăng ký ký túc xá của bạn đã được duyệt."));
    ACTIONS.put(
        NoticeKind.APPLICATION_REJECTED,
        new Action(
            "Đơn đăng ký không được duyệt", "Đơn đăng ký ký túc xá của bạn không được duyệt."));
    ACTIONS.put(
        NoticeKind.APPEAL_DECIDED,
        new Action("Đã có kết quả phúc khảo", "Yêu cầu phúc khảo của bạn đã có kết quả."));
    ACTIONS.put(
        NoticeKind.ROOM_ALLOCATED,
        new Action("Bạn đã được xếp phòng", "Bạn đã được xếp phòng ở ký túc xá."));
    ACTIONS.put(
        NoticeKind.ROOM_TRANSFERRED,
        new Action("Bạn đã được chuyển phòng", "Bạn đã được chuyển sang phòng khác."));
    ACTIONS.put(
        NoticeKind.ASSIGNMENT_CANCELLED,
        new Action("Chỗ ở đã bị hủy", "Chỗ ở ký túc xá của bạn đã bị hủy."));
    ACTIONS.put(
        NoticeKind.CANCELLATION_REQUEST_DECIDED,
        new Action("Đã có kết quả yêu cầu hủy chỗ ở", "Yêu cầu hủy chỗ ở của bạn đã có kết quả."));
    ACTIONS.put(NoticeKind.INVOICE_ISSUED, new Action("Có hóa đơn mới", "Bạn có một hóa đơn mới."));
    ACTIONS.put(
        NoticeKind.CHARGE_ADJUSTED,
        new Action(
            "Hóa đơn đã được điều chỉnh",
            "Một khoản phí trong hóa đơn của bạn đã được điều chỉnh."));
    ACTIONS.put(
        NoticeKind.PAYMENT_CLAIM_CONFIRMED,
        new Action(
            "Thanh toán đã được xác nhận", "Khoản thanh toán bạn khai báo đã được xác nhận."));
    ACTIONS.put(
        NoticeKind.PAYMENT_CLAIM_REJECTED,
        new Action(
            "Thanh toán chưa được xác nhận", "Khoản thanh toán bạn khai báo chưa được xác nhận."));
    ACTIONS.put(
        NoticeKind.PAYMENT_POSTING_CORRECTED,
        new Action(
            "Ghi nhận thanh toán đã được sửa", "Một ghi nhận thanh toán của bạn đã được sửa."));
    ACTIONS.put(
        NoticeKind.REMINDER_BEFORE_DUE,
        new Action(
            "Hóa đơn sắp đến hạn thanh toán", "Một hóa đơn của bạn sắp đến hạn thanh toán."));
    ACTIONS.put(
        NoticeKind.REMINDER_FIRST_OVERDUE,
        new Action("Hóa đơn đã quá hạn thanh toán", "Một hóa đơn của bạn đã quá hạn thanh toán."));
    for (NoticeKind kind : NoticeKind.values()) {
      if (!ACTIONS.containsKey(kind)) {
        throw new IllegalStateException("No email template for " + kind);
      }
    }
  }

  // TRACE: US-S2-F17-001 AC-S2-F17-001-05 US-S2-F17-003 AC-S2-F17-003-01
  @Override
  public EmailText render(NoticeKind kind, String recordRef, Optional<LocalDate> dueDate) {
    Objects.requireNonNull(kind, "kind");
    Objects.requireNonNull(recordRef, "recordRef");
    Objects.requireNonNull(dueDate, "dueDate");
    Action action = ACTIONS.get(kind);
    StringBuilder body = new StringBuilder(action.sentence()).append('\n');
    body.append("Mã tham chiếu: ").append(recordRef).append('\n');
    if (kind.source() == NoticeSource.REMINDER) {
      // The reminders' one extra variable (record 19 Q-11): the due date, never an amount.
      dueDate.ifPresent(
          date -> body.append("Hạn thanh toán: ").append(DATE.format(date)).append('\n'));
    }
    body.append(NEXT_STEP).append("\n\n").append(FOOTER).append('\n');
    return new EmailText("DMS - " + action.subject() + ": " + recordRef, body.toString());
  }
}
