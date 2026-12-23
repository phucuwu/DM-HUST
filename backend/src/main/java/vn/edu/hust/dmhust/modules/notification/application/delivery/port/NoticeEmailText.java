package vn.edu.hust.dmhust.modules.notification.application.delivery.port;

import java.time.LocalDate;
import java.util.Optional;
import vn.edu.hust.dmhust.modules.notification.domain.NoticeKind;

/**
 * The fixed email text of each notice kind (S2-F17 T115; AC-S2-F17-001-05): the action, the record
 * reference and the next step, never an amount, a reason or another detail of the record.
 */
public interface NoticeEmailText {

  /**
   * The email of a notice of {@code kind} about the record {@code recordRef}.
   *
   * @param dueDate the invoice's due date; only the two reminder kinds name it (record 19 Q-11),
   *     and every other kind ignores it
   */
  EmailText render(NoticeKind kind, String recordRef, Optional<LocalDate> dueDate);
}
