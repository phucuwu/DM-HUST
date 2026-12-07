package vn.edu.hust.dmhust.modules.notification.infrastructure.mail;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.notification.domain.NoticeKind;

/** S2-F17 T114: every kind has a short Vietnamese email with the reference and the next step. */
class NoticeEmailTemplatesTest {

  @Test
  @Tag("AC-S2-F17-001-05")
  void everyKindHasAnEmailWithOnlyTheActionTheReferenceAndTheNextStep() {
    for (NoticeKind kind : NoticeKind.values()) {
      NoticeEmailTemplates.Email email = NoticeEmailTemplates.of(kind, "REF-123");

      assertThat(email.subject()).as(kind.name()).startsWith("[DMS] ");
      assertThat(email.body())
          .as(kind.name())
          .contains("Mã tham chiếu: REF-123")
          .endsWith(NoticeEmailTemplates.NEXT_STEP);
      assertThat(email.body().lines()).as(kind.name()).hasSize(3);
      assertThat(email.body())
          .as(kind.name())
          .doesNotContainPattern("[0-9]{4,}(?!-)")
          .doesNotContain("VND", "đồng", "lý do");
    }
  }

  @Test
  @Tag("AC-S2-F17-003-01")
  void theReferenceIsTheOnlyVariable() {
    assertThat(NoticeEmailTemplates.of(NoticeKind.ROOM_ALLOCATED, "ASG-9").body())
        .isEqualTo("Bạn đã được xếp phòng.\nMã tham chiếu: ASG-9\nMở DMS để xem chi tiết.");
  }
}
