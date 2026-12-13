package vn.edu.hust.dmhust.modules.finance.domain;

import static org.assertj.core.api.Assertions.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.finance.domain.ReadingBatchPolicy.SourceRow;

class ReadingImportRequestIdentityTest {
  private final UUID actor = UUID.randomUUID(),
      request = UUID.randomUUID(),
      source = UUID.randomUUID(),
      meter = UUID.randomUUID();
  private final Instant at = Instant.parse("2026-12-01T00:00:00Z");

  private SourceRow row(String value, Instant time) {
    return new SourceRow(
        new MeterReadingPolicy.Reading(meter, time, new BigDecimal(value), "m3"), source);
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  void requestTimeAndActorDoNotChangePayloadButSourceParentModeAndRevisionDo() {
    var first = ReadingImportRequestIdentity.csvStage(actor, request, source, null, at);
    var later =
        ReadingImportRequestIdentity.csvStage(
            UUID.randomUUID(), UUID.randomUUID(), source, null, at.plusSeconds(1));
    assertThat(first.payloadSha256()).isEqualTo(later.payloadSha256());
    assertThat(first.payloadSha256())
        .isNotEqualTo(
            ReadingImportRequestIdentity.csvStage(actor, request, UUID.randomUUID(), null, at)
                .payloadSha256());
    assertThat(first.payloadSha256())
        .isNotEqualTo(
            ReadingImportRequestIdentity.csvStage(actor, request, source, UUID.randomUUID(), at)
                .payloadSha256());
    var manual =
        ReadingImportRequestIdentity.manualStage(
            actor, request, source, null, List.of(row("1", at)), at);
    assertThat(first.operation()).isEqualTo(manual.operation());
    assertThat(first.resourceKey()).isEqualTo(manual.resourceKey());
    assertThat(first.payloadSha256()).isNotEqualTo(manual.payloadSha256());
    var accepted = ReadingImportRequestIdentity.accept(actor, request, source, 0, at);
    assertThat(accepted.payloadSha256())
        .isNotEqualTo(
            ReadingImportRequestIdentity.accept(actor, request, source, 1, at).payloadSha256());
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  void manualRegisterScaleIsEquivalentWhileEveryOrderedFactualFieldRemainsBound() {
    var one = row("1.000", at);
    var two = row("2", at.plusSeconds(1));
    var original =
        ReadingImportRequestIdentity.manualStage(
            actor, request, source, null, List.of(one, two), at);
    assertThat(original.payloadSha256())
        .isEqualTo(
            ReadingImportRequestIdentity.manualStage(
                    actor, request, source, null, List.of(row("1", at), two), at)
                .payloadSha256());
    for (var changed :
        List.of(
            List.of(two, one),
            List.of(one),
            List.of(row("3", at), two),
            List.of(new SourceRow(one.reading(), UUID.randomUUID()), two)))
      assertThat(original.payloadSha256())
          .isNotEqualTo(
              ReadingImportRequestIdentity.manualStage(actor, request, source, null, changed, at)
                  .payloadSha256());
  }
}
