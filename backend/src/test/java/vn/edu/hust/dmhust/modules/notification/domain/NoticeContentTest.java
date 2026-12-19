package vn.edu.hust.dmhust.modules.notification.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** S2-F17 T013: a notice holds codes and references only (AC-S2-F17-001-05). */
class NoticeContentTest {

  @Test
  @Tag("AC-S2-F17-001-05")
  void aNoticeHasNoFieldForAnAmountAReasonOrFreeText() {
    List<String> components =
        Arrays.stream(Notice.class.getRecordComponents()).map(RecordComponent::getName).toList();

    assertThat(components)
        .containsExactly(
            "id",
            "recipientAccountId",
            "source",
            "sourceEventId",
            "kind",
            "recordType",
            "recordRef",
            "correctsEventId",
            "owningTeam",
            "outcomeRecordedAt",
            "createdAt",
            "readAt");
    assertThat(components)
        .noneMatch(name -> name.matches("(?i).*(amount|reason|text|message|body|detail).*"));
  }

  @Test
  @Tag("AC-S2-F17-001-05")
  void theOwningTeamFollowsTheSource() {
    assertThat(OwningTeam.of(NoticeSource.APPLICATION)).isEqualTo(OwningTeam.ACCOMMODATION);
    assertThat(OwningTeam.of(NoticeSource.RESIDENCY)).isEqualTo(OwningTeam.ACCOMMODATION);
    assertThat(OwningTeam.of(NoticeSource.FINANCE)).isEqualTo(OwningTeam.FINANCE);
    assertThat(OwningTeam.of(NoticeSource.REMINDER)).isEqualTo(OwningTeam.FINANCE);
  }

  @Test
  void theReminderKindsComeFromTheReminderSourceAndBelongToFinanceStaff() {
    assertThat(Arrays.stream(NoticeKind.values()).filter(k -> k.source() == NoticeSource.REMINDER))
        .containsExactly(NoticeKind.REMINDER_BEFORE_DUE, NoticeKind.REMINDER_FIRST_OVERDUE);
    assertThat(OwningTeam.of(NoticeKind.REMINDER_BEFORE_DUE.source()))
        .isEqualTo(OwningTeam.FINANCE);
    assertThat(NoticeKind.of(NoticeSource.FINANCE, "REMINDER_BEFORE_DUE")).isEmpty();
  }
}
