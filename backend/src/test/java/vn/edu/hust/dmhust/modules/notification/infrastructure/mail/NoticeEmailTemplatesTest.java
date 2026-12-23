package vn.edu.hust.dmhust.modules.notification.infrastructure.mail;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.notification.application.delivery.port.EmailText;
import vn.edu.hust.dmhust.modules.notification.domain.NoticeKind;
import vn.edu.hust.dmhust.modules.notification.domain.NoticeSource;

/**
 * S2-F17 T114: every notice kind has a Vietnamese email naming the action, the record reference and
 * the next step, and nothing else of the record (AC-S2-F17-001-05). Only the two reminder texts may
 * name the due date (record 19 Q-11).
 */
class NoticeEmailTemplatesTest {

  private static final String REF = "REF-ABC";
  private static final String NEXT_STEP = "Mở DMS để xem chi tiết";
  private static final Set<NoticeKind> REMINDERS =
      EnumSet.of(NoticeKind.REMINDER_BEFORE_DUE, NoticeKind.REMINDER_FIRST_OVERDUE);

  /** Words that would show an amount, a reason or a detail of the record. */
  private static final List<String> FORBIDDEN =
      List.of("đồng", "vnd", "vnđ", "số tiền", "lý do", "{", "}", "%s", "$");

  private final NoticeEmailTemplates templates = new NoticeEmailTemplates();

  @Test
  @Tag("AC-S2-F17-001-05")
  void everyKindHasAVietnameseSubjectAndBodyWithTheReferenceAndTheNextStep() {
    for (NoticeKind kind : NoticeKind.values()) {
      EmailText text = templates.render(kind, REF, Optional.empty());

      assertThat(text.subject()).as(kind.name()).startsWith("DMS - ").contains(REF);
      assertThat(text.body()).as(kind.name()).contains(REF).contains(NEXT_STEP);
      assertThat(text.subject() + text.body())
          .as(kind.name())
          .doesNotContain(kind.name())
          .containsAnyOf("ă", "â", "ê", "ô", "ơ", "ư", "đ");
    }
  }

  @Test
  @Tag("AC-S2-F17-001-05")
  void eachKindNamesItsOwnAction() {
    Set<String> subjects =
        Arrays.stream(NoticeKind.values())
            .map(kind -> templates.render(kind, REF, Optional.empty()).subject())
            .collect(Collectors.toSet());

    assertThat(subjects).hasSize(NoticeKind.values().length);
  }

  @Test
  @Tag("AC-S2-F17-001-05")
  void noTextHoldsAnAmountAReasonOrAPlaceholder() {
    for (NoticeKind kind : NoticeKind.values()) {
      EmailText text = templates.render(kind, REF, Optional.empty());
      String all = (text.subject() + "\n" + text.body()).toLowerCase(Locale.ROOT);

      for (String word : FORBIDDEN) {
        assertThat(all).as(kind.name() + " / " + word).doesNotContain(word);
      }
      assertThat(all.replace(REF.toLowerCase(Locale.ROOT), ""))
          .as(kind.name() + ": no digit other than the reference")
          .doesNotContainPattern("[0-9]");
    }
  }

  @Test
  @Tag("AC-S2-F17-001-05")
  void theRecordReferenceIsTheOnlyVariableOfANonReminderText() {
    for (NoticeKind kind : NoticeKind.values()) {
      if (REMINDERS.contains(kind)) {
        continue;
      }
      EmailText withDate = templates.render(kind, REF, Optional.of(LocalDate.of(2027, 1, 5)));
      EmailText without = templates.render(kind, REF, Optional.empty());
      EmailText other = templates.render(kind, "OTHER-REF", Optional.empty());

      assertThat(withDate).as(kind.name()).isEqualTo(without);
      assertThat(other.body().replace("OTHER-REF", REF)).isEqualTo(without.body());
      assertThat(other.subject().replace("OTHER-REF", REF)).isEqualTo(without.subject());
    }
  }

  @Test
  @Tag("AC-S2-F17-001-05")
  void onlyAReminderNamesTheDueDate() {
    for (NoticeKind kind : REMINDERS) {
      assertThat(kind.source()).isEqualTo(NoticeSource.REMINDER);
      EmailText text = templates.render(kind, REF, Optional.of(LocalDate.of(2027, 1, 5)));

      assertThat(text.body()).as(kind.name()).contains("05/01/2027").contains(NEXT_STEP);
      String rest = text.body().replace("05/01/2027", "").replace(REF, "");
      assertThat(rest).as(kind.name()).doesNotContainPattern("[0-9]");
    }
  }
}
