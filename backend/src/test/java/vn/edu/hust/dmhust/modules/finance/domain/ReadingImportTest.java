package vn.edu.hust.dmhust.modules.finance.domain;

import static org.assertj.core.api.Assertions.*;

import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ReadingImportTest {
  private ReadingImport staged(ReadingImport.Outcome outcome, List<ReadingImport.RowReport> rows) {
    return new ReadingImport(
        UUID.randomUUID(),
        null,
        UUID.randomUUID(),
        "0".repeat(64),
        UUID.randomUUID(),
        Instant.parse("2026-12-01T00:00:00Z"),
        0,
        outcome,
        null,
        null,
        rows);
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  @Tag("AC-S2-F15-002-07")
  void acceptanceRetainsSourceReportAndRecordsActualAcceptor() {
    var original =
        staged(
            ReadingImport.Outcome.VALIDATED,
            List.of(
                new ReadingImport.RowReport(0, ReadingImport.Status.VALID, null),
                new ReadingImport.RowReport(1, ReadingImport.Status.DUPLICATE, null)));
    var actor = UUID.randomUUID();
    var at = original.recordedAt().plusSeconds(1);
    var accepted = original.accept(0, actor, at);
    assertThat(accepted.acceptedBy()).isEqualTo(actor);
    assertThat(accepted.acceptedAt()).isEqualTo(at);
    assertThat(accepted.revision()).isOne();
    assertThat(original.accept(0, original.actor(), at).acceptedBy()).isEqualTo(original.actor());
    assertThat(accepted.sourceReference()).isEqualTo(original.sourceReference());
    assertThat(accepted.report()).isEqualTo(original.report());
    assertThat(original.outcome()).isEqualTo(ReadingImport.Outcome.VALIDATED);
    assertThatIllegalStateException().isThrownBy(() -> original.accept(1, actor, at));
    assertThatIllegalArgumentException()
        .isThrownBy(() -> original.accept(0, actor, original.recordedAt().minusSeconds(1)));
    assertThatThrownBy(() -> accepted.report().clear())
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  void unresolvedOrPartialReportCannotBeAcceptedAsAWholeFile() {
    var invalid =
        staged(
            ReadingImport.Outcome.EXCEPTION,
            List.of(
                new ReadingImport.RowReport(0, ReadingImport.Status.EXCEPTION, "DECIMAL_INVALID")));
    assertThatIllegalStateException()
        .isThrownBy(() -> invalid.accept(0, UUID.randomUUID(), invalid.recordedAt()));
    assertThatIllegalArgumentException()
        .isThrownBy(() -> staged(ReadingImport.Outcome.VALIDATED, invalid.report()));
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            staged(
                ReadingImport.Outcome.VALIDATED,
                List.of(new ReadingImport.RowReport(1, ReadingImport.Status.VALID, null))));
  }
}
