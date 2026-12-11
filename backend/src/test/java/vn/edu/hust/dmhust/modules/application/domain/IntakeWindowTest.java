package vn.edu.hust.dmhust.modules.application.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.edu.hust.dmhust.modules.application.domain.IntakeTest.STAFF;
import static vn.edu.hust.dmhust.modules.application.domain.IntakeTest.VIETNAM;
import static vn.edu.hust.dmhust.modules.application.domain.IntakeTest.complete;
import static vn.edu.hust.dmhust.modules.application.domain.IntakeTest.vn;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** S2-F13 T015: the window is open from its opening instant until, not at, its closing instant. */
class IntakeWindowTest {

  private static Intake published() {
    Intake intake = Intake.create(UUID.randomUUID(), complete());
    intake.publish(vn("2027-05-01T09:00:00"), STAFF, VIETNAM);
    return intake;
  }

  @Test
  @Tag("AC-S2-F13-001-03")
  void theWindowOpensAtItsOpeningInstant() {
    Intake intake = published();
    Instant opens = complete().opensAt();

    assertThat(intake.isOpenAt(opens.minusMillis(1))).isFalse();
    assertThat(intake.isOpenAt(opens)).isTrue();
  }

  @Test
  @Tag("AC-S2-F13-001-03")
  void theWindowIsClosedAtExactlyItsClosingInstantAndAfter() {
    Intake intake = published();
    Instant closes = complete().closesAt();

    assertThat(intake.isOpenAt(closes.minusMillis(1))).isTrue();
    assertThat(intake.isOpenAt(closes)).isFalse();
    assertThat(intake.isOpenAt(closes.plusSeconds(86_400))).isFalse();
  }

  @Test
  @Tag("AC-S2-F13-001-03")
  void anUnpublishedIntakeIsNeverOpen() {
    Intake draft = Intake.create(UUID.randomUUID(), complete());

    assertThat(draft.isOpenAt(complete().opensAt())).isFalse();
  }
}
