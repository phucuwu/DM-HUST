package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import vn.edu.hust.dmhust.modules.finance.application.port.read.OutcomeFeedReadRepository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.OutcomeFeedReadRepository.Stream;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.FinanceReadinessChangeFeedAdapter;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.FinancialOutcomeFeedAdapter;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.OutcomeFeedReadRepositoryAdapter;

class OutcomeFeedReadRepositoryAdapterTest {
  @Test
  @Tag("AC-S2-F15-006-06")
  void noticeAdapterRetainsOwnerAndCorrectionIdentityWithLastReturnedCursor() {
    UUID id = UUID.randomUUID(), student = UUID.randomUUID(), corrects = UUID.randomUUID();
    OutcomeFeedReadRepository source =
        (stream, position, limit) -> {
          assertThat(stream).isEqualTo(Stream.NOTICE);
          return new OutcomeFeedReadRepository.Page(
              List.of(
                  new OutcomeFeedReadRepository.Entry(
                      4,
                      id,
                      "INVOICE_ISSUED",
                      student,
                      "invoice",
                      "INV-SYNTHETIC",
                      Instant.EPOCH,
                      corrects,
                      9)),
              4);
        };
    var page = new FinancialOutcomeFeedAdapter(source).readAfter(3, 1);
    assertThat(page.highestPosition()).isEqualTo(4);
    var event = page.events().getFirst();
    assertThat(event.eventId()).isEqualTo(id.toString());
    assertThat(event.studentAccountId()).isEqualTo(student);
    assertThat(event.recordRef()).isEqualTo("INV-SYNTHETIC");
    assertThat(event.correctsEventId()).contains(corrects.toString());
  }

  @Test
  @Tag("AC-S2-F15-009-03")
  void readinessAdapterReturnsOnlyStudentRevisionAndEventMetadata() {
    UUID id = UUID.randomUUID(), student = UUID.randomUUID();
    OutcomeFeedReadRepository source =
        (stream, position, limit) -> {
          assertThat(stream).isEqualTo(Stream.READINESS);
          return new OutcomeFeedReadRepository.Page(
              List.of(
                  new OutcomeFeedReadRepository.Entry(
                      1,
                      id,
                      "FINANCIAL_READINESS_CHANGED",
                      student,
                      "invoice",
                      "private-reference",
                      Instant.EPOCH,
                      null,
                      7)),
              1);
        };
    var event = new FinanceReadinessChangeFeedAdapter(source).readAfter(0, 1).events().getFirst();
    assertThat(event.studentAccountId()).isEqualTo(student);
    assertThat(event.financeRevision()).isEqualTo(7);
    assertThat(event.correctsEventId()).isEmpty();
  }

  @Test
  @Tag("AC-S2-F15-006-06")
  @Tag("AC-S2-F15-009-03")
  void rejectsInvalidCursorAndLimitsBeforeAccessingDatabase() {
    var jdbc = mock(NamedParameterJdbcOperations.class);
    var read = new OutcomeFeedReadRepositoryAdapter(jdbc);
    assertThatIllegalArgumentException().isThrownBy(() -> read.readAfter(Stream.NOTICE, -1, 1));
    assertThatIllegalArgumentException().isThrownBy(() -> read.readAfter(Stream.NOTICE, 0, 0));
    assertThatIllegalArgumentException().isThrownBy(() -> read.readAfter(Stream.NOTICE, 0, 201));
    assertThatIllegalArgumentException().isThrownBy(() -> read.readAfter(Stream.READINESS, 0, 101));
    verifyNoInteractions(jdbc);
  }
}
